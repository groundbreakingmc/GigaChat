package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * What GigaChat keeps about an online player and shares between modules. Thread-safe.
 *
 * <p>Every change is reported to {@link PlayerChanges}, which saves it right away.
 */
public final class PlayerData {

    private final UUID playerId;
    private final PlayerChanges changes;
    private final IgnoreList chatIgnores;
    private final IgnoreList privateIgnores;
    /** The on/off settings that are on, one bit per {@link PlayerFlag} ordinal. */
    private final AtomicInteger flags = new AtomicInteger();
    /** The text settings that are set; absent ones are the server's default. */
    private final Map<PlayerSetting, String> settings = new ConcurrentHashMap<>();
    private final Set<String> spiedChannels = ConcurrentHashMap.newKeySet();
    /**
     * What changed before the saved data was merged, such as {@code flag:HIDE_CHAT}; the saved
     * values of these stay out. {@code null} once merged. Written under this object's lock.
     */
    private volatile @Nullable Set<String> changedBeforeLoad = new HashSet<>();

    /**
     * Creates empty data for a player.
     *
     * @param playerId the player
     * @param changes  receives every change
     */
    public PlayerData(@NotNull UUID playerId, @NotNull PlayerChanges changes) {
        this.playerId = playerId;
        this.changes = changes;
        this.chatIgnores = new IgnoreList(playerId, IgnoreScope.CHAT, changes);
        this.privateIgnores = new IgnoreList(playerId, IgnoreScope.PRIVATE, changes);
    }

    /**
     * Returns the player this data belongs to.
     *
     * @return the player's id
     */
    public @NotNull UUID playerId() {
        return this.playerId;
    }

    /**
     * Returns the players whose chat messages this player does not see.
     *
     * @return the live list
     */
    public @NotNull IgnoreList chatIgnores() {
        return this.chatIgnores;
    }

    /**
     * Returns the players whose private messages this player does not accept.
     *
     * @return the live list
     */
    public @NotNull IgnoreList privateIgnores() {
        return this.privateIgnores;
    }

    /**
     * Tells whether an on/off setting is on.
     *
     * @param flag the setting
     * @return {@code true} if it is on
     */
    public boolean has(@NotNull PlayerFlag flag) {
        return (this.flags.get() & bit(flag)) != 0;
    }

    /**
     * Turns an on/off setting on or off.
     *
     * @param flag    the setting
     * @param enabled the new state
     */
    public void set(@NotNull PlayerFlag flag, boolean enabled) {
        final int bit = bit(flag);
        final boolean beforeLoad = this.noteBeforeLoad("flag:" + flag.name());
        final int previous = this.flags.getAndUpdate(current -> enabled ? current | bit : current & ~bit);
        if (beforeLoad || ((previous & bit) != 0) != enabled) this.changes.flagChanged(this.playerId, flag, enabled);
    }

    /**
     * Returns a text setting.
     *
     * @param setting the setting
     * @return its value, or {@code null} for the server's default
     */
    public @Nullable String get(@NotNull PlayerSetting setting) {
        return this.settings.get(setting);
    }

    /**
     * Changes a text setting.
     *
     * @param setting the setting
     * @param value   the new value, or {@code null} for the server's default
     */
    public void set(@NotNull PlayerSetting setting, @Nullable String value) {
        final boolean beforeLoad = this.noteBeforeLoad("setting:" + setting.name());
        final String previous = value == null ? this.settings.remove(setting) : this.settings.put(setting, value);
        if (beforeLoad || !Objects.equals(previous, value)) this.changes.settingChanged(this.playerId, setting, value);
    }

    /**
     * Tells whether this player spies on a channel.
     *
     * @param channel the channel id
     * @return {@code true} if the player gets the channel's messages they would not otherwise see
     */
    public boolean spies(@NotNull String channel) {
        return this.spiedChannels.contains(channel);
    }

    /**
     * Starts or stops spying on a channel.
     *
     * @param channel the channel id
     * @param spying  {@code true} to start
     */
    public void spy(@NotNull String channel, boolean spying) {
        final boolean beforeLoad = this.noteBeforeLoad("spy:" + channel);
        final boolean changed = spying ? this.spiedChannels.add(channel) : this.spiedChannels.remove(channel);
        if (beforeLoad || changed) this.changes.spyChanged(this.playerId, channel, spying);
    }

    /**
     * Returns the channels this player spies on.
     *
     * @return a live, read-only view
     */
    public @NotNull @Unmodifiable Set<String> spiedChannels() {
        return Collections.unmodifiableSet(this.spiedChannels);
    }

    /**
     * Adds what storage holds for this player, without reporting it back as changes. What the
     * player changed while the data was loading stays as they left it, set or cleared.
     *
     * @param stored the saved data
     */
    public void merge(@NotNull StoredPlayer stored) {
        this.chatIgnores.addLoaded(stored.chatIgnores());
        this.privateIgnores.addLoaded(stored.privateIgnores());
        synchronized (this) {
            final Set<String> changed = this.changedBeforeLoad;
            if (changed == null) return;
            for (final PlayerFlag flag : stored.flags()) {
                if (!changed.contains("flag:" + flag.name())) this.flags.getAndUpdate(current -> current | bit(flag));
            }
            stored.settings().forEach((setting, value) -> {
                if (!changed.contains("setting:" + setting.name())) this.settings.putIfAbsent(setting, value);
            });
            for (final String channel : stored.spiedChannels()) {
                if (!changed.contains("spy:" + channel)) this.spiedChannels.add(channel);
            }
            this.changedBeforeLoad = null;
        }
    }

    /** Remembers a change made before the saved data was merged; {@code true} if it was. */
    private boolean noteBeforeLoad(String key) {
        if (this.changedBeforeLoad == null) return false;
        synchronized (this) {
            final Set<String> changed = this.changedBeforeLoad;
            if (changed == null) return false;
            changed.add(key);
            return true;
        }
    }

    private static int bit(PlayerFlag flag) {
        return 1 << flag.ordinal();
    }
}
