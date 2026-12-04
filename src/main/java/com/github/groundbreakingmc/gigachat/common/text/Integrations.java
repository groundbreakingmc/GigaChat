package com.github.groundbreakingmc.gigachat.common.text;

import com.github.groundbreakingmc.mylib.vault.utils.PlayerMeta;
import me.clip.placeholderapi.PlaceholderAPIPlugin;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The plugins that placeholders read from: LuckPerms or Vault for prefixes and suffixes,
 * PlaceholderAPI for everything else. Detected once at startup.
 */
public final class Integrations {

    private final PlayerMeta meta;
    private final boolean placeholderApi;

    private Integrations(PlayerMeta meta, boolean placeholderApi) {
        this.meta = meta;
        this.placeholderApi = placeholderApi;
    }

    /**
     * Finds the installed plugins.
     *
     * @param plugin any plugin, to reach the server's plugin and service managers
     * @return the integrations found
     */
    public static @NotNull Integrations detect(@NotNull Plugin plugin) {
        return new Integrations(PlayerMeta.detect(plugin.getServer()),
                plugin.getServer().getPluginManager().getPlugin("PlaceholderAPI") != null);
    }

    /**
     * Returns where players' prefixes and suffixes are read from.
     *
     * @return the prefixes and suffixes of LuckPerms or Vault
     */
    public @NotNull PlayerMeta meta() {
        return this.meta;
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
