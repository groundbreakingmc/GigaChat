package com.github.groundbreakingmc.gigachat.common.player;

import com.github.groundbreakingmc.mylib.vanish.VisibleChecker;
import com.github.groundbreakingmc.mylib.command.CommandUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Which online players a player may see: not hidden in the world or in the tab list, which is how
 * vanish plugins hide players. Commands use it so that a vanished player cannot be found by name.
 */
public final class Visibility {

    /**
     * Tells whether a player may see another.
     *
     * @param viewer the player looking
     * @param target the player looked at
     * @return {@code true} if the target is not hidden from the viewer
     */
    public boolean canSee(@NotNull Player viewer, @NotNull Player target) {
        return VisibleChecker.canSee(viewer, target);
    }

    /**
     * Tells whether a player is vanished for everyone, by the {@code vanished} metadata that vanish
     * plugins set. For cases without a viewer, such as a sender on another server.
     *
     * @param player the player
     * @return {@code true} if a vanish plugin hides the player
     */
    public boolean isVanished(@NotNull Player player) {
        for (final MetadataValue value : player.getMetadata("vanished")) {
            if (value.asBoolean()) return true;
        }
        return false;
    }

    /**
     * Finds an online player by exact name, as the viewer may see it.
     *
     * @param viewer the player looking, or {@code null} for the console, which sees everyone
     * @param name   the name, in any case
     * @return the player, or {@code null} if nobody visible has that name
     */
    public @Nullable Player find(@Nullable Player viewer, @NotNull String name) {
        final Player target = Bukkit.getPlayerExact(name);
        if (target == null || viewer != null && !this.canSee(viewer, target)) return null;
        return target;
    }

    /**
     * Completes the last argument of a command with the names of the other players the sender can see.
     *
     * @param sender who completes, whose own name is not offered; the console gets every player
     * @param args   the arguments, the last one being typed
     * @return the matching names
     */
    public @NotNull List<String> complete(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        return CommandUtils.smartTabCompletePlayerNames(sender, args).stream()
                .filter(name -> !name.equals(sender.getName()))
                .toList();
    }
}
