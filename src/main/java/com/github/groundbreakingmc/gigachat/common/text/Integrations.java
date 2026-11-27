package com.github.groundbreakingmc.gigachat.common.text;

import me.clip.placeholderapi.PlaceholderAPIPlugin;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.milkbowl.vault.chat.Chat;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The plugins that placeholders read from: LuckPerms, or else Vault's chat provider, for
 * prefixes and suffixes; PlaceholderAPI for everything else. Detected once at startup.
 */
public final class Integrations {

    private final @Nullable Chat chat;
    /** Direct source of prefixes and suffixes when the Vault chat provider is LuckPerms' own. */
    private final @Nullable LuckPermsMeta luckPerms;
    private final boolean placeholderApi;

    private Integrations(@Nullable Chat chat, boolean luckPerms, boolean placeholderApi) {
        this.chat = chat;
        // With LuckPerms installed it is asked directly, Vault or not: it is the source either way,
        // and its player adapter skips what LuckPerms' Vault provider rebuilds for every call.
        this.luckPerms = luckPerms ? new LuckPermsMeta() : null;
        this.placeholderApi = placeholderApi;
    }

    /**
     * Finds the installed plugins.
     *
     * @param plugin any plugin, to reach the server's plugin and service managers
     * @return the integrations found
     */
    public static @NotNull Integrations detect(@NotNull Plugin plugin) {
        final var plugins = plugin.getServer().getPluginManager();
        final Chat chat = plugins.getPlugin("Vault") != null
                ? plugin.getServer().getServicesManager().load(Chat.class)
                : null;
        return new Integrations(chat, plugins.getPlugin("LuckPerms") != null, plugins.getPlugin("PlaceholderAPI") != null);
    }

    /**
     * Tells whether prefixes and suffixes can be read.
     *
     * @return {@code true} with LuckPerms, or with Vault and a chat provider
     */
    public boolean hasPrefixes() {
        return this.luckPerms != null || this.chat != null;
    }

    /**
     * Returns a player's raw prefix or suffix.
     *
     * @param player an online player
     * @param prefix {@code true} for the prefix, {@code false} for the suffix
     * @return the raw text, empty when there is none or no provider
     */
    public @NotNull String prefixOrSuffix(@NotNull Player player, boolean prefix) {
        final String raw;
        if (this.luckPerms != null) {
            raw = prefix ? this.luckPerms.prefix(player) : this.luckPerms.suffix(player);
        } else if (this.chat != null) {
            raw = prefix ? this.chat.getPlayerPrefix(player) : this.chat.getPlayerSuffix(player);
        } else {
            raw = null;
        }
        return raw == null ? "" : raw;
    }

    /**
     * Tells whether PlaceholderAPI is installed.
     *
     * @return {@code true} if it was found at startup
     */
    public boolean hasPlaceholderApi() {
        return this.placeholderApi;
    }

    /**
     * Finds a PlaceholderAPI expansion. Looked up on every call, since expansions can register
     * after the formats were compiled.
     *
     * @param identifier the expansion's identifier, such as {@code vault}
     * @return the expansion, or {@code null} if it or PlaceholderAPI is missing
     */
    public @Nullable PlaceholderExpansion expansion(@NotNull String identifier) {
        if (!this.placeholderApi) return null;
        return PlaceholderAPIPlugin.getInstance().getLocalExpansionManager().getExpansion(identifier);
    }
}
