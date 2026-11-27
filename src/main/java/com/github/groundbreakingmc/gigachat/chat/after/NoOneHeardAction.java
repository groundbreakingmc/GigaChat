package com.github.groundbreakingmc.gigachat.chat.after;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import com.github.groundbreakingmc.mylib.vanish.VisibleChecker;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Tells the sender that nobody heard the message when no other player the sender can see
 * received it.
 */
public final class NoOneHeardAction implements AfterSendAction {

    private final Component message;
    private final boolean ignoreHidden;
    private final boolean ignoreSpectators;
    private final @Nullable VisibleChecker vanish;

    /**
     * Creates the action.
     *
     * @param message          the text shown to the sender
     * @param ignoreHidden     do not count players hidden from the sender with {@link Player#hidePlayer}
     * @param ignoreSpectators do not count players in spectator mode
     * @param vanish           the vanish plugin check; {@code null} counts vanished players as well
     */
    public NoOneHeardAction(@NotNull Component message, boolean ignoreHidden, boolean ignoreSpectators,
                            @Nullable VisibleChecker vanish) {
        this.message = message;
        this.ignoreHidden = ignoreHidden;
        this.ignoreSpectators = ignoreSpectators;
        this.vanish = vanish;
    }

    @Override
    public void afterSend(@NotNull ChatLine line, @NotNull List<Player> recipients) {
        final Player sender = line.sender().player();
        // Only this server's players are known here: for a network channel others may well have
        // heard it, and asking every server back is not worth it.
        if (sender == null || line.channel().network()) return;
        for (final Player recipient : recipients) {
            if (recipient != sender && this.counts(sender, recipient)) return;
        }
        sender.sendMessage(this.message);
    }

    private boolean counts(Player sender, Player recipient) {
        if (this.ignoreHidden && !sender.canSee(recipient)) return false;
        if (this.ignoreSpectators && recipient.getGameMode() == GameMode.SPECTATOR) return false;
        return this.vanish == null || this.vanish.canSee(sender, recipient);
    }
}
