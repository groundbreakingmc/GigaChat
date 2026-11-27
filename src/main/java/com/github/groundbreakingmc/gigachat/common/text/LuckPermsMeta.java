package com.github.groundbreakingmc.gigachat.common.text;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.platform.PlayerAdapter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Reads a player's prefix and suffix from LuckPerms' own cached meta data.
 *
 * <p>LuckPerms' Vault provider builds new query options for every call: it looks the player up,
 * checks the operator list and creates an options object. The player adapter reuses the options
 * LuckPerms keeps with the player and reaches the same meta cache. LuckPerms' Vault-only
 * settings, {@code use-vault-server} and {@code vault-include-global}, therefore do not apply
 * here; its general {@code include-global} family of settings applies, as for permission checks.
 *
 * <p>A class of its own so that LuckPerms' API is loaded only when LuckPerms is installed.
 */
final class LuckPermsMeta {

    private final PlayerAdapter<Player> players = LuckPermsProvider.get().getPlayerAdapter(Player.class);

    @Nullable String prefix(@NotNull Player player) {
        return this.players.getMetaData(player).getPrefix();
    }

    @Nullable String suffix(@NotNull Player player) {
        return this.players.getMetaData(player).getSuffix();
    }
}
