package com.github.groundbreakingmc.gigachat.chat.mention;

import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import com.github.groundbreakingmc.gigachat.common.text.MessageBody;
import com.github.groundbreakingmc.gikymessage.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds mentions of online players in a message and the highlights to show in their place: each
 * {@code @name}, or, if so configured, also each word that is a player's name.
 *
 * <p>Only players the sender can see are mentioned, so a mention never reveals a vanished player.
 */
public final class Mentions {

    private static final Pattern WITH_AT = Pattern.compile("@([A-Za-z0-9_]{3,16})");
    /** A whole word that may be a name, with or without {@code @} in front. */
    private static final Pattern NAME_WORD = Pattern.compile("(?<![A-Za-z0-9_@])@?([A-Za-z0-9_]{3,16})(?![A-Za-z0-9_])");

    private final Text<String> highlight;
    private final Visibility visibility;
    private final boolean requireAt;

    /**
     * Creates the mention finder.
     *
     * @param highlight  how a mention looks; its context is the mention as shown: the player's
     *                   name, after {@code @} if it was written with one
     * @param visibility which players the sender can see
     * @param requireAt  {@code true} to find only {@code @name}; {@code false} to find a name alone too
     */
    public Mentions(@NotNull Text<String> highlight, @NotNull Visibility visibility, boolean requireAt) {
        this.highlight = highlight;
        this.visibility = visibility;
        this.requireAt = requireAt;
    }

    /**
     * Finds the mentions in a message.
     *
     * @param sender the player who wrote it, or {@code null} for a player on another server
     * @param text   the message after the checks
     * @return the highlighted mentions and the mentioned players, or {@link Found#NONE} if nobody is mentioned
     */
    public @NotNull Found find(@Nullable Player sender, @NotNull String text) {
        if (this.requireAt && text.indexOf('@') < 0) return Found.NONE;

        final Matcher matcher = (this.requireAt ? WITH_AT : NAME_WORD).matcher(text);
        final List<MessageBody.Span> spans = new ArrayList<>(1);
        final List<Player> mentioned = new ArrayList<>(1);
        while (matcher.find()) {
            final Player target = this.resolve(sender, matcher.group(1));
            if (target == null || target == sender) continue;

            final String shown = text.charAt(matcher.start()) == '@' ? "@" + target.getName() : target.getName();
            spans.add(new MessageBody.Span(matcher.start(), matcher.end(), this.highlight.render(shown)));
            if (!mentioned.contains(target)) mentioned.add(target);
        }
        if (mentioned.isEmpty()) return Found.NONE;
        return new Found(List.copyOf(spans), List.copyOf(mentioned));
    }

    /** Finds the player a mention means, by exact name, among those the sender can see. */
    private @Nullable Player resolve(@Nullable Player sender, String written) {
        final Player target = Bukkit.getPlayerExact(written);
        return target != null && this.visible(sender, target) ? target : null;
    }

    /** Who another server's player may see is unknown here, so vanished players are never mentioned from there. */
    private boolean visible(@Nullable Player sender, Player target) {
        return sender != null ? this.visibility.canSee(sender, target) : !this.visibility.isVanished(target);
    }

    /**
     * The mentions of one message.
     *
     * @param spans     the highlights, to put in place of each {@code @name}
     * @param mentioned the mentioned players
     */
    public record Found(@NotNull List<MessageBody.Span> spans, @NotNull List<Player> mentioned) {

        /** No mentions. */
        public static final Found NONE = new Found(List.of(), List.of());
    }
}
