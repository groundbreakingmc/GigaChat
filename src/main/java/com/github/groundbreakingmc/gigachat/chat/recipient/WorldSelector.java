package com.github.groundbreakingmc.gigachat.chat.recipient;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/** Sends a message to everyone in the sender's world. */
public final class WorldSelector implements RecipientSelector {

    @Override
    public @NotNull List<Player> select(@NotNull Player sender) {
        final World world = sender.getWorld();
        final List<Player> recipients = new ArrayList<>();
        // The online list is copy-on-write: for-each walks a snapshot, so players leaving mid-loop are harmless.
        for (final Player player : Bukkit.getOnlinePlayers()) {
            if (player.getWorld() == world) recipients.add(player);
        }
        return recipients;
    }
}
