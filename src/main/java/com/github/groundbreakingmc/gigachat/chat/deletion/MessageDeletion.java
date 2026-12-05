package com.github.groundbreakingmc.gigachat.chat.deletion;

import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import com.github.groundbreakingmc.gigachat.chat.delivery.MessageDelivery;
import com.github.groundbreakingmc.gigachat.common.format.FormatBook;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Remembers what each player's chat shows and takes a message out of it.
 *
 * <p>The client cannot delete system messages, and offline servers have no signed ones. So a
 * deletion redraws the chat of every player who saw the message: blank lines push the old chat
 * away, then the remembered lines follow, all in one packet. Players simply no longer see the
 * message; moderators see it in one pale color with who deleted it.
 *
 * <p>Moderators get the delete button where a format writes {@code {del}}, in the look of its
 * {@code delete-button}.
 *
 * <p>Chat messages and broadcasts can be deleted alike; they share one numbering. Lives as long
 * as the plugin, so a reload keeps the histories. {@link DeletionModule} turns deletion on and off; while it is off,
 * nothing is remembered.
 */
public final class MessageDeletion {

    /** Shows the delete button. */
    public static final String DELETE_PERMISSION = "gigachat.delete";
    /** Keeps showing deleted messages, recolored. */
    public static final String SEE_DELETED_PERMISSION = "gigachat.delete.see";

    /** Joined to the lines by a newline, so one fewer here keeps the old chat fully out of view. */
    private static final Component CLEAR = Component.text("\n".repeat(ChatHistory.CAPACITY - 1));

    /** How many recent messages keep the link between their number here and their network id. */
    private static final int REMEMBERED_IDS = 1000;

