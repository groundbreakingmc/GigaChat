package com.github.groundbreakingmc.gigachat.common.check;

import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * {@code /chatlock}: closes the public chat, private messages and broadcasts for every player
 * without the bypass permission, until the command is used again or the server restarts. Everyone
 * is told who closed and reopened it.
 */
public final class ChatLock implements TabExecutor {

    private static final String PERMISSION = "gigachat.command.chatlock";
    private static final String BYPASS_PERMISSION = "gigachat.bypass.chatlock";

    private volatile boolean locked;
    private volatile Messages messages;

    /**
     * Switches to the messages of a new load. The chat module, which owns the command, gives them.
     *
     * @param messages the loaded messages
     */
    public void messages(@NotNull Messages messages) {
        this.messages = messages;
    }

    /**
     * Tells whether the chat is closed.
     *
     * @return {@code true} from {@code /chatlock} until it is used again
     */
    public boolean isLocked() {
        return this.locked;
    }

    /**
     * Tells whether a player may write while the chat is locked.
     *
     * @param player the player
     * @return {@code true} with {@code gigachat.bypass.chatlock}
     */
    public boolean bypasses(@NotNull Player player) {
        return player.hasPermission(BYPASS_PERMISSION);
    }

    /**
     * Tells why a player may not write now.
     *
     * @param player the player
     * @return the reason, or {@code null} while the chat is open or the player may bypass the lock
     */
    public @Nullable Component reason(@NotNull Player player) {
        if (!this.locked || this.bypasses(player)) return null;
        return this.messages.reason();
    }

    /**
     * Returns the lock as a check, for messages other than public chat.
     *
     * @return a check that denies with {@link #reason} while the chat is closed
     */
    public @NotNull MessageCheck check() {
        return (sender, text) -> {
            final Component reason = this.reason(sender);
            return reason == null ? CheckResult.PASS : new CheckResult.Deny(reason);
        };
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final Messages messages = this.messages;
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(messages.common().noPermission());
            return true;
        }
        this.locked = !this.locked;
        Bukkit.getServer().sendMessage((this.locked ? messages.locked() : messages.unlocked()).render(sender.getName()));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return List.of();
    }

    /**
     * What the lock says.
     *
     * @param reason   shown to a player who may not write while the chat is closed
     * @param locked   tells everyone who closed the chat; its context is their name
     * @param unlocked tells everyone who opened it again; its context is their name
     * @param common   the shared messages
     */
    public record Messages(@NotNull Component reason, @NotNull Text<String> locked, @NotNull Text<String> unlocked,
                           @NotNull CommonMessages common) {

        /**
         * Compiles the messages.
         *
         * @param configs the loaded shared files
         * @return the messages
         */
        public static @NotNull Messages load(@NotNull SharedConfigs configs) {
            final Texts texts = configs.messageTexts();
            return new Messages(
                    texts.component("chat.locked-reason"),
                    texts.text("chat.locked", Texts.single("name")),
                    texts.text("chat.unlocked", Texts.single("name")),
                    configs.common()
            );
        }
    }
}
