package com.github.groundbreakingmc.gigachat.common.player;

import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.mylib.config.Config;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The look of a player's messages, which formats apply as {@code [{message}](style:{color})}.
 * Each of its three {@linkplain StylePart parts} is the one the player set with
 * {@code /chatcolor}, otherwise the same part of the first group style that applies to them.
 *
 * <p>The joined look of a player with own parts is cached until one of its inputs changes: the
 * player's parts or the group style that fills the parts they did not set. Every read compares
 * them with the cached ones, so parts that storage adds after the player joined show at once.
 * Thread-safe.
 */
public final class MessageStyles implements Listener {

    private final PlayerDataStore players;
    private final Map<UUID, Cached> cache = new ConcurrentHashMap<>();
    private volatile List<GroupStyle> groups = List.of();

    /**
     * Creates the styles, with no group styles until {@link #groups(List)} sets them.
     *
     * @param players where each player's own parts are kept
     */
    public MessageStyles(@NotNull PlayerDataStore players) {
        this.players = players;
    }

    /**
     * Starts dropping the cached looks of players who leave.
     *
     * @param plugin the plugin that owns the listener
     */
    public void start(@NotNull Plugin plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Turns a typed look into the form {@code style:} reads.
     *
     * @param typed tokens separated by spaces, such as {@code gold bold} or {@code &6 $#000000:80}
     * @return the normalized parts joined by spaces; {@code null} if a token cannot be used or
     * nothing is typed
     */
    public static @Nullable String parse(@NotNull String typed) {
        if (!(StyleTokens.read(StyleTokens.split(typed), null) instanceof StyleTokens.Reading.Valid valid)) return null;
        return valid.look().isEmpty() ? null : valid.look().style();
    }

    /**
     * Reads a list of group styles: entries with {@code permission} and any of {@code color},
     * {@code style} (decorations) and {@code shadow}.
     *
     * @param config   the file
     * @param fileName the file's name, for errors
     * @param path     where the list is
     * @return the styles in file order; {@code null} if the file has no such list
     * @throws ConfigException if an entry lacks its permission or all parts, or has a part that cannot be used
     */
    public static @Nullable List<GroupStyle> loadGroups(@NotNull Config config, @NotNull String fileName,
                                                        @NotNull String path) {
        final List<Config> entries = config.sectionListOr(path, null);
        if (entries == null) return null;
        final List<GroupStyle> styles = new ArrayList<>(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            final String entryPath = path + "[" + i + "]";
            final Config entry = entries.get(i);
            final String permission = entry.strOr("permission", "");
            if (permission.isEmpty()) throw new ConfigException(fileName, entryPath + ".permission", "is missing");
            Look look = Look.NONE;
            for (final StylePart part : StylePart.values()) {
                final String typed = entry.strOr(part.key(), "");
                if (typed.isBlank()) continue;
                if (!(StyleTokens.read(StyleTokens.split(typed), part) instanceof StyleTokens.Reading.Valid valid)) {
                    throw new ConfigException(fileName, entryPath + "." + part.key(), "'" + typed + "' is not a " + part.key());
                }
                look = look.with(part, valid.look().get(part));
            }
            if (look.isEmpty()) throw new ConfigException(fileName, entryPath, "needs a color, style or shadow");
            styles.add(new GroupStyle(permission, look));
        }
        return List.copyOf(styles);
    }

    /**
     * Returns the parts a player set themselves.
     *
     * @param player the player
     * @return the parts, {@code null} where unset
     */
    public @NotNull Look own(@NotNull Player player) {
        final PlayerData data = this.players.get(player);
        return new Look(data.get(PlayerSetting.MESSAGE_COLOR), data.get(PlayerSetting.MESSAGE_DECORATIONS),
                data.get(PlayerSetting.MESSAGE_SHADOW));
    }

    /**
     * Replaces the parts a player set themselves; every change of them goes through here.
     *
     * @param player the player
     * @param look   the new parts, normalized as {@link StyleTokens} reads them; {@code null} parts are cleared
     */
    public void set(@NotNull Player player, @NotNull Look look) {
        final PlayerData data = this.players.get(player);
        for (final StylePart part : StylePart.values()) {
            data.set(part.setting(), look.get(part));
        }
        this.cache.remove(player.getUniqueId());
    }

    /**
     * Returns the group style of preferences.yml that applies to a player.
     *
     * @param player the player
     * @return the first that applies, or {@code null} for none
     */
    public @Nullable GroupStyle group(@NotNull Player player) {
        return groupOf(player, this.groups);
    }

    /**
     * Returns the parts of the look a player's messages get: their own, and for the parts they did
     * not set, those of the first group style of preferences.yml that applies to them.
     *
     * @param player the player
     * @return the look; {@link Look#NONE} for none
     */
    public @NotNull Look applied(@NotNull Player player) {
        final Look own = this.own(player);
        final GroupStyle group = this.group(player);
        if (group == null) return own;
        final Look fill = group.look();
        return new Look(own.color() != null ? own.color() : fill.color(),
                own.decorations() != null ? own.decorations() : fill.decorations(),
                own.shadow() != null ? own.shadow() : fill.shadow());
    }

    /**
     * Returns the look of a player's messages, with the group styles of preferences.yml.
     *
     * @param player the player
     * @return the look as {@code style:} reads it; empty for none
     */
    public @NotNull String of(@NotNull Player player) {
        return this.of(player, null);
    }

    /**
     * Returns the look of a player's messages.
     *
     * @param player the player
     * @param groups the group styles to use, such as a channel's; {@code null} for those of preferences.yml
     * @return the look as {@code style:} reads it; empty for none
     */
    public @NotNull String of(@NotNull Player player, @Nullable List<GroupStyle> groups) {
        final PlayerData data = this.players.get(player);
        final String color = data.get(PlayerSetting.MESSAGE_COLOR);
        final String decorations = data.get(PlayerSetting.MESSAGE_DECORATIONS);
        final String shadow = data.get(PlayerSetting.MESSAGE_SHADOW);
        final boolean complete = color != null && decorations != null && shadow != null;
        final GroupStyle group = complete ? null : groupOf(player, groups != null ? groups : this.groups);
        if (color == null && decorations == null && shadow == null) return group == null ? "" : group.style();

        final Cached cached = this.cache.get(player.getUniqueId());
        if (cached != null && cached.matches(color, decorations, shadow, group)) return cached.style();
        final Look fallback = group == null ? Look.NONE : group.look();
        final String style = Look.join(color != null ? color : fallback.color(),
                decorations != null ? decorations : fallback.decorations(), shadow != null ? shadow : fallback.shadow());
        this.cache.put(player.getUniqueId(), new Cached(color, decorations, shadow, group, style));
        return style;
    }

    /**
     * Replaces the group styles of preferences.yml and forgets the cached looks.
     *
     * @param groups the styles, the first that applies wins
     */
    public void groups(@NotNull List<GroupStyle> groups) {
        this.groups = List.copyOf(groups);
        this.cache.clear();
    }

    private static @Nullable GroupStyle groupOf(Player player, List<GroupStyle> groups) {
        for (final GroupStyle group : groups) {
            if (player.hasPermission(group.permission())) return group;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onQuit(PlayerQuitEvent event) {
        this.cache.remove(event.getPlayer().getUniqueId());
    }

    /**
     * The look of players with a permission, such as LuckPerms' {@code group.vip}.
     *
     * @param permission who has the look
     * @param look       its parts; a player's own parts take the place of these
     * @param style      the parts joined, as {@code style:} reads them
     */
    public record GroupStyle(@NotNull String permission, @NotNull Look look, @NotNull String style) {

        /**
         * Creates a group style, joining its parts once.
         *
         * @param permission who has the look
         * @param look       its parts
         */
        public GroupStyle(@NotNull String permission, @NotNull Look look) {
            this(permission, look, look.style());
        }
    }

    /**
     * A joined look and what it was joined from. The group is compared by identity: group styles
     * are loaded once per reload.
     */
    private record Cached(@Nullable String color, @Nullable String decorations, @Nullable String shadow,
                          @Nullable GroupStyle group, String style) {

        boolean matches(String color, String decorations, String shadow, GroupStyle group) {
            return this.group == group && Objects.equals(this.color, color)
                    && Objects.equals(this.decorations, decorations) && Objects.equals(this.shadow, shadow);
        }
    }
}
