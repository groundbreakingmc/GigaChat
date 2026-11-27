package com.github.groundbreakingmc.gigachat.common.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LegacyCodesTest {

    @Test
    void writesAmpersandCodesWithSection() {
        assertEquals("§r§4Admin §r", Placeholders.sectionCodes("&r§4Admin &r"));
        assertEquals("§x§f§f§0§0§0§0A§R", Placeholders.sectionCodes("&x&f&f&0&0&0&0A&R"));
        assertEquals("§#ff0000A", Placeholders.sectionCodes("&#ff0000A"));
    }

    @Test
    void keepsOtherAmpersands() {
        assertEquals("Tom & Jerry", Placeholders.sectionCodes("Tom & Jerry"));
        assertEquals("A&", Placeholders.sectionCodes("A&"));
        assertEquals("§cA", Placeholders.sectionCodes("§cA"));
    }
}
