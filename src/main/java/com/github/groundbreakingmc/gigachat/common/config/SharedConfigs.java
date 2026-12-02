package com.github.groundbreakingmc.gigachat.common.config;

import com.github.groundbreakingmc.gigachat.common.check.CheckMemory;
import com.github.groundbreakingmc.gigachat.common.command.CommandBinding;
import com.github.groundbreakingmc.gigachat.common.command.CommandCooldown;
import com.github.groundbreakingmc.gigachat.common.emoji.Emojis;
import com.github.groundbreakingmc.gigachat.common.filter.FilterLoader;
import com.github.groundbreakingmc.gigachat.common.format.FormatBook;
import com.github.groundbreakingmc.gigachat.common.text.MessageBody;
import com.github.groundbreakingmc.gigachat.common.filter.Filters;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.config.exception.ConfigException;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;

/**
 * The files every module reads: {@code config.yml}, {@code messages.yml}, {@code formats.yml} and
 * {@code filters.yml}.
 * Each module keeps its settings in a file of its own, such as {@code chat.yml}, or in a section of
 * a file it shares with related modules, such as {@code broadcast} in {@code announcements.yml}, and
 * its messages in a section of {@code messages.yml} named after its id.
 *
 * @param config   {@code config.yml}
 * @param messages {@code messages.yml}
 * @param common   the messages several modules share
 * @param formats  how each kind of message looks, in each format a player may choose
 * @param filters  the filters channels and private messages may list
 * @param emojis   the emojis of {@code emojis.yml}, or none while the emoji module is off
 * @param body     turns what players write into {@code {message}}: colors, links
 * @param files    the module files of this reload, each read once
 * @param memory   what checks such as cooldowns remember about players, kept across reloads
 * @param commandCooldown limits how often a player may run each GigaChat command; modules give it
 *                        to their {@link CommandBinding}s
 */
public record SharedConfigs(@NotNull Config config, @NotNull Config messages, @NotNull CommonMessages common,
                            @NotNull FormatBook formats, @NotNull Filters filters, @NotNull Emojis emojis,
                            @NotNull MessageBody body, @NotNull YamlFiles files, @NotNull CheckMemory memory,
                            @NotNull CommandCooldown commandCooldown) {

    private static final double CONFIG_VERSION = 1.0;
    private static final double MESSAGES_VERSION = 1.0;

    /**
     * Loads the files, creating them from the jar when missing. An outdated file is renamed to a
     * backup and replaced with the new default.
     *
     * @param plugin  the plugin whose folder and jar hold the files
     * @param filters builds the filters
     * @return the loaded files
     * @throws ConfigException if a shared message, a format or a filter cannot be used
     */
    public static @NotNull SharedConfigs load(@NotNull Plugin plugin, @NotNull FilterLoader filters) {
        final YamlFiles files = YamlFiles.open(plugin);
        final Config config = files.get("config.yml", CONFIG_VERSION);
        final Config messages = files.get("messages.yml", MESSAGES_VERSION);
        final Texts texts = new Texts(messages);
        final CommonMessages common = CommonMessages.load(texts);
        final long commandCooldown = config.durationOr("command-cooldown", Duration.ZERO).toMillis();
        return new SharedConfigs(config, messages, common,
                FormatBook.load(files), filters.load(files),
                config.boolOr("modules.emoji", true) ? Emojis.load(files) : Emojis.NONE,
                new MessageBody(config.boolOr("links.enable", true) ? texts.text("common.link", MessageBody.Link.PLACEHOLDERS) : null),
                files,
                filters.memory(),
                new CommandCooldown(commandCooldown, common.cooldown()));
    }

    /**
     * Returns a compiler for the messages of {@code messages.yml}.
     *
     * @return templates are looked up by their full path, such as {@code chat.cooldown}
     */
    public @NotNull Texts messageTexts() {
        return new Texts(this.messages);
    }
}
