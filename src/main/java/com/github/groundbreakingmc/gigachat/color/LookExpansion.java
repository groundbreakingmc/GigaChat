package com.github.groundbreakingmc.gigachat.color;

import com.github.groundbreakingmc.gigachat.common.player.StyleTokens;
import com.github.groundbreakingmc.gigachat.common.player.Look;
import com.github.groundbreakingmc.gigachat.common.player.MessageStyles;
import com.github.groundbreakingmc.gigachat.common.player.StylePart;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The PlaceholderAPI expansion {@code gigachat}: {@code %gigachat_color%},
 * {@code %gigachat_style%} and {@code %gigachat_shadow%} are the parts a player set with
 * {@code /chatcolor}, empty when unset; {@code %gigachat_look%} is the look their messages get,
 * group styles of preferences.yml included. They are written as GikyMessage's {@code style:}
 * reads them; with {@code _legacy}, such as {@code %gigachat_look_legacy%}, as {@code &} codes,
 * and with {@code _mm} as MiniMessage tags. Offline players have empty values. Loaded only when
 * PlaceholderAPI is installed.
 */
final class LookExpansion extends PlaceholderExpansion {

    private static final String LOOK = "look";
    private static final String LEGACY = "_legacy";
    private static final String MINI_MESSAGE = "_mm";

    private final Plugin plugin;
    private final MessageStyles styles;

    LookExpansion(Plugin plugin, MessageStyles styles) {
        this.plugin = plugin;
        this.styles = styles;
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
    public @Nullable String onRequest(@Nullable OfflinePlayer offline, @NotNull String params) {
        final boolean legacy = params.endsWith(LEGACY);
        final boolean miniMessage = params.endsWith(MINI_MESSAGE);
        final String name = legacy ? params.substring(0, params.length() - LEGACY.length())
                : miniMessage ? params.substring(0, params.length() - MINI_MESSAGE.length())
                : params;
        final StylePart part = StylePart.byKey(name);
        if (part == null && !name.equals(LOOK)) return null;
        final Player player = offline == null ? null : offline.getPlayer();
        if (player == null) return "";

        final Look look = part == null ? this.styles.applied(player) : Look.NONE.with(part, this.styles.own(player).get(part));
        if (legacy) return StyleTokens.legacy(look);
        if (miniMessage) return StyleTokens.miniMessage(look);
        return look.style();
    }
}
