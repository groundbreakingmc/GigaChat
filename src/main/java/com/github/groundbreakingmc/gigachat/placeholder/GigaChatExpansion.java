package com.github.groundbreakingmc.gigachat.placeholder;

import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The PlaceholderAPI expansion {@code gigachat}: answers with the placeholders of
 * {@link PlaceholderRegistry}. Loaded only when PlaceholderAPI is installed.
 *
 * <p>Other placeholders written in braces inside the name are replaced first, as the
 * {@code deluxemenus} expansion does, so a menu can pass its own values:
 * {@code %gigachat_formats_{deluxemenus_meta_page_INTEGER_1}*9-6%}. PlaceholderAPI itself does
 * not replace a placeholder inside another.
 */
final class GigaChatExpansion extends PlaceholderExpansion {

    private final Plugin plugin;
    private final PlaceholderRegistry placeholders;

    GigaChatExpansion(Plugin plugin, PlaceholderRegistry placeholders) {
        this.plugin = plugin;
        this.placeholders = placeholders;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "gigachat";
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", this.plugin.getPluginMeta().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return this.plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(@Nullable OfflinePlayer player, @NotNull String params) {
        final String replaced = params.indexOf('{') < 0 ? params : PlaceholderAPI.setBracketPlaceholders(player, params);
        return this.placeholders.value(player, replaced);
    }
}
