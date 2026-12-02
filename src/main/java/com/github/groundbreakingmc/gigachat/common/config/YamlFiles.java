package com.github.groundbreakingmc.gigachat.common.config;

import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.config.ConfigLocation;
import com.github.groundbreakingmc.mylib.config.SerializerRegistry;
import com.github.groundbreakingmc.mylib.config.bukkit.BukkitYamlFiles;
import com.github.groundbreakingmc.mylib.config.exception.ConfigException;
import com.github.groundbreakingmc.mylib.config.source.bukkit.BukkitYamlSource;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GigaChat's YAML files of one reload, loaded with MyLib's {@link BukkitYamlFiles}. Each file is
 * read once, however many modules use it.
 *
 * <p>The jar holds every file in each {@linkplain #LANGUAGES language}. A new server gets only
 * {@code setup.yml}, where the owner picks the language, and runs on the English files from the jar
 * until the next reload or restart; then {@code setup.yml} goes away and the files are created in
 * that language. The language is kept as {@code language} in {@code config.yml}.
 */
public final class YamlFiles {

    /** The languages the jar has the files in. */
    public static final List<String> LANGUAGES = List.of("en", "ru");

    private static final String SETUP_FILE = "setup.yml";
    private static final String CONFIG_FILE = "config.yml";
    private static final String DEFAULT_LANGUAGE = "en";
    /**
     * Sections whose entries are the server owner's, by file: an update does not bring back the
     * entries they removed, such as a format or a punishment.
     */
    private static final Map<String, Set<String>> OWNER_ENTRIES = Map.of(
            "formats.yml", Set.of("formats"),
            "emojis.yml", Set.of("emojis"),
            "filters.yml", Set.of("normalization.characters", "caps.punishments", "chars.punishments",
                    "spam.punishments", "words.punishments", "ads.punishments")
    );

    private final Plugin plugin;
    private final String language;
    /** Until the setup is done, files are read from the jar's English ones and nothing is written. */
    private final boolean setup;
    private final BukkitYamlFiles files;
    private final Map<String, Config> loaded = new HashMap<>();

    /**
     * Starts the files of one reload in a language, created from the jar as needed.
     *
     * @param plugin   the plugin whose folder and jar hold the files
     * @param language one of {@link #LANGUAGES}
     */
    public YamlFiles(@NotNull Plugin plugin, @NotNull String language) {
        this(plugin, language, false);
    }

    private YamlFiles(Plugin plugin, String language, boolean setup) {
        this.plugin = plugin;
        this.language = language;
        this.setup = setup;
        this.files = new BukkitYamlFiles(plugin.getDataFolder(), path -> plugin.getResource(language + '/' + path));
    }

    /**
     * Starts the files of one reload: finishes the setup if the owner left {@code setup.yml},
     * starts it on a new server, or reads the language from {@code config.yml}.
     *
     * @param plugin the plugin whose folder and jar hold the files
     * @return the files, nothing read yet
     * @throws ConfigException if {@code setup.yml} or {@code config.yml} names an unknown language
     */
    public static @NotNull YamlFiles open(@NotNull Plugin plugin) {
        // setup.yml has no language, so it lies at the top of the jar.
        final BukkitYamlFiles files = new BukkitYamlFiles(plugin);
        final File setup = new File(plugin.getDataFolder(), SETUP_FILE);
        if (setup.isFile()) {
            final String language = language(files.loadExisting(SETUP_FILE));
            if (!setup.delete()) throw new IllegalStateException("Could not delete " + SETUP_FILE + ": check file permissions");
            return new YamlFiles(plugin, language);
        }
        if (!new File(plugin.getDataFolder(), CONFIG_FILE).isFile()) {
            files.create(SETUP_FILE);
            return new YamlFiles(plugin, DEFAULT_LANGUAGE, true);
        }
        return new YamlFiles(plugin, language(files.loadExisting(CONFIG_FILE)));
    }

    /**
     * Returns a file of the plugin folder, read on first use in this reload.
     *
     * @param name    the path inside the plugin folder, such as {@code preferences.yml}
     * @param version the version the jar's file has; every module that reads the file expects the same
     * @return the loaded file
     * @throws ConfigException if the file is not valid YAML
     */
    public synchronized @NotNull Config get(@NotNull String name, double version) {
        Config config = this.loaded.get(name);
        if (config == null) {
            config = this.setup
                    ? this.fromJar(name)
                    : this.files.load(name, version, OWNER_ENTRIES.getOrDefault(name, Set.of()));
            this.loaded.put(name, config);
        }
        return config;
    }

    /**
     * Loads every YAML file of a folder that the owner fills, such as the channels. A missing
     * folder is created with the jar's files first.
     *
     * @param folder   the folder inside the plugin folder
     * @param defaults the names of the jar's files in it
     * @return each file by its name, such as {@code local.yml}, in name order
     * @throws ConfigException if a file is not valid YAML
     */
    public @NotNull Map<String, Config> folder(@NotNull String folder, @NotNull List<String> defaults) {
        if (!this.setup) return this.files.folder(folder, defaults);
        final Map<String, Config> files = new LinkedHashMap<>();
        for (final String name : defaults.stream().sorted().toList()) {
            files.put(name, this.fromJar(folder + '/' + name));
        }
        return files;
    }

    private Config fromJar(String name) {
        try (final InputStream in = this.plugin.getResource(this.language + '/' + name)) {
            if (in == null) throw new IllegalStateException("The jar has no " + this.language + '/' + name);
            try (final Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return new Config(BukkitYamlSource.load(reader), new SerializerRegistry(), new ConfigLocation(name, ""));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + name + " from the jar", e);
        }
    }

    private static String language(Config config) {
        return config.choiceOr("language", DEFAULT_LANGUAGE, LANGUAGES);
    }
}
