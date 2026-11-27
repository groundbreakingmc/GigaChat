package com.github.groundbreakingmc.gigachat.common.player;

import com.github.groundbreakingmc.mylib.vanish.VisibleChecker;
import com.github.groundbreakingmc.mylib.vanish.VisibleCheckerFactory;
import com.github.groundbreakingmc.mylib.command.CommandUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Which online players a player may see: not hidden with {@link Player#hidePlayer} and not
 * vanished through a vanish plugin. Commands use it so that a vanished player cannot be found by
 * name.
 */
public final class Visibility {

    private final @Nullable VisibleChecker vanish = VisibleCheckerFactory.create();
    /**
     * The players a name argument may name: everyone but the viewer, unless vanished for them.
     * {@link CommandUtils} checks {@link Player#canSee} itself.
     */
    private final VisibleChecker others = (viewer, target) ->
            viewer != target && (this.vanish == null || this.vanish.canSee(viewer, target));

    /**
     * Tells whether a player may see another.
     *
     * @param viewer the player looking
     * @param target the player looked at
     * @return {@code true} if the target is neither hidden from nor vanished for the viewer
     */
    public boolean canSee(@NotNull Player viewer, @NotNull Player target) {
        return viewer.canSee(target) && (this.vanish == null || this.vanish.canSee(viewer, target));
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
        return CommandUtils.smartTabCompletePlayerNames(sender, args, this.others);
    }
}
