package com.github.groundbreakingmc.gigachat.common.player;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The players someone does not want to hear from in one scope. Thread-safe. Every change is
 * reported to {@link PlayerChanges}.
 */
public final class IgnoreList {

    private final UUID owner;
    private final IgnoreScope scope;
    private final PlayerChanges changes;
    private final Set<UUID> ignored = ConcurrentHashMap.newKeySet();
    /**
     * The players added or removed before the saved list was loaded; the saved entries of these
     * stay out. {@code null} once loaded. Written under this object's lock.
     */
    private volatile @Nullable Set<UUID> changedBeforeLoad = new HashSet<>();

    IgnoreList(UUID owner, IgnoreScope scope, PlayerChanges changes) {
        this.owner = owner;
        this.scope = scope;
        this.changes = changes;
    }

    /**
     * Starts ignoring a player.
     *
     * @param playerId the player to ignore
     * @return {@code true} if the player was not ignored before
     */
    public boolean add(@NotNull UUID playerId) {
        final boolean beforeLoad = this.noteBeforeLoad(playerId);
        final boolean added = this.ignored.add(playerId);
        if (added || beforeLoad) this.changes.ignoreChanged(this.owner, this.scope, playerId, true);
        return added;
    }

    /**
     * Stops ignoring a player.
     *
     * @param playerId the player to hear again
     * @return {@code true} if the player was ignored
     */
    public boolean remove(@NotNull UUID playerId) {
        final boolean beforeLoad = this.noteBeforeLoad(playerId);
        final boolean removed = this.ignored.remove(playerId);
        if (removed || beforeLoad) this.changes.ignoreChanged(this.owner, this.scope, playerId, false);
        return removed;
    }

    /**
     * Tells whether a player is ignored.
     *
     * @param playerId the player
     * @return {@code true} if messages from the player should be hidden
     */
    public boolean contains(@NotNull UUID playerId) {
        return this.ignored.contains(playerId);
    }

    /**
     * Returns the ignored players.
     *
     * @return a live, read-only view
     */
    public @NotNull @Unmodifiable Set<UUID> view() {
        return Collections.unmodifiableSet(this.ignored);
    }

    /** Adds players read from storage, without reporting them back as changes, except those changed since. */
    void addLoaded(Collection<UUID> playerIds) {
        synchronized (this) {
            final Set<UUID> changed = this.changedBeforeLoad;
            if (changed == null) return;
            for (final UUID playerId : playerIds) {
                if (!changed.contains(playerId)) this.ignored.add(playerId);
            }
            this.changedBeforeLoad = null;
        }
    }

    /** Remembers a change made before the saved list was loaded; {@code true} if it was. */
    private boolean noteBeforeLoad(UUID playerId) {
        if (this.changedBeforeLoad == null) return false;
        synchronized (this) {
            final Set<UUID> changed = this.changedBeforeLoad;
            if (changed == null) return false;
            changed.add(playerId);
            return true;
        }
    }
}
