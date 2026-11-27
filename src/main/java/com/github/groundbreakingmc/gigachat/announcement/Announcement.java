package com.github.groundbreakingmc.gigachat.announcement;

import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * One announcement.
 *
 * @param text       the text; its placeholders refer to the player who receives it
 * @param shared     the text rendered once, when it has no placeholders; otherwise {@code null}
 * @param sound      played to each recipient, or {@code null}
 * @param permission only players with it receive the announcement, or {@code null} for everyone
 */
record Announcement(Text<Player> text, @Nullable Component shared, @Nullable Sound sound, @Nullable String permission) {

    Component renderFor(Player player) {
        return this.shared != null ? this.shared : this.text.render(player);
    }
}
