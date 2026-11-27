package com.github.groundbreakingmc.gigachat.ignore;

import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.text.Component;

import java.util.List;

/**
 * The ignore module's settings, from {@code preferences.yml} and the {@code ignore} section of
 * {@code messages.yml}. Immutable.
 *
 * @param command                the command name followed by its aliases
 * @param privateMessagesEnabled whether the private messages module is on, so private ignores matter
 */
record IgnoreSettings(List<String> command, boolean privateMessagesEnabled, Messages messages, CommonMessages common) {

    static IgnoreSettings load(Config config, SharedConfigs configs) {
        final Texts texts = configs.messageTexts();
        return new IgnoreSettings(
                config.strListOr("ignore.command", List.of("ignore")),
                configs.config().boolOr("modules.private-messages", true),
                new Messages(
                        texts.text("ignore.usage", Texts.single("command")),
                        texts.component("ignore.self"),
                        texts.component("ignore.private-unavailable"),
                        texts.text("ignore.ignored-chat", Texts.single("name")),
                        texts.text("ignore.ignored-private", Texts.single("name")),
                        texts.text("ignore.unignored-chat", Texts.single("name")),
                        texts.text("ignore.unignored-private", Texts.single("name")),
                        texts.text("ignore.list-chat", Texts.single("names")),
                        texts.text("ignore.list-private", Texts.single("names")),
                        texts.component("ignore.list-empty")
                ),
                configs.common()
        );
    }

    /**
     * Replies of the ignore command. Contexts are the command as typed, a player name, or a
     * comma-separated list of names.
     */
    record Messages(Text<String> usage, Component self, Component privateUnavailable,
                    Text<String> ignoredChat, Text<String> ignoredPrivate,
                    Text<String> unignoredChat, Text<String> unignoredPrivate,
                    Text<String> listChat, Text<String> listPrivate, Component listEmpty) {
    }
}
