package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.common.text.Template;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * One message rendered in each format that does not depend on the viewer, once for everyone who
 * sees it in that format: the console, recipients and spies. For formats rendered per viewer, the
 * sender's placeholder values can be taken once and shared by every render. Thread-safe.
 */
public final class SharedRenders {

    SharedRenders() {
    }

    private final Map<Template<ChatView>, Component> byFormat = new IdentityHashMap<>(4);
    private volatile @Nullable Map<String, Component> senderValues;

    /** The sender's {@code sender:} values taken for this message, or {@code null} to read them live. */
    @Nullable Map<String, Component> senderValues() {
        return this.senderValues;
    }

    /** Keeps the sender's values for every later render of this message. */
    void senderValues(@NotNull Map<String, Component> values) {
        this.senderValues = values;
    }

    /** Returns the message in a format, rendering it on first use. */
    Component of(Template<ChatView> format, ChatLine line) {
        synchronized (this.byFormat) {
            final Component rendered = this.byFormat.get(format);
            if (rendered != null) return rendered;
        }
        // Compacted once for everyone who gets it: formats leave empty parents and repeated styles,
        // and a flat tree makes a smaller packet and is cheaper to serialize.
        final Component rendered = format.text().render(new ChatView(line, null)).compact();
        synchronized (this.byFormat) {
            final Component first = this.byFormat.putIfAbsent(format, rendered);
            return first != null ? first : rendered;
        }
    }
}