    /**
     * Message numbers start at a random point of each server start, so a delete button left in a
     * client's chat from before a restart or from another server of the network finds no message
     * here. They stay positive: 0 marks lines GigaChat did not send, a negative number a deleted line.
     */
    private final AtomicInteger numbers = new AtomicInteger(ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE / 2));

    private final Map<UUID, ChatHistory> histories = new ConcurrentHashMap<>();
    /** Recent messages: number here to network id, oldest first. Guarded by itself. */
    private final Map<Integer, UUID> uuids = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, UUID> eldest) {
            if (this.size() <= REMEMBERED_IDS) return false;
            MessageDeletion.this.ids.remove(eldest.getValue());
            return true;
        }
    };
    /** Recent messages: network id to number here. Guarded by {@link #uuids}. */
    private final Map<UUID, Integer> ids = new HashMap<>();
    /** The settings and the delivery while deletion is on; {@code null} while it is off. */
    private volatile @Nullable Active active;

    /**
     * Turns deletion on, or applies new settings.
     *
     * @param settings how deletion looks
     * @param delivery sends deletable lines and redrawn chat
     */
    public void enable(@NotNull Settings settings, @NotNull MessageDelivery delivery) {
        this.active = new Active(settings, delivery);
    }

    /**
     * Tells whether deletion is on.
     *
     * @return {@code true} from {@link #enable} until {@link #disable}
     */
    public boolean isEnabled() {
        return this.active != null;
    }

    /**
     * Turns deletion off and forgets every player's chat.
     */
    public void disable() {
        this.active = null;
        this.histories.clear();
        synchronized (this.uuids) {
            this.uuids.clear();
            this.ids.clear();
        }
    }

    /**
     * Gives a new message its number here, whether deletion is on or not.
     *
     * @return a positive number no other message of this server start has
     */
    public int nextId() {
        return this.numbers.incrementAndGet();
    }

    /**
     * Tells whether a player gets the delete button.
     *
     * @param player the recipient
     * @return {@code true} while deletion is on, if the player may delete messages
     */
    public boolean showsButton(@NotNull Player player) {
        return this.active != null && player.hasPermission(DELETE_PERMISSION);
    }

    /**
     * Returns the delete button of a message, to show in place of {@code {del}}.
     *
     * @param format    the format the moderator sees the message in, from
     *                  {@link com.github.groundbreakingmc.gigachat.common.format.FormatChoice#of}
     * @param messageId the message
     * @return the format's button that deletes this message when clicked; empty while deletion is off
     */
    public @NotNull Component button(@Nullable String format, int messageId) {
        final Active active = this.active;
        // Deletion was turned off while the message was on its way.
        if (active == null) return Component.empty();
        return active.settings().button(format).clickEvent(
                ClickEvent.runCommand('/' + active.settings().command() + ' ' + messageId));
    }

    /**
     * Sends a line that is not a chat message, such as a broadcast, so that it can be deleted like
     * one, and remembers it for redraws. While deletion is off, the line is simply sent.
     *
     * @param player    the recipient
     * @param messageId the line's number, from {@link #nextId()}
     * @param shown     what the player sees, with the delete button if they get one
     * @param content   the line without the button
     */
    public void send(@NotNull Player player, int messageId, @NotNull Component shown, @NotNull Component content) {
        final Active active = this.active;
        if (active == null) {
            player.sendMessage(shown);
            return;
        }
        active.delivery().sendUnrecorded(player, shown);
        this.record(player, messageId, shown, content);
    }

    /**
     * Links a message's number here to its id across the network, while deletion is on.
     *
     * @param messageId the number here
     * @param uuid      the network id
     */
    public void remember(int messageId, @NotNull UUID uuid) {
        if (this.active == null) return;
        synchronized (this.uuids) {
            this.uuids.put(messageId, uuid);
            this.ids.put(uuid, messageId);
        }
    }

    /**
     * Returns the network id of a recent message.
     *
     * @param messageId the number here
     * @return the network id, or {@code null} if the message is too old or unknown
     */
    public @Nullable UUID uuidOf(int messageId) {
        synchronized (this.uuids) {
            return this.uuids.get(messageId);
        }
    }

    /**
     * Returns the number here of a recent message.
     *
     * @param uuid the network id
     * @return the number here, or {@link HistoryEntry#FOREIGN} if this server does not know the message
     */
    public int idOf(@NotNull UUID uuid) {
        synchronized (this.uuids) {
            return this.ids.getOrDefault(uuid, HistoryEntry.FOREIGN);
        }
    }

    /**
     * Remembers a GigaChat message a player was sent.
     *
     * @param player    the recipient
     * @param messageId the message
     * @param shown     what the player saw, with the delete button if they got one
     * @param content   the message without the button; the same as {@code shown} for players without it
     */
    public void record(@NotNull Player player, int messageId, @NotNull Component shown, @NotNull Component content) {
        // A player who left while the message was on its way keeps no history, nor does anyone
        // once deletion was turned off.
        if (!player.isOnline() || this.active == null) return;
        this.history(player.getUniqueId()).add(HistoryEntry.component(messageId, shown, content));
    }

    /**
     * Remembers a chat line another plugin or the server sent.
     *
     * @param playerId the recipient
     * @param content  the line as the player saw it
     */
    public void recordForeign(@NotNull UUID playerId, @NotNull Component content) {
        this.history(playerId).add(HistoryEntry.component(HistoryEntry.FOREIGN, content, content));
    }

    /**
     * Remembers a chat packet another plugin or the server sent, to send again as it is.
     *
     * @param playerId the recipient
     * @param packet   the packet, native id first
     */
    public void recordForeignPacket(@NotNull UUID playerId, byte @NotNull [] packet) {
        this.history(playerId).add(HistoryEntry.packet(packet));
    }

    /**
     * Deletes a message from the chat of everyone who saw it.
     *
     * @param messageId the message
     * @param deletedBy the name of who deleted it, shown to moderators
     * @return how many players' chat was redrawn; {@code 0} if nobody online saw the message or deletion is off
     */
    public int delete(int messageId, @NotNull String deletedBy) {
        final Active active = this.active;
        if (messageId == HistoryEntry.FOREIGN || active == null) return 0;
        final Settings settings = active.settings();
        final Component hover = settings.deletedHover().render(deletedBy);
        int redrawn = 0;
        for (final Player player : Bukkit.getOnlinePlayers()) {
            final ChatHistory history = this.histories.get(player.getUniqueId());
            if (history == null) continue;

            final boolean seesDeleted = player.hasPermission(SEE_DELETED_PERMISSION);
            // A kept line gets a negative id, so deleting the same message again finds nothing.
            final List<HistoryEntry> lines = history.delete(messageId, entry -> seesDeleted
                    ? deleted(entry, settings.deletedColor(), hover)
                    : null);
            if (lines == null) continue;

            this.redraw(player, lines, active.delivery());
            redrawn++;
        }
        return redrawn;
    }

    /** A deleted line as moderators keep seeing it: without the button, recolored, with who deleted it. */
    private static HistoryEntry deleted(HistoryEntry entry, TextColor color, Component hover) {
        final Component recolored = Recolor.deep(entry.content(), color).hoverEvent(HoverEvent.showText(hover));
        return HistoryEntry.component(-entry.messageId(), recolored, recolored);
    }

    /**
     * Forgets the chat of a player who left.
     *
     * @param playerId the player
     */
    public void forget(@NotNull UUID playerId) {
        this.histories.remove(playerId);
    }

    private ChatHistory history(UUID playerId) {
        return this.histories.computeIfAbsent(playerId, id -> new ChatHistory());
    }

    /**
     * Sends the blank lines and the remembered lines. Components in a row go as one message of many
     * lines: the client shows each line on its own, with its own hovers and clicks, so the usual
     * redraw is one packet instead of a hundred. A packet of another plugin goes again as it is.
     */
    private void redraw(Player player, List<HistoryEntry> lines, MessageDelivery delivery) {
        List<Component> run = new ArrayList<>(lines.size() + 1);
        run.add(CLEAR);
        for (final HistoryEntry line : lines) {
            if (line.packet() != null) {
                this.flush(player, run, delivery);
                run = new ArrayList<>();
                delivery.sendPacket(player, line.packet());
                continue;
            }
            run.add(line.shown());
        }
        this.flush(player, run, delivery);
    }

    private void flush(Player player, List<Component> run, MessageDelivery delivery) {
        if (run.isEmpty()) return;
        delivery.sendUnrecorded(player, Component.join(JoinConfiguration.newlines(), run));
    }

    /**
     * What deletion looks like.
     *
     * @param buttons      the look of the delete button in each format, by format name, without its click
     * @param command      the delete command's name, which the button runs with the message's number
     * @param deletedColor the color of a deleted message for moderators
     * @param deletedHover the hover of a deleted message for moderators; its context is who deleted it
     */
    public record Settings(@NotNull Map<String, Component> buttons, @NotNull String command,
                           @NotNull TextColor deletedColor, @NotNull Text<String> deletedHover) {

        /** The button of a format; a format that is gone, or none, has the default format's. */
        Component button(@Nullable String format) {
            final Component button = format == null ? null : this.buttons.get(format);
            return button != null ? button : this.buttons.get(FormatBook.DEFAULT);
        }
    }

    /** What deletion uses while it is on. */
    private record Active(Settings settings, MessageDelivery delivery) {
    }
}
