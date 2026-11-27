package com.github.groundbreakingmc.gigachat.common.config;

import com.github.groundbreakingmc.mylib.config.Config;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads times from the config files, written with a unit: {@code 500ms}, {@code 5s}, {@code 1.5s},
 * {@code 2m}. GigaChat keeps every time in milliseconds. {@code 0} needs no unit.
 */
public final class Durations {

    private static final Pattern DURATION = Pattern.compile("(\\d+(?:\\.\\d+)?)(ms|s|m)");

    private Durations() {
    }

    /**
     * Reads a time.
     *
     * @param config   the file or section
     * @param fileName the file's name, for errors
     * @param path     where the time is
     * @param def      the time when the path is missing, such as {@code 5s}
     * @return the time in milliseconds
     * @throws ConfigException if the value is not a time with a unit
     */
    public static long millis(@NotNull Config config, @NotNull String fileName, @NotNull String path, @NotNull String def) {
        final String written = config.strOr(path, null);
        if (written != null) return parse(written, fileName, path);
        // A bare number is read as a number, not as text.
        final double number = config.doubleOr(path, Double.NaN);
        if (Double.isNaN(number)) return parse(def, fileName, path);
        if (number == 0) return 0;
        throw new ConfigException(fileName, path, "needs a unit: ms, s or m, such as 5s");
    }

    private static long parse(String written, String fileName, String path) {
        final String trimmed = written.trim().toLowerCase(Locale.ROOT);
        if (trimmed.equals("0")) return 0;
        final Matcher matcher = DURATION.matcher(trimmed);
        if (!matcher.matches()) {
            throw new ConfigException(fileName, path, "'" + written + "' is not a time: write it with ms, s or m, such as 5s");
        }
        final double amount = Double.parseDouble(matcher.group(1));
        final long unit = switch (matcher.group(2)) {
            case "ms" -> 1L;
            case "s" -> 1_000L;
            default -> 60_000L;
        };
        return Math.round(amount * unit);
    }
}
