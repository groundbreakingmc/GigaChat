package com.github.groundbreakingmc.gigachat.common.command;

import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.cooldown.Cooldown;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * The minimum time between two uses of one GigaChat command by a player, from
 * {@code command-cooldown} in {@code config.yml}. Each command counts on its own, and the console
 * has no cooldown. Thread-safe.
 */
public final class CommandCooldown {

    /** Players with it have no command cooldown. */
    public static final String BYPASS_PERMISSION = "gigachat.bypass.cooldown.commands";

    private final Duration length;
    private final Text<Long> message;
    private final Cooldown<Use> uses = new Cooldown<>();

    /**
     * Creates the cooldown.
     *
     * @param length  the minimum time between two uses of one command; zero for none
     * @param message shown while the cooldown lasts; its context is the remaining time in milliseconds
     */
    public CommandCooldown(@NotNull Duration length, @NotNull Text<Long> message) {
        this.length = length;
        this.message = message;
    }

    /**
     * Wraps an executor so that this cooldown runs before it; completions go straight to it.
     *
     * @param executor the command's executor
     * @return the executor to register
     */
    public @NotNull TabExecutor guard(@NotNull TabExecutor executor) {
        return new TabExecutor() {
            @Override
            public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                                     @NotNull String label, @NotNull String @NotNull [] args) {
                if (!CommandCooldown.this.use(sender, command.getName())) return true;
                return executor.onCommand(sender, command, label, args);
            }

            @Override
            public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                       @NotNull String label, @NotNull String @NotNull [] args) {
                return executor.onTabComplete(sender, command, label, args);
            }
        };
    }

    /**
     * Records a use of a command, unless the sender used it too recently; then tells them how long
     * to wait.
     *
     * @param sender  who runs the command
     * @param command the command's name
     * @return {@code true} if the command may run
     */
    private boolean use(CommandSender sender, String command) {
        if (this.length.isZero() || !(sender instanceof Player player) || player.hasPermission(BYPASS_PERMISSION)) {
            return true;
        }
        this.uses.removeExpired(this.length);
        final Duration left = this.uses.use(new Use(player.getUniqueId(), command), this.length);
        if (left.isZero()) return true;
        sender.sendMessage(this.message.render(left.toMillis()));
        return false;
    }

    /**
     * Returns how long a player must wait before using a command again.
     *
     * @param player  the player
     * @param command the command's name, the first of its names in the config
     * @return the time left; zero if the player may use it now
     */
    public @NotNull Duration remaining(@NotNull Player player, @NotNull String command) {
        if (this.length.isZero() || player.hasPermission(BYPASS_PERMISSION)) return Duration.ZERO;
        return this.uses.left(new Use(player.getUniqueId(), command), this.length);
    }

    /** One player's use of one command. */
    private record Use(UUID player, String command) {
    }
}
