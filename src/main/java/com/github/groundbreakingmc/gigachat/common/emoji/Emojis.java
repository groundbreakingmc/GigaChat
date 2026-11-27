package com.github.groundbreakingmc.gigachat.common.emoji;

import com.github.groundbreakingmc.gigachat.common.check.CheckResult;
import com.github.groundbreakingmc.gigachat.common.check.MessageCheck;
import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import com.github.groundbreakingmc.mylib.config.Config;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The emojis of {@code emojis.yml}: short codes such as {@code :heart:} that become a character
 * such as ❤ when a player writes them. Immutable: a reload builds new emojis.
 */
public final class Emojis {

    /** No emojis, while the emoji module is off. */
    public static final Emojis NONE = new Emojis(Map.of());

    private static final String FILE = "emojis.yml";
    private static final double VERSION = 1.0;

    private final Map<String, Emoji> byCode;
    private final @Nullable Pattern codes;

    private Emojis(Map<String, Emoji> byCode) {
        // Kept in file order: it is the order the chat box suggests the codes in.
        this.byCode = Collections.unmodifiableMap(new LinkedHashMap<>(byCode));
        // Longer codes first, so ":heart_eyes:" is not read as ":heart" and the rest.
        final List<String> sorted = new ArrayList<>(byCode.keySet());
        sorted.sort(Comparator.comparingInt(String::length).reversed());
        this.codes = sorted.isEmpty() ? null
                : Pattern.compile(String.join("|", sorted.stream().map(Pattern::quote).toList()));
    }

    /**
     * Loads {@code emojis.yml}, creating it from the jar when missing.
     *
     * @param files the files of this reload
     * @return the emojis
     * @throws ConfigException if an emoji has no text
     */
    public static @NotNull Emojis load(@NotNull YamlFiles files) {
        final Config config = files.get(FILE, VERSION);
        final Config section = config.sectionOr("emojis", null);
        if (section == null) return NONE;

        final Map<String, Emoji> byCode = new LinkedHashMap<>();
        for (final String code : section.keys(false)) {
            final Config entry = section.sectionOr(code, null);
            final String text = entry != null ? entry.strOr("text", "") : section.strOr(code, "");
            if (text.isEmpty()) throw new ConfigException(FILE, "emojis." + code, "has no text");
            final String permission = entry != null ? entry.strOr("permission", "") : "";
            byCode.put(code, new Emoji(text, permission.isEmpty() ? null : permission));
        }
        return new Emojis(byCode);
    }

    /**
     * Returns the codes a player may use, for chat completion.
     *
     * @param player the player
     * @return the codes, in file order
     */
    public @NotNull List<String> codesFor(@NotNull Player player) {
        final List<String> codes = new ArrayList<>(this.byCode.size());
        for (final Map.Entry<String, Emoji> emoji : this.byCode.entrySet()) {
            if (emoji.getValue().allows(player)) codes.add(emoji.getKey());
        }
        return codes;
    }

    /**
     * Returns the emojis as a message check, to run after the filters so they do not censor the
     * emojis themselves.
     *
     * @return a check that replaces codes the sender may use
     */
    public @NotNull MessageCheck check() {
        return (sender, text) -> {
            final String replaced = this.replace(sender, text);
            return replaced == text ? CheckResult.PASS : new CheckResult.Rewrite(replaced, null);
        };
    }

    /** Returns the same instance when nothing was replaced. */
    private String replace(Player sender, String text) {
        if (this.codes == null) return text;
        final Matcher matcher = this.codes.matcher(text);
        StringBuilder replaced = null;
        int copied = 0;
        while (matcher.find()) {
            final Emoji emoji = this.byCode.get(matcher.group());
            if (!emoji.allows(sender)) continue;
            if (replaced == null) replaced = new StringBuilder(text.length());
            replaced.append(text, copied, matcher.start()).append(emoji.text());
            copied = matcher.end();
        }
        return replaced == null ? text : replaced.append(text, copied, text.length()).toString();
    }

    /**
     * One emoji.
     *
     * @param text       what the code becomes
     * @param permission needed to use it, or {@code null} for everyone
     */
    private record Emoji(String text, @Nullable String permission) {

        boolean allows(Player player) {
            return this.permission == null || player.hasPermission(this.permission);
        }
    }
}
