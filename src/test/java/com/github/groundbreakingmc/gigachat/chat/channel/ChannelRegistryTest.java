package com.github.groundbreakingmc.gigachat.chat.channel;

import com.github.groundbreakingmc.gigachat.common.check.CheckChain;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChannelRegistryTest {

    /** Routing reads only the id and the symbol. */
    private static Channel channel(String id, char symbol) {
        return new Channel(id, Component.text(id), Component.text(id), symbol, null, null, null, false, null, null, false,
                CheckChain.EMPTY, List.of(), null);
    }

    private final Channel local = channel("local", Channel.NO_SYMBOL);
    private final Channel global = channel("global", '!');
    private final Channel staff = channel("staff", '#');
    private final ChannelRegistry registry = new ChannelRegistry(List.of(this.local, this.global, this.staff));

    @Test
    void routesBySymbolAndStripsIt() {
        final ChannelRegistry.Routed routed = this.registry.route("! hello", null);
        assertSame(this.global, routed.channel());
        assertEquals("hello", routed.text());
    }

    @Test
    void aLoneSymbolIsAMessageOfItsOwn() {
        final ChannelRegistry.Routed routed = this.registry.route("!", null);
        assertSame(this.local, routed.channel());
        assertEquals("!", routed.text());
    }

    @Test
    void aChosenChannelTakesMessagesWithoutSymbol() {
        assertSame(this.staff, this.registry.route("hello", this.staff).channel());
        assertSame(this.global, this.registry.route("!hello", this.staff).channel());
        assertSame(this.local, this.registry.route("hello", null).channel());
    }

    @Test
    void findsChannelsInAnyCase() {
        assertSame(this.staff, this.registry.byId("STAFF"));
        assertNull(this.registry.byId("nope"));
    }

    @Test
    void refusesClashingSymbolsAndIds() {
        assertThrows(IllegalArgumentException.class,
                () -> new ChannelRegistry(List.of(channel("a", '!'), channel("b", '!'))));
        assertThrows(IllegalArgumentException.class,
                () -> new ChannelRegistry(List.of(channel("a", Channel.NO_SYMBOL), channel("b", Channel.NO_SYMBOL))));
        assertThrows(IllegalArgumentException.class,
                () -> new ChannelRegistry(List.of(channel("a", '!'), channel("a", '#'))));
    }

    @Test
    void withoutDefaultUnmarkedMessagesGoNowhere() {
        assertNull(new ChannelRegistry(List.of(this.global)).route("hello", null));
    }
}
