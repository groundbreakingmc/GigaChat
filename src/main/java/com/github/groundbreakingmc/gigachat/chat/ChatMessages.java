package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * The chat module's messages, from the {@code chat} section of {@code messages.yml}.
 *
 * @param noOneHeard shown when nobody received a message
 */
public record ChatMessages(@NotNull Component noOneHeard) {

    /**
     * Compiles the messages.
     *
     * @param configs the loaded shared files
     * @return the messages
     */
    public static @NotNull ChatMessages load(@NotNull SharedConfigs configs) {
        final Texts texts = configs.messageTexts();
        return new ChatMessages(texts.component("chat.no-one-heard"));
    }
}
