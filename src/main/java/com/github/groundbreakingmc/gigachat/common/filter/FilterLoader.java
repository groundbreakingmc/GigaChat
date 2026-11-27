package com.github.groundbreakingmc.gigachat.common.filter;

import com.github.groundbreakingmc.gigachat.common.config.Durations;
import com.github.groundbreakingmc.gigachat.common.check.CheckMemory;
import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.gigachat.common.config.Sounds;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.filter.impl.CapsFilter;
import com.github.groundbreakingmc.gigachat.common.filter.impl.CharsFilter;
import com.github.groundbreakingmc.gigachat.common.filter.impl.Normalizer;
import com.github.groundbreakingmc.gigachat.common.filter.impl.PatternFilter;
import com.github.groundbreakingmc.gigachat.common.filter.impl.SpamFilter;
import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.scheduler.PluginScheduler;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Builds the filters from {@code filters.yml} and keeps what outlives a reload: violation counts,
 * the task that forgets old violations, and the memory of checks such as cooldowns.
 */
public final class FilterLoader {

    private static final String FILE = "filters.yml";
    private static final double VERSION = 1.0;

    private final Plugin plugin;
    private final PluginScheduler scheduler;
    private final ViolationTracker violations = new ViolationTracker();
    private final CheckMemory memory = new CheckMemory();
    private volatile long windowMillis = TimeUnit.HOURS.toMillis(1);
    private PluginScheduler.Task pruning;

    /**
     * Creates the loader.
     *
     * @param plugin    the plugin whose folder and jar hold the file
     * @param scheduler runs punishments and the pruning task
     */
    public FilterLoader(@NotNull Plugin plugin, @NotNull PluginScheduler scheduler) {
        this.plugin = plugin;
        this.scheduler = scheduler;
    }

    /**
     * Returns what checks remember about players, kept across reloads.
     *
     * @return the memory of the spam filter and of cooldowns
     */
    public @NotNull CheckMemory memory() {
        return this.memory;
    }

    /**
     * Starts forgetting violations older than the window every few minutes.
     */
    public void start() {
        this.pruning = this.scheduler.asyncTimer(task -> this.violations.prune(this.windowMillis),
                5, 5, TimeUnit.MINUTES);
    }

    /**
     * Stops the pruning task.
     */
    public void stop() {
        if (this.pruning != null) this.pruning.cancel();
    }

    /**
     * Loads {@code filters.yml}, creating it from the jar when missing.
     *
     * @param files the files of this reload
     * @return the filters
     * @throws ConfigException if a value cannot be used
     */
    public @NotNull Filters load(@NotNull YamlFiles files) {
        final Config config = files.get(FILE, VERSION);
        final Texts texts = new Texts(FILE, config);
        final long window = Durations.millis(config, FILE, "violations.count-for", "60m");

        final Map<String, FilterCheck> checks = new HashMap<>();
        this.add(checks, config, texts, window, "caps", new CapsFilter(
                config.intOr("caps.max-percent", 70),
                config.intOr("caps.min-letters", 6),
                this.action(config, "caps.action", "lowercase", "block").equals("lowercase")));
        this.add(checks, config, texts, window, "chars", new CharsFilter(
                config.strOr("chars.allowed", ""),
                this.censorOrBlock(config, "chars")));
        this.add(checks, config, texts, window, "spam", new SpamFilter(
                config.intOr("spam.history", 5),
                config.intOr("spam.similarity-percent", 85),
                config.intOr("spam.max-similar", 2),
                Durations.millis(config, FILE, "spam.forget-after", "2m"),
                this.memory, System::currentTimeMillis));
        final boolean lookalikes = config.boolOr("normalization.lookalikes", true);
        final Map<Character, Character> characters = this.characters(config);
        this.add(checks, config, texts, window, "words", PatternFilter.words(
                config.strListOr("words.blocked", List.of()),
                config.boolOr("words.whole-words", true),
                config.boolOr("words.stretched", true),
                new Normalizer(lookalikes, characters),
                this.censorOrBlock(config, "words")));
        // Digits stay digits for advertising, or IP addresses would no longer be found.
        characters.keySet().removeIf(Character::isDigit);
        this.add(checks, config, texts, window, "ads", PatternFilter.ads(
                config.strListOr("ads.top-level-domains", List.of("com", "net", "org", "ru")),
                config.strListOr("ads.whitelist", List.of()),
                new Normalizer(lookalikes, characters),
                this.censorOrBlock(config, "ads")));

        this.windowMillis = window;
        return new Filters(checks);
    }

    private void add(Map<String, FilterCheck> checks, Config config, Texts texts, long window,
                     String id, Filter filter) {
        final String message = config.strOr(id + ".message", "");
        final Component notice = message.isEmpty() ? null : texts.component(id + ".message");
        checks.put(id, new FilterCheck(id, filter, notice,
                Sounds.parse(FILE, id + ".sound", config.strOr(id + ".sound", null)),
                this.punishments(config, id), this.violations, window, this.scheduler));
    }

    /** The 'from': 'to' pairs of normalization.characters, one character each. */
    private Map<Character, Character> characters(Config config) {
        final Config section = config.sectionOr("normalization.characters", null);
        final Map<Character, Character> characters = new HashMap<>();
        if (section == null) return characters;
        for (final String from : section.keys(false)) {
            final String to = section.strOr(from, "");
            if (from.length() != 1 || to.length() != 1) {
                throw new ConfigException(FILE, "normalization.characters." + from,
                        "must map one character to one character, such as '0': 'o'");
            }
            characters.put(from.charAt(0), to.charAt(0));
        }
        return characters;
    }

    private Map<Integer, List<String>> punishments(Config config, String id) {
        final Config section = config.sectionOr(id + ".punishments", null);
        if (section == null) return Map.of();
        final Map<Integer, List<String>> punishments = new HashMap<>();
        for (final String key : section.keys(false)) {
            final int count;
            try {
                count = Integer.parseInt(key);
            } catch (NumberFormatException e) {
                throw new ConfigException(FILE, id + ".punishments." + key, "must be a violation count, such as 3");
            }
            punishments.put(count, section.strListOr(key, List.of()));
        }
        return punishments;
    }

    /** {@code censor} gives the censor character; {@code block} gives {@code null}. */
    private @Nullable String censorOrBlock(Config config, String id) {
        if (this.action(config, id + ".action", "censor", "block").equals("block")) return null;
        final String censor = config.strOr(id + ".censor", "*");
        if (censor.isEmpty()) throw new ConfigException(FILE, id + ".censor", "must not be empty");
        return censor;
    }

    private String action(Config config, String path, String first, String second) {
        final String action = config.strOr(path, first).toLowerCase(Locale.ROOT);
        if (!action.equals(first) && !action.equals(second)) {
            throw new ConfigException(FILE, path, "must be " + first + " or " + second + ", got '" + action + "'");
        }
        return action;
    }
}
