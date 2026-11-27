package com.github.groundbreakingmc.gigachat.common.check;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What checks remember about players, kept across reloads: a check built from the new settings
 * takes the memory of the check of the same key it replaces. Thread-safe.
 */
public final class CheckMemory {

    private final Map<String, Map<UUID, ?>> byKey = new ConcurrentHashMap<>();

    /**
     * Returns the memory of one check, created empty on first use.
     *
     * @param key names the check, such as {@code cooldown:gigachat.bypass.cooldown.global}; one key
     *            always holds values of one type
     * @param <T> what the check keeps per player
     * @return the per-player values, thread-safe
     */
    @SuppressWarnings("unchecked")
    public <T> @NotNull Map<UUID, T> of(@NotNull String key) {
        return (Map<UUID, T>) this.byKey.computeIfAbsent(key, k -> new ConcurrentHashMap<UUID, T>());
    }
}
