package com.github.groundbreakingmc.gigachat.common.command;

import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The minimum time between two uses of one GigaChat command by a player, from
 * {@code command-cooldown} in {@code config.yml}. Each command counts on its own, and the console
 * has no cooldown. Thread-safe.
 */
public final class CommandCooldown {

    /** Players with it have no command cooldown. */
    public static final String BYPASS_PERMISSION = "gigachat.bypass.cooldown.commands";

    private final long millis;
    private final Text<Long> message;
    /** Uses within the last {@link #millis}: older ones are dropped at every check. */
    private final Map<Use, Long> recent = new ConcurrentHashMap<>();

    /**
     * Creates the cooldown.
     *
     * @param millis  the minimum time between two uses of one command; 0 for none
     * @param message shown while the cooldown lasts; its context is the remaining time in milliseconds
     */
    public CommandCooldown(long millis, @NotNull Text<Long> message) {
        this.millis = millis;
        this.message = message;
    }

    /**
     * Records a use of a command, unless the sender used it too recently.
     *
     * @param sender  who runs the command
     * @param command the command's name
     * @return the reason to show while the cooldown lasts, or {@code null} if the command may run
     */
    public @Nullable Component use(@NotNull CommandSender sender, @NotNull String command) {
        if (this.millis <= 0 || !(sender instanceof Player player) || player.hasPermission(BYPASS_PERMISSION)) {
            return null;
        }
        final long now = System.currentTimeMillis();
        this.recent.values().removeIf(time -> time + this.millis <= now);

        final Use use = new Use(player.getUniqueId(), command);
        final Long last = this.recent.putIfAbsent(use, now);
        return last == null ? null : this.message.render(last + this.millis - now);
    }

    /** One player's use of one command. */
    private record Use(UUID player, String command) {
    }
}
