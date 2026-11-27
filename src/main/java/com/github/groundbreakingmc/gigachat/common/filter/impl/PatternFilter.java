package com.github.groundbreakingmc.gigachat.common.filter.impl;

import com.github.groundbreakingmc.gigachat.common.filter.Filter;
import com.github.groundbreakingmc.gigachat.common.filter.Verdict;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds text that matches a pattern: forbidden words, advertising. Each match is censored or the
 * message is blocked.
 */
public final class PatternFilter implements Filter {

    private static final Pattern NOT_LETTER_OR_DIGIT = Pattern.compile("[^\\p{L}\\p{N}]+");

    /** Between two letters of a word: up to two characters that are neither letters nor digits. */
    private static final String SEPARATOR = "[^\\p{L}\\p{N}]{0,2}";

    private final Pattern pattern;
    private final Normalizer normalizer;
    private final @Nullable String censor;
    private final Predicate<String> allowed;

    private PatternFilter(Pattern pattern, Normalizer normalizer, @Nullable String censor, Predicate<String> allowed) {
        this.pattern = pattern;
        this.normalizer = normalizer;
        this.censor = censor;
        this.allowed = allowed;
    }

    /**
     * Finds forbidden words, in any case and through the normalizer's stand-ins.
     *
     * @param words      the words
     * @param wholeWords {@code true} to match whole words only, so "class" does not match "ass"
     * @param stretched  {@code true} to also match repeated letters ("heeello") and letters split
     *                   by symbols or spaces ("h.e.l.l.o")
     * @param normalizer maps the text before matching
     * @param censor     repeated over each match, or {@code null} to block the message
     * @return the filter
     */
    public static @NotNull PatternFilter words(@NotNull List<String> words, boolean wholeWords, boolean stretched,
                                               @NotNull Normalizer normalizer, @Nullable String censor) {
        final String alternatives = String.join("|", words.stream()
                .filter(word -> !word.isBlank())
                .map(word -> wordPattern(normalizer.normalize(word.trim()), stretched))
                .toList());
        // An empty list must match nothing, not every empty string.
        final String body = alternatives.isEmpty() ? "(?!)" : "(?:" + alternatives + ")";
        final String regex = wholeWords ? "(?<![\\p{L}\\p{N}])" + body + "(?![\\p{L}\\p{N}])" : body;
        // No case flags: the normalizer already lowercases.
        return new PatternFilter(Pattern.compile(regex), normalizer, censor, match -> false);
    }

    /** "ab" is "ab", or with stretching "a+[sep]b+": every letter may repeat, symbols may split them. */
    private static String wordPattern(String word, boolean stretched) {
        if (!stretched) return Pattern.quote(word);
        final StringBuilder pattern = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            final char c = word.charAt(i);
            if (Character.isWhitespace(c)) {
                pattern.append("[^\\p{L}\\p{N}]+");
                continue;
            }
            if (i > 0 && !Character.isWhitespace(word.charAt(i - 1))) pattern.append(SEPARATOR);
            pattern.append(Pattern.quote(String.valueOf(c))).append('+');
        }
        return pattern.toString();
    }

    /**
     * Finds IP addresses and domain names, also when written with spaces around the dots. In domain
     * names a comma counts as a dot too, as in {@code play. example , com}; in IP addresses only a
     * dot does, so a list such as {@code 1, 2, 3, 4} is not an address. A domain is a word ending
     * in one of the listed top-level domains.
     *
     * @param topLevelDomains the endings that make a word a domain, such as {@code com}
     * @param whitelist       domains that may be posted, such as the server's own; their subdomains too
     * @param normalizer      maps the text before matching; it must keep digits, which IP addresses need
     * @param censor          repeated over each match, or {@code null} to block the message
     * @return the filter
     */
    public static @NotNull PatternFilter ads(@NotNull List<String> topLevelDomains, @NotNull List<String> whitelist,
                                             @NotNull Normalizer normalizer, @Nullable String censor) {
        final String dot = "\\s*[.,]\\s*";
        final String ipDot = "\\s*\\.\\s*";
        final String ip = "(?<!\\d)(?:\\d{1,3}" + ipDot + "){3}\\d{1,3}(?:\\s*:\\s*\\d{1,5})?(?!\\d)";
        final String tlds = String.join("|", topLevelDomains.stream()
                .map(tld -> Pattern.quote(normalizer.normalize(tld))).toList());
        final String domain = "(?<![\\p{L}\\p{N}])(?:[\\p{L}\\p{N}-]+" + dot + ")+(?:" + tlds + ")(?![\\p{L}\\p{N}])";
        final List<String> allowedDomains = whitelist.stream()
                .map(domainName -> canonical(normalizer.normalize(domainName))).toList();
        return new PatternFilter(
                Pattern.compile(ip + '|' + domain),
                normalizer,
                censor,
                match -> {
                    final String found = canonical(match);
                    return allowedDomains.stream().anyMatch(ok -> found.equals(ok) || found.endsWith('.' + ok));
                });
    }

    @Override
    public @NotNull Verdict check(@NotNull Player sender, @NotNull String text) {
        // The pattern reads the mapped text; positions are the original's.
        final Matcher matcher = this.pattern.matcher(this.normalizer.view(text));
        StringBuilder corrected = null;
        int copied = 0;
        while (matcher.find()) {
            if (this.allowed.test(matcher.group())) continue;
            if (this.censor == null) return new Verdict.Block();
            if (corrected == null) corrected = new StringBuilder(text.length());
            corrected.append(text, copied, matcher.start()).append(this.censor.repeat(matcher.end() - matcher.start()));
            copied = matcher.end();
        }
        if (corrected == null) return Verdict.PASS;
        return new Verdict.Correct(corrected.append(text, copied, text.length()).toString());
    }

    /** "play . example , com" becomes "play.example.com"; the input is already mapped to small letters. */
    private static String canonical(String domain) {
        return NOT_LETTER_OR_DIGIT.matcher(domain.trim()).replaceAll(".");
    }
}
