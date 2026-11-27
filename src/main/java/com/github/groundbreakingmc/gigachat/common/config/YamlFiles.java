package com.github.groundbreakingmc.gigachat.common.config;

import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.config.ConfigFactory;
import com.github.groundbreakingmc.mylib.config.SerializerRegistry;
import com.github.groundbreakingmc.mylib.config.bukkit.BukkitYamlUpdater;
import com.github.groundbreakingmc.mylib.config.source.bukkit.BukkitYamlSource;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * GigaChat's YAML files of one reload, read with Bukkit's YAML and MyLib's {@link Config}. Each file
 * is read once, however many modules use it.
 *
 * <p>The jar holds every file in each {@linkplain #LANGUAGES language}. A new server gets only
 * {@code setup.yml}, where the owner picks the language, and runs on the English files from the jar
 * until the next reload or restart; then {@code setup.yml} goes away and the files are created in
 * that language. The language is kept as {@code language} in {@code config.yml}.
 *
 * <p>A missing file is created from the jar. A file with another {@code config-version} than the
 * jar's is backed up and updated: it keeps what the owner set and gets the jar's new keys. A file
 * that is not valid YAML stops the loading.
 */
public final class YamlFiles {

    /** The languages the jar has the files in. */
    public static final List<String> LANGUAGES = List.of("en", "ru");

    private static final String SETUP_FILE = "setup.yml";
    private static final String CONFIG_FILE = "config.yml";
    private static final String DEFAULT_LANGUAGE = "en";
    private static final String VERSION_PATH = "config-version";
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
        final File folder = plugin.getDataFolder();
        final File setup = new File(folder, SETUP_FILE);
        if (setup.isFile()) {
            final String language = language(load(setup), SETUP_FILE);
            if (!setup.delete()) throw new IllegalStateException("Could not delete " + SETUP_FILE + ": check file permissions");
            return new YamlFiles(plugin, language);
        }
        final File config = new File(folder, CONFIG_FILE);
        if (!config.isFile()) {
            copy(plugin.getResource(SETUP_FILE), setup, SETUP_FILE);
            return new YamlFiles(plugin, DEFAULT_LANGUAGE, true);
        }
        return new YamlFiles(plugin, language(load(config), CONFIG_FILE));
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
            config = this.setup ? this.fromJar(name) : this.fromFolder(name, version);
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
        final Map<String, Config> files = new LinkedHashMap<>();
        if (this.setup) {
            for (final String name : defaults.stream().sorted().toList()) {
                files.put(name, this.fromJar(folder + '/' + name));
            }
            return files;
        }

        final File directory = new File(this.plugin.getDataFolder(), folder);
        if (!directory.isDirectory()) {
            for (final String name : defaults) {
                copy(this.resource(folder + '/' + name), new File(directory, name), folder + '/' + name);
            }
        }
        final File[] found = directory.listFiles((dir, name) -> name.endsWith(".yml"));
        if (found == null) return files;
        Arrays.sort(found);
        for (final File file : found) {
            files.put(file.getName(), load(file));
        }
        return files;
    }

    /**
     * Loads a file that has no default in the jar, such as a channel file a server owner added.
     *
     * @param file the file
     * @return the loaded file
     * @throws ConfigException if the file is not valid YAML
     */
    public static @NotNull Config load(@NotNull File file) {
        return new Config(new BukkitYamlSource(read(file, file.getName())), new SerializerRegistry());
    }

    private Config fromFolder(String name, double version) {
        return ConfigFactory.of(new File(this.plugin.getDataFolder(), name), resource -> this.resource(name))
                .version(version)
                .backend(file -> new BukkitYamlSource(read(file, name)))
                .updater(new BukkitYamlUpdater(VERSION_PATH, OWNER_ENTRIES.getOrDefault(name, Set.of())))
                .load();
    }

    private Config fromJar(String name) {
        final YamlConfiguration yaml = new YamlConfiguration();
        try (final InputStream in = this.resource(name)) {
            if (in == null) throw new IllegalStateException("The jar has no " + this.language + '/' + name);
            try (final Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                yaml.load(reader);
            }
        } catch (InvalidConfigurationException e) {
            throw new ConfigException(name, "is not valid YAML: " + e.getMessage());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + name + " from the jar", e);
        }
        return new Config(new BukkitYamlSource(yaml), new SerializerRegistry());
    }

    private @Nullable InputStream resource(String name) {
        return this.plugin.getResource(this.language + '/' + name);
    }

    private static String language(Config config, String fileName) {
        final String language = config.strOr("language", DEFAULT_LANGUAGE).trim().toLowerCase(Locale.ROOT);
        if (!LANGUAGES.contains(language)) {
            throw new ConfigException(fileName, "language", "must be one of " + String.join(", ", LANGUAGES)
                    + ", got '" + language + "'");
        }
        return language;
    }

    private static YamlConfiguration read(File file, String name) {
        final YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (InvalidConfigurationException e) {
            throw new ConfigException(name, "is not valid YAML: " + e.getMessage());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + name, e);
        }
        return yaml;
    }

    private static void copy(@Nullable InputStream resource, File file, String name) {
        try (final InputStream in = resource) {
            if (in == null) throw new IllegalStateException("The jar has no " + name);
            Files.createDirectories(file.toPath().getParent());
            Files.copy(in, file.toPath());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create " + name, e);
        }
    }
}
