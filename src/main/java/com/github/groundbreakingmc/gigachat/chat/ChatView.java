package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A chat message as one viewer sees it: the render context of channel formats.
 *
 * @param line         the message
 * @param viewer       the player who sees it, or {@code null} for the console and for formats that
 *                     do not depend on the viewer
 * @param deleteButton shown in place of {@code {del}}, or {@code null} for those who may not delete
 */
public record ChatView(@NotNull ChatLine line, @Nullable Player viewer, @Nullable Component deleteButton) {

    /**
     * Creates a view without the delete button.
     *
     * @param line   the message
     * @param viewer the player who sees it, or {@code null} for the console and for formats that
     *               do not depend on the viewer
     */
    public ChatView(@NotNull ChatLine line, @Nullable Player viewer) {
        this(line, viewer, null);
    }

    /**
     * Describes the placeholders of chat formats: the sender's keys under {@code sender:}, the
     * viewer's under {@code viewer:}, relational ones under {@code rel:}, plus {@code {message}},
     * {@code {channel}}, {@code {color}}, the sender's message style for {@code style:}, and
     * {@code {del}}, the delete button.
     *
     * @param integrations        where prefixes and PlaceholderAPI values come from
     * @param miniMessagePrefixes {@code true} if prefixes and suffixes are written in MiniMessage
     * @return the placeholders
     */
    public static @NotNull Placeholders<ChatView> placeholders(@NotNull Integrations integrations,
                                                              boolean miniMessagePrefixes) {
        return Placeholders.<ChatView>builder(integrations, miniMessagePrefixes)
                .sender(view -> view.line().sender().player(), view -> view.line().sender().remote() != null
                        ? view.line().sender().remote().values()
                        : view.line().renders().senderValues())
                .viewer(ChatView::viewer)
                .own("message", (view, value) -> {
                    final var body = view.line().body();
                    if (body == null) value.text(view.line().text());
                    else value.component(body);
                })
                .own("channel", (view, value) -> value.component(view.line().channel().prefix()))
                .own("color", (view, value) -> value.text(view.line().sender().style()))
                .own("del", (view, value) -> value.component(view.deleteButton() != null
                        ? view.deleteButton()
                        : Component.empty()))
                .build();
    }
}
