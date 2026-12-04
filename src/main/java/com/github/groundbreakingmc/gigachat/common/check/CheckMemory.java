package com.github.groundbreakingmc.gigachat.common.check;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * What checks remember about players, kept across reloads: a check built from the new settings
 * takes the memory of the check of the same key it replaces. Thread-safe.
 */
public final class CheckMemory {

    private final Map<String, Object> byKey = new ConcurrentHashMap<>();

    /**
     * Returns the memory of one check, created on first use.
     *
     * @param key    names the check, such as {@code cooldown:gigachat.bypass.cooldown.global}; one key
     *               always holds a memory of one type
     * @param create creates the memory, which must be thread-safe
     * @param <T>    the memory's type
     * @return the memory
     */
    @SuppressWarnings("unchecked")
    public <T> @NotNull T of(@NotNull String key, @NotNull Supplier<T> create) {
        return (T) this.byKey.computeIfAbsent(key, k -> create.get());
    }
}
