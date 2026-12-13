package com.github.groundbreakingmc.gigachat.chat.clear;

import com.github.groundbreakingmc.gigachat.chat.ChatModule;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.delivery.MessageDelivery;
import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * {@code /clearchat}: pushes everyone's chat away with blank lines and says who cleared it.
 * Players with the bypass permission keep their chat and only get the notice.
 */
public final class ClearCommand implements TabExecutor {

    private static final String PERMISSION = "gigachat.command.clearchat";
    private static final String BYPASS_PERMISSION = "gigachat.bypass.clearchat";
    /** The client shows at most 100 lines, so this many blank lines leave nothing old in view. */
    private static final Component BLANK = Component.text("\n".repeat(100));

    private final ChatModule module;
    private final MessageDeletion deletion;

    /**
     * Creates the command.
     *
     * @param module   the chat module, for its current settings
     * @param deletion the chat histories, which a clear empties so a later redraw does not bring old lines back
     */
    public ClearCommand(@NotNull ChatModule module, @NotNull MessageDeletion deletion) {
        this.module = module;
        this.deletion = deletion;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final Messages messages = this.module.settings().clearMessages();
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(messages.common().noPermission());
            return true;
        }

        final Component notice = messages.cleared().render(sender.getName());
        long cleared = 0;
        try (final MessageDelivery.Batch batch = this.module.settings().delivery().batch()) {
            for (final Player player : Bukkit.getOnlinePlayers()) {
                if (!player.hasPermission(BYPASS_PERMISSION)) {
                    this.deletion.forget(player.getUniqueId());
                    batch.send(player, BLANK);
                    cleared++;
                }
                batch.send(player, notice);
                this.deletion.record(player, notice);
            }
        }
        if (!(sender instanceof Player)) sender.sendMessage(messages.done().render(cleared));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return List.of();
    }

    /**
     * The command's replies, loaded with the chat settings.
     */
    public record Messages(Text<String> cleared, Text<Long> done, CommonMessages common) {

        /**
         * Compiles the replies.
         *
         * @param configs the loaded shared files
         * @return the replies
         */
        public static @NotNull Messages load(@NotNull SharedConfigs configs) {
            final Texts texts = configs.messageTexts();
            return new Messages(
                    texts.text("chat.cleared", Texts.single("name")),
                    texts.text("chat.clear-done", key -> key.equals("players")
                            ? (count, value) -> value.number(count)
                            : null),
                    configs.common()
            );
        }
    }
}
