package com.github.groundbreakingmc.gigachat.common.config;

import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * Messages several modules share, from the {@code common} section of {@code messages.yml}.
 *
 * @param noPermission   shown when a command needs a permission the sender lacks
 * @param playerOnly     shown when the console runs a command for players
 * @param cooldown       shown while a cooldown lasts; its context is the remaining time in milliseconds
 * @param playerNotFound shown when no online player has the given name; its context is the name as typed
 * @param emptyMessage   shown when a message would show nothing, such as a color code alone
 */
public record CommonMessages(@NotNull Component noPermission,
                             @NotNull Component playerOnly,
                             @NotNull Text<Long> cooldown,
                             @NotNull Text<String> playerNotFound,
                             @NotNull Component emptyMessage) {

    /**
     * Compiles the messages.
     *
     * @param texts the compiler of {@code messages.yml}
     * @return the messages
     */
    static @NotNull CommonMessages load(@NotNull Texts texts) {
        return new CommonMessages(
                texts.component("common.no-permission"),
                texts.component("common.player-only"),
                texts.text("common.cooldown", key -> key.equals("seconds")
                        ? (remaining, value) -> value.text(String.format(Locale.ROOT, "%.1f", remaining / 1000.0))
                        : null),
                texts.text("common.player-not-found", Texts.single("name")),
                texts.component("common.empty-message")
        );
    }
}
