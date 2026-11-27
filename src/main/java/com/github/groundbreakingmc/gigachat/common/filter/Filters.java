package com.github.groundbreakingmc.gigachat.common.filter;

import com.github.groundbreakingmc.gigachat.common.check.MessageCheck;
import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * The filters of {@code filters.yml}, by name. Immutable: a reload builds new filters.
 *
 * <p>Channels and private messages that list the same filter share one instance, so spam in
 * one channel counts toward spam in another.
 */
public final class Filters {

    private final Map<String, FilterCheck> checks;

    Filters(Map<String, FilterCheck> checks) {
        this.checks = Map.copyOf(checks);
    }

    /**
     * Returns the checks a config lists.
     *
     * @param ids      the filter names, in the order they run
     * @param fileName the file that lists them, for errors
     * @param path     the path of the list, for errors
     * @return the checks
     * @throws ConfigException if a name is not in {@code filters.yml}
     */
    public @NotNull List<MessageCheck> select(@NotNull List<String> ids, @NotNull String fileName, @NotNull String path) {
        final List<MessageCheck> selected = new ArrayList<>(ids.size());
        for (final String id : ids) {
            final FilterCheck check = this.checks.get(id);
            if (check == null) {
                throw new ConfigException(fileName, path, "unknown filter '" + id + "'; filters.yml has "
                        + String.join(", ", new TreeSet<>(this.checks.keySet())));
            }
            selected.add(check);
        }
        return selected;
    }
}
