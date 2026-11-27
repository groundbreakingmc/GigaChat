package com.github.groundbreakingmc.gigachat.privatemessage;

import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * A private message: the render context of its formats. One side may be the console instead of
 * a player.
 *
 * @param sender  the player who wrote it, or {@code null} for the console
 * @param target  the player it is for, or {@code null} for the console
 * @param console the placeholder values of the console side, from {@link Placeholders#nameValues};
 *                {@code null} when both sides are players
 * @param text    the message after the checks
 * @param body    the text with colors and links, or {@code null} when it is plain text
 * @param style   the sender's message style for {@code {color}}, empty for none
 */
public record PrivateMessage(@Nullable Player sender, @Nullable Player target,
                             @Nullable Map<String, Component> console, @NotNull String text,
                             @Nullable Component body, @NotNull String style) {

    /**
     * Describes the placeholders of private message formats: the sender's keys under
     * {@code sender:}, the recipient's under {@code target:}, plus {@code {message}}.
     *
     * @param integrations        where prefixes and PlaceholderAPI values come from
     * @param miniMessagePrefixes {@code true} if prefixes and suffixes are written in MiniMessage
     * @return the placeholders
     */
    static @NotNull Placeholders<PrivateMessage> placeholders(@NotNull Integrations integrations,
                                                             boolean miniMessagePrefixes) {
        return Placeholders.<PrivateMessage>builder(integrations, miniMessagePrefixes)
                .sender(PrivateMessage::sender, message -> message.sender() == null ? message.console() : null)
                .player("target", PrivateMessage::target, message -> message.target() == null ? message.console() : null)
                .own("message", (message, value) -> {
                    if (message.body() == null) value.text(message.text());
                    else value.component(message.body());
                })
                .own("color", (message, value) -> value.text(message.style()))
                .build();
    }
}
