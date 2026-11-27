package com.github.groundbreakingmc.gigachat.common.format;

import com.github.groundbreakingmc.gigachat.common.text.Template;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * One kind of message, such as {@code chat} or {@code broadcast}, compiled for every format of
 * {@code formats.yml}.
 *
 * @param <C> the render context
 */
public final class FormatSelector<C> {

    private final Map<String, Template<C>> byName;
    private final Template<C> fallback;
    private final Set<String> senderKeys;
    private final boolean viewerDependent;

    FormatSelector(Map<String, Template<C>> byName, Template<C> fallback) {
        this.byName = Map.copyOf(byName);
        this.fallback = fallback;
        final Set<String> keys = new HashSet<>();
        boolean viewerDependent = fallback.viewerDependent();
        for (final Template<C> template : this.byName.values()) {
            keys.addAll(template.senderKeys());
            viewerDependent |= template.viewerDependent();
        }
        this.senderKeys = Set.copyOf(keys);
        this.viewerDependent = viewerDependent;
    }

    /**
     * Tells whether any format of this message depends on the viewer.
     *
     * @return {@code true} if some format is rendered once per viewer
     */
    public boolean viewerDependent() {
        return this.viewerDependent;
    }

    /**
     * Returns the template of a format.
     *
     * @param format the format name from {@link FormatChoice#of}, or {@code null} for the default
     * @return its template, or the default one if there is no such format
     */
    public @NotNull Template<C> get(@Nullable String format) {
        if (format == null) return this.fallback;
        return this.byName.getOrDefault(format, this.fallback);
    }

    /**
     * Returns the template of the {@code default} format, which the console sees.
     *
     * @return the default template
     */
    public @NotNull Template<C> fallback() {
        return this.fallback;
    }

    /**
     * Returns every {@code sender:} key any format of this message uses.
     *
     * @return the keys whose values a message to other servers carries, so that each viewer there
     * can see it in their own format
     */
    public @NotNull Set<String> senderKeys() {
        return this.senderKeys;
    }
}
