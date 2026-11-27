package com.github.groundbreakingmc.gigachat;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import org.bukkit.configuration.file.YamlConfiguration;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.Locale;

/**
 * Downloads the libraries GigaChat needs before it loads: the connection pool, and the database
 * driver only for the database {@code config.yml} chooses. SQLite and MySQL drivers ship with
 * Paper, so a server on SQLite downloads none.
 */
@SuppressWarnings("UnstableApiUsage") // Paper's plugin loader API is marked experimental on older versions
public final class GigaChatLoader implements PluginLoader {

    private static final String CENTRAL_MIRROR = "https://maven-central.storage-download.googleapis.com/maven2";

    @Override
    public void classloader(@NotNull PluginClasspathBuilder classpathBuilder) {
        final MavenLibraryResolver resolver = new MavenLibraryResolver();
        // Paper asks plugins to use this mirror instead of Maven Central itself. Written out, not
        // read from MavenLibraryResolver.MAVEN_CENTRAL_DEFAULT_MIRROR: that field is read at run
        // time and older Paper versions do not have it.
        resolver.addRepository(new RemoteRepository.Builder("central", "default", centralMirror()).build());
        resolver.addDependency(library("com.zaxxer:HikariCP:7.0.0"));

        switch (storageType(classpathBuilder.getContext().getDataDirectory().toFile())) {
            case "mariadb" -> resolver.addDependency(library("org.mariadb.jdbc:mariadb-java-client:3.5.11"));
            case "postgresql" -> resolver.addDependency(library("org.postgresql:postgresql:42.7.14"));
            default -> {
                // SQLite and MySQL: the server has the driver.
            }
        }
        classpathBuilder.addLibrary(resolver);
    }

    /** The mirror Paper itself would use: its environment variable, its system property, or its default. */
    private static String centralMirror() {
        final String fromEnvironment = System.getenv("PAPER_DEFAULT_CENTRAL_REPOSITORY");
        if (fromEnvironment != null && !fromEnvironment.isBlank()) return fromEnvironment;
        return System.getProperty("org.bukkit.plugin.java.LibraryLoader.centralURL", CENTRAL_MIRROR);
    }

    /** The storage type from config.yml; sqlite before the file exists, as its default says. */
    private static String storageType(File dataFolder) {
        final File config = new File(dataFolder, "config.yml");
        if (!config.isFile()) return "sqlite";
        return YamlConfiguration.loadConfiguration(config).getString("storage.type", "sqlite").toLowerCase(Locale.ROOT);
    }

    private static Dependency library(String coordinates) {
        return new Dependency(new DefaultArtifact(coordinates), null);
    }
}
