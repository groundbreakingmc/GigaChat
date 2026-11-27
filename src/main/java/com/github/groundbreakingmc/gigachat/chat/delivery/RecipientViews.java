package com.github.groundbreakingmc.gigachat.chat.delivery;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import com.github.groundbreakingmc.gigachat.chat.ChatView;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.groundbreakingmc.gigachat.common.text.Template;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * What each recipient of one message sees, rendered as few times as possible: once per format
 * the recipients chose, shared with the console line, once more per format with the delete button
 * in place of {@code {del}} for moderators, and per recipient only for viewer-dependent formats.
 * Identical views are the same instance, so a delivery can encode each once.
 */
final class RecipientViews {

    private final ChatLine line;
    private final FormatChoice formats;
    private final @Nullable MessageDeletion deletion;
    /** By format name: formats that share a template may still have buttons of their own. */
    private final Map<String, Component> sharedWithButton = new HashMap<>(2);

    RecipientViews(ChatLine line, FormatChoice formats, @Nullable MessageDeletion deletion) {
        this.line = line;
        this.formats = formats;
        this.deletion = deletion;
    }

    View of(Player recipient) {
        final String formatName = this.formats.of(recipient);
        final Template<ChatView> format = this.line.channel().template(this.line, formatName, false);
        final boolean button = this.deletion != null && this.deletion.showsButton(recipient);
        if (format.viewerDependent()) {
            final Component content = format.text().render(new ChatView(this.line, recipient));
            if (!button) return new View(content, content);
            final Component shown = format.text().render(
                    new ChatView(this.line, recipient, this.deletion.button(formatName, this.line.id())));
            return new View(shown, content);
        }
        final Component content = this.line.render(format);
        if (!button) return new View(content, content);
        return new View(this.sharedWithButton.computeIfAbsent(formatName, name -> format.text().render(
                new ChatView(this.line, null, this.deletion.button(name, this.line.id())))), content);
    }

    /** Remembers what a recipient saw, for redrawing after a deletion. */
    void sent(Player recipient, View view) {
        if (this.deletion != null) this.deletion.record(recipient, this.line.id(), view.shown(), view.content());
    }

    /**
     * One recipient's view.
     *
     * @param shown   what is sent
     * @param content the message without the delete button; the same instance as {@code shown}
     *                for recipients without it
     */
    record View(Component shown, Component content) {
    }
}
