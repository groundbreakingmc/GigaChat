package com.github.groundbreakingmc.gigachat.chat.recipient;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** Sends a message to everyone on this server. */
public final class ServerSelector implements RecipientSelector {

    @Override
    public @NotNull List<Player> select(@NotNull Player sender) {
        return List.copyOf(Bukkit.getOnlinePlayers());
    }
}
