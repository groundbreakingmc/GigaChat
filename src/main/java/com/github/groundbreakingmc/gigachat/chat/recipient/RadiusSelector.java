package com.github.groundbreakingmc.gigachat.chat.recipient;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/** Sends a message to everyone within a radius of the sender, in the same world. */
public final class RadiusSelector implements RecipientSelector {

    private final double radiusSquared;

    /**
     * Creates a selector for a radius.
     *
     * @param radius the radius in blocks
     */
    public RadiusSelector(int radius) {
        this.radiusSquared = (double) radius * radius;
    }

    @Override
    public @NotNull List<Player> select(@NotNull Player sender) {
        // Coordinates are read one by one, without a Location per player per message. On Folia they
        // may be a tick old or mix two ticks of a moving player; for a chat radius that does not matter.
        final World world = sender.getWorld();
        final double x = sender.getX();
        final double y = sender.getY();
        final double z = sender.getZ();
        final List<Player> recipients = new ArrayList<>();
        // The online list is copy-on-write: for-each walks a snapshot, so players leaving mid-loop are harmless.
        for (final Player player : Bukkit.getOnlinePlayers()) {
            if (player.getWorld() != world) continue;
            final double dx = player.getX() - x;
            final double dy = player.getY() - y;
            final double dz = player.getZ() - z;
            if (dx * dx + dy * dy + dz * dz <= this.radiusSquared) recipients.add(player);
        }
        return recipients;
    }
}
