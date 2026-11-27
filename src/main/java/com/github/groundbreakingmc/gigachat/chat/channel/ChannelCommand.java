package com.github.groundbreakingmc.gigachat.chat.channel;

import com.github.groundbreakingmc.mylib.command.CommandUtils;
import com.github.groundbreakingmc.gigachat.chat.ChatModule;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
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
 * {@code /channel}: lists the channels, locked ones too; {@code /channel <id>} chooses where the
 * player's messages without a channel symbol go.
 */
public final class ChannelCommand implements TabExecutor {

    private static final String PERMISSION = "gigachat.command.channel";

    private final ChatModule module;
    private final PlayerDataStore players;

    /**
     * Creates the command.
     *
     * @param module  the chat module, for its current settings
     * @param players where each player's channel is kept
     */
    public ChannelCommand(@NotNull ChatModule module, @NotNull PlayerDataStore players) {
        this.module = module;
        this.players = players;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final Messages messages = this.module.settings().channelMessages();
        if (!(sender instanceof Player player)) {
            sender.sendMessage(messages.common().playerOnly());
            return true;
        }
        if (!player.hasPermission(PERMISSION)) {
            player.sendMessage(messages.common().noPermission());
            return true;
        }
        if (args.length > 1) {
            player.sendMessage(messages.usage().render(label));
            return true;
        }

        final ChannelRegistry channels = this.module.settings().channels();
        final PlayerData data = this.players.get(player);
        if (args.length == 0) {
            final Channel current = this.current(channels, data, player);
            player.sendMessage(messages.listHeader());
            for (final Channel channel : channels.channels()) {
                final Text<Channel> line = channel == current ? messages.entryCurrent()
                        : channel.allows(player) ? messages.entryAvailable()
                        : messages.entryLocked();
                player.sendMessage(line.render(channel));
            }
            return true;
        }

        final Channel channel = channels.byId(args[0]);
        if (channel == null) {
            player.sendMessage(messages.unknown().render(args[0]));
            return true;
        }
        if (!channel.allows(player)) {
            player.sendMessage(messages.locked().render(channel));
            return true;
        }
        data.set(PlayerSetting.CHANNEL, channel == channels.defaultChannel() ? null : channel.id());
        player.sendMessage(messages.chosen().render(channel));
        return true;
    }

    private Channel current(ChannelRegistry channels, PlayerData data, Player player) {
        final String id = data.get(PlayerSetting.CHANNEL);
        final Channel chosen = id == null ? null : channels.byId(id);
        return chosen != null && chosen.allows(player) ? chosen : channels.defaultChannel();
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        if (args.length != 1) return List.of();
        // Locked channels are offered too: choosing one says it is locked.
        return CommandUtils.tabComplete(args[0], this.module.settings().channels().ids());
    }

    /**
     * The command's replies, loaded with the chat settings.
     */
    public record Messages(Component listHeader, Text<Channel> entryCurrent, Text<Channel> entryAvailable,
                            Text<Channel> entryLocked, Text<Channel> chosen, Text<Channel> locked,
                            Text<String> unknown, Text<String> usage, CommonMessages common) {

        /**
         * Compiles the replies.
         *
         * @param configs the loaded shared files
         * @return the replies
         */
        public static @NotNull Messages load(@NotNull SharedConfigs configs) {
            final ResolverFactory<Channel> channel = key -> switch (key) {
                case "id" -> (shown, value) -> value.text(shown.id());
                case "channel" -> (shown, value) -> value.component(shown.displayName());
                case "symbol" -> (shown, value) -> value.text(shown.symbol() == Channel.NO_SYMBOL
                        ? "" : String.valueOf(shown.symbol()));
                default -> null;
            };
            final Texts texts = configs.messageTexts();
            return new Messages(
                    texts.component("chat.channel-list-header"),
                    texts.text("chat.channel-entry-current", channel),
                    texts.text("chat.channel-entry-available", channel),
                    texts.text("chat.channel-entry-locked", channel),
                    texts.text("chat.channel-chosen", channel),
                    texts.text("chat.channel-locked", channel),
                    texts.text("chat.channel-unknown", Texts.single("id")),
                    texts.text("chat.channel-usage", Texts.single("command")),
                    configs.common()
            );
        }
    }
}
