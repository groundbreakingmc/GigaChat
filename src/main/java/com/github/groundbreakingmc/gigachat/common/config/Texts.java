package com.github.groundbreakingmc.gigachat.common.config;

import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gigachat.common.text.Template;
import com.github.groundbreakingmc.gikymessage.ResolverFactory;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.gikymessage.TextFormatException;
import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.logging.Logger;

/**
 * Compiles GikyMessage templates from one config file and names the file and path in every error.
 */
public final class Texts {

    private final String fileName;
    private final Config config;

    /**
     * Creates a compiler for one file.
     *
     * @param fileName the file name shown in errors
     * @param config   the loaded file
     */
    public Texts(@NotNull String fileName, @NotNull Config config) {
        this.fileName = fileName;
        this.config = config;
    }

    /**
     * Returns the placeholders of a message whose only value is a string, such as a player name.
     *
     * @param key the placeholder name without braces
     * @return resolves {@code {key}} to the render context
     */
    public static @NotNull ResolverFactory<String> single(@NotNull String key) {
        return name -> name.equals(key) ? (text, value) -> value.text(text) : null;
    }

    /**
     * Compiles a template with placeholders.
     *
     * @param path      the path of the template
     * @param resolvers the placeholders the template may use
     * @param <C>       the render context
     * @return the compiled template
     * @throws ConfigException if the path is missing, the template is broken or uses an unknown placeholder
     */
    public <C> @NotNull Text<C> text(@NotNull String path, @NotNull ResolverFactory<C> resolvers) {
        final Text<C> text = this.compile(path, resolvers);
        for (final String key : text.keys()) {
            if (resolvers.resolve(key) == null) {
                throw new ConfigException(this.fileName, path, "unknown placeholder {" + key + "}");
            }
        }
        return text;
    }

    /**
     * Compiles a template whose placeholders refer to players, such as a chat format. Unknown
     * placeholders do not fail the load: they are logged and stay as {@code {key}}, since a
     * PlaceholderAPI expansion may simply not be installed yet.
     *
     * @param path         the path of the template
     * @param placeholders the placeholders of this kind of message
     * @param logger       receives warnings about unknown placeholders
     * @param <C>          the render context
     * @return the compiled template
     * @throws ConfigException if the path is missing or the template is broken
     */
    public <C> @NotNull Template<C> template(@NotNull String path, @NotNull Placeholders<C> placeholders,
                                             @NotNull Logger logger) {
        final String raw = this.raw(path);
        try {
            return placeholders.compile(raw, warning -> logger.warning(this.fileName + ", '" + path + "': " + warning));
        } catch (TextFormatException e) {
            throw new ConfigException(this.fileName, path, e.getMessage());
        }
    }

    /**
     * Compiles a template without placeholders into its component.
     *
     * @param path the path of the template
     * @return the component
     * @throws ConfigException if the path is missing, the template is broken or uses a placeholder
     */
    public @NotNull Component component(@NotNull String path) {
        return this.text(path, key -> null).render();
    }

    private String raw(String path) {
        final String raw = this.config.strOr(path, null);
        if (raw == null) throw new ConfigException(this.fileName, path, "is missing");
        return raw;
    }

    private <C> Text<C> compile(String path, ResolverFactory<C> resolvers) {
        final String raw = this.raw(path);
        try {
            return Text.of(raw, resolvers);
        } catch (TextFormatException e) {
            throw new ConfigException(this.fileName, path, e.getMessage());
        }
    }
}
