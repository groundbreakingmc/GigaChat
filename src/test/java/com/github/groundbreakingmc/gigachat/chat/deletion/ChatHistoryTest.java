package com.github.groundbreakingmc.gigachat.chat.deletion;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ChatHistoryTest {

    private static HistoryEntry line(int id) {
        final Component line = Component.text("line " + id);
        return HistoryEntry.component(id, line, line);
    }

    @Test
    void keepsAtMostTheClientsHundredLines() {
        final ChatHistory history = new ChatHistory();
        for (int id = 1; id <= ChatHistory.CAPACITY + 5; id++) history.add(line(id));
        final List<HistoryEntry> lines = history.delete(50, entry -> null);
        assertEquals(ChatHistory.CAPACITY - 1, lines.size());
        assertEquals(6, lines.get(0).messageId());
    }

    @Test
    void dropsOrReplacesTheDeletedMessage() {
        final ChatHistory history = new ChatHistory();
        history.add(line(1));
        history.add(line(2));
        history.add(line(1));
        final List<HistoryEntry> kept = history.delete(1, entry -> null);
        assertEquals(List.of(2), kept.stream().map(HistoryEntry::messageId).toList());

        final ChatHistory moderator = new ChatHistory();
        moderator.add(line(7));
        final List<HistoryEntry> replaced = moderator.delete(7, entry -> HistoryEntry.component(-7, entry.content(), entry.content()));
        assertEquals(-7, replaced.get(0).messageId());
    }

    @Test
    void foreignPacketsStayAroundADeletion() {
        final ChatHistory history = new ChatHistory();
        final byte[] packet = {0x6c, 1, 2, 0};
        history.add(HistoryEntry.packet(packet));
        history.add(line(3));
        final List<HistoryEntry> kept = history.delete(3, entry -> null);
        assertEquals(1, kept.size());
        assertEquals(packet, kept.get(0).packet());
        assertNull(kept.get(0).content());
    }

    @Test
    void returnsNothingForAMessageNeverSeen() {
        final ChatHistory history = new ChatHistory();
        history.add(line(1));
        assertNull(history.delete(2, entry -> null));
    }

    @Test
    void recolorPaintsChildrenAndArguments() {
        final TextColor faded = TextColor.color(0xa87b7b);
        final Component colorful = Component.text("a", NamedTextColor.RED)
                .append(Component.text("b", NamedTextColor.BLUE))
                .append(Component.translatable("chat.type.text", Component.text("x", NamedTextColor.GREEN)));
        final Component painted = Recolor.deep(colorful, faded);
        assertEquals(faded, painted.color());
        assertEquals(faded, painted.children().get(0).color());
        final TranslatableComponent translatable = (TranslatableComponent) painted.children().get(1);
        assertEquals(faded, translatable.arguments().get(0).asComponent().color());
    }
}
