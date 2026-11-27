package com.github.groundbreakingmc.gigachat.chat.mention;

import com.github.groundbreakingmc.gigachat.chat.ChatLine;
import com.github.groundbreakingmc.gigachat.chat.after.AfterSendAction;
import com.github.groundbreakingmc.gigachat.common.player.NotificationSounds;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Plays a sound and shows an action bar to mentioned players who received the message, unless
 * they turned mention notices off.
 */
public final class MentionNotice implements AfterSendAction {

    private final @Nullable Sound sound;
    private final @Nullable Text<String> actionBar;
    private final NotificationSounds sounds;
    private final PlayerDataStore players;

    /**
     * Creates the notice.
     *
     * @param sound     the server's sound for a mention, or {@code null}; each player may choose their own
     * @param actionBar shown to each mentioned player; its context is the sender's name; or {@code null}
     * @param sounds    plays the sound each player chose
     * @param players   who turned mention notices off
     */
    public MentionNotice(@Nullable Sound sound, @Nullable Text<String> actionBar, @NotNull NotificationSounds sounds,
                         @NotNull PlayerDataStore players) {
        this.sound = sound;
        this.actionBar = actionBar;
        this.sounds = sounds;
        this.players = players;
    }

    @Override
    public void afterSend(@NotNull ChatLine line, @NotNull List<Player> recipients) {
        for (final Player mentioned : line.mentioned()) {
            // A player who ignores the sender or is out of range did not get the message.
            if (!recipients.contains(mentioned) || this.players.get(mentioned).has(PlayerFlag.HIDE_MENTIONS)) continue;
            this.sounds.play(mentioned, PlayerSetting.MENTION_SOUND, this.sound);
            if (this.actionBar != null) mentioned.sendActionBar(this.actionBar.render(line.sender().name()));
        }
    }
}
