package com.github.groundbreakingmc.gigachat.announcement;

import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Picks the next announcement and sends it. Called from one timer thread at a time.
 */
final class Announcer {

    private final AnnouncementSettings settings;
    private final PlayerDataStore players;
    private final List<Announcement> order;
    private int next;

    Announcer(AnnouncementSettings settings, PlayerDataStore players) {
        this.settings = settings;
        this.players = players;
        this.order = new ArrayList<>(settings.announcements());
        this.next = this.order.size();
    }

    /**
     * Sends the next announcement to everyone who receives it.
     *
     * @return {@code false} if there are no announcements to send
     */
    boolean announceNext() {
        if (this.order.isEmpty()) return false;
        if (this.next >= this.order.size()) this.startRound();
        final Announcement announcement = this.order.get(this.next++);

        for (final Player player : Bukkit.getOnlinePlayers()) {
            if (this.players.get(player).has(PlayerFlag.HIDE_ANNOUNCEMENTS)) continue;
            if (announcement.permission() != null && !player.hasPermission(announcement.permission())) continue;
            player.sendMessage(announcement.renderFor(player));
            if (announcement.sound() != null) player.playSound(announcement.sound());
        }
        return true;
    }

    /** Starts the list again; a random order never repeats the last announcement right away. */
    private void startRound() {
        if (this.settings.random() && this.order.size() > 1) {
            final Announcement last = this.next > 0 ? this.order.get(this.order.size() - 1) : null;
            Collections.shuffle(this.order);
            if (this.order.get(0) == last) Collections.swap(this.order, 0, this.order.size() - 1);
        }
        this.next = 0;
    }
}
