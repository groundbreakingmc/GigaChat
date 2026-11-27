package com.github.groundbreakingmc.gigachat.chat.spy;

import com.github.groundbreakingmc.mylib.command.CommandUtils;
import com.github.groundbreakingmc.gigachat.chat.ChatModule;
import com.github.groundbreakingmc.gigachat.chat.channel.Channel;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import com.github.groundbreakingmc.gikymessage.ResolverFactory;
import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /chatspy}: lists the channels and which are spied on; {@code /chatspy <channel> [player]}
 * toggles spying on one, for another player with a permission.
 */
public final class SpyCommand implements TabExecutor {

    private static final String OTHERS_PERMISSION = "gigachat.command.chatspy.others";

    private final ChatModule module;
    private final PlayerDataStore players;
    private final Visibility visibility;

    /**
     * Creates the command.
     *
     * @param module     the chat module, for its current settings
     * @param players    where each player's spied channels are kept
     * @param visibility which players can be named
     */
    public SpyCommand(@NotNull ChatModule module, @NotNull PlayerDataStore players,
                      @NotNull Visibility visibility) {
        this.module = module;
        this.players = players;
        this.visibility = visibility;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final Messages messages = this.module.settings().spyMessages();
        if (!sender.hasPermission(SpyNotifier.PERMISSION)) {
            sender.sendMessage(messages.common().noPermission());
            return true;
        }
        if (args.length > 2) {
            sender.sendMessage(messages.usage().render(label));
            return true;
        }

        final Player target;
        if (args.length == 2) {
            if (!sender.hasPermission(OTHERS_PERMISSION)) {
                sender.sendMessage(messages.common().noPermission());
                return true;
            }
            target = this.visibility.find(sender instanceof Player player ? player : null, args[1]);
            if (target == null) {
                sender.sendMessage(messages.common().playerNotFound().render(args[1]));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage(messages.common().playerOnly());
            return true;
        }

        final PlayerData data = this.players.get(target);
        if (args.length == 0) {
            sender.sendMessage(messages.listHeader());
            for (final Channel channel : this.module.settings().channels().channels()) {
                final Line line = new Line(channel.id(), channel.displayName(), target.getName());
                sender.sendMessage((data.spies(channel.id()) ? messages.entryOn() : messages.entryOff()).render(line));
            }
            return true;
        }

        final Channel channel = this.module.settings().channels().byId(args[0]);
        if (channel == null) {
            sender.sendMessage(messages.unknownChannel().render(args[0]));
            return true;
        }
        final boolean spying = !data.spies(channel.id());
        if (spying && data.has(PlayerFlag.HIDE_CHAT)) {
            sender.sendMessage(messages.chatHidden().render(new Line(channel.id(), channel.displayName(), target.getName())));
            return true;
        }
        data.spy(channel.id(), spying);
        final Line line = new Line(channel.id(), channel.displayName(), target.getName());
        sender.sendMessage((spying ? messages.turnedOn() : messages.turnedOff()).render(line));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        // Offered without the permissions too: using them then says why they are refused.
        if (args.length == 1) return CommandUtils.tabComplete(args[0], this.module.settings().channels().ids());
        if (args.length == 2) return this.visibility.complete(sender, args);
        return List.of();
    }

    /**
     * One reply of the command.
     *
     * @param id      the channel id
     * @param channel the channel's display name
     * @param name    the player whose spying it is
     */
    record Line(String id, Component channel, String name) {
    }

    /**
     * The command's replies, loaded with the chat settings.
     */
    public record Messages(Component listHeader, Text<Line> entryOn, Text<Line> entryOff,
                            Text<Line> turnedOn, Text<Line> turnedOff, Text<Line> chatHidden, Text<String> unknownChannel,
                            Text<String> usage, CommonMessages common) {

        /**
         * Compiles the replies.
         *
         * @param configs the loaded shared files
         * @return the replies
         */
        public static @NotNull Messages load(@NotNull SharedConfigs configs) {
            final ResolverFactory<Line> line = key -> switch (key) {
                case "id" -> (reply, value) -> value.text(reply.id());
                case "channel" -> (reply, value) -> value.component(reply.channel());
                case "name" -> (reply, value) -> value.text(reply.name());
                default -> null;
            };
            final Texts texts = configs.messageTexts();
            return new Messages(
                    texts.component("chat.spy-list-header"),
                    texts.text("chat.spy-entry-on", line),
                    texts.text("chat.spy-entry-off", line),
                    texts.text("chat.spy-on", line),
                    texts.text("chat.spy-off", line),
                    texts.text("chat.spy-chat-hidden", line),
                    texts.text("chat.spy-unknown-channel", Texts.single("id")),
                    texts.text("chat.spy-usage", Texts.single("command")),
                    configs.common()
            );
        }
    }
}
