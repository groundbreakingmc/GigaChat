package com.github.groundbreakingmc.gigachat.common.filter.impl;

import com.github.groundbreakingmc.gigachat.Stubs;
import com.github.groundbreakingmc.gigachat.common.check.CheckMemory;
import com.github.groundbreakingmc.gigachat.common.filter.Verdict;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class SimpleFiltersTest {

    @Test
    void capsLowersLongShoutingAndLeavesShortOnes() {
        final CapsFilter caps = new CapsFilter(70, 6, true);
        assertEquals("hello everyone", assertInstanceOf(Verdict.Correct.class, caps.check(null, "HELLO EVERYONE")).text());
        assertEquals(Verdict.PASS, caps.check(null, "OK GG"));
        assertEquals(Verdict.PASS, caps.check(null, "Hello Everyone"));
        assertInstanceOf(Verdict.Block.class, new CapsFilter(70, 6, false).check(null, "HELLO EVERYONE"));
    }

    @Test
    void charsReplacesOrBlocksOthers() {
        assertEquals("ab*c", assertInstanceOf(Verdict.Correct.class, new CharsFilter("abc", "*").check(null, "ab☃c")).text());
        assertEquals(Verdict.PASS, new CharsFilter("abc", "*").check(null, "a b c"));
        assertInstanceOf(Verdict.Block.class, new CharsFilter("abc", null).check(null, "abd"));
    }

    @Test
    void spamBlocksAfterTooManySimilarMessages() {
        final SpamFilter spam = new SpamFilter(5, 85, 2, 60_000);
        final Player player = Stubs.player("Steve");
        assertEquals(Verdict.PASS, spam.check(player, "buy my stuff"));
        assertEquals(Verdict.PASS, spam.check(player, "BUY my stuff!"));
        assertInstanceOf(Verdict.Block.class, spam.check(player, "buy  my stuff"));
        assertEquals(Verdict.PASS, spam.check(player, "something else entirely"));
    }

    @Test
    void spamRemembersAPlayerWhoRejoinsButForgetsOldMessages() {
        final long[] now = {0};
        final SpamFilter spam = new SpamFilter(5, 85, 1, 60_000, new CheckMemory(), () -> now[0]);
        final Player player = Stubs.player("Alex");
        assertEquals(Verdict.PASS, spam.check(player, "hello"));
        spam.forget(player.getUniqueId());
        assertInstanceOf(Verdict.Block.class, spam.check(player, "hello"));
        now[0] = 60_000;
        assertEquals(Verdict.PASS, spam.check(player, "hello"));
    }
}
