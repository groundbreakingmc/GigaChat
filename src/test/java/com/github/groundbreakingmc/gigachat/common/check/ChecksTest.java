package com.github.groundbreakingmc.gigachat.common.check;

import com.github.groundbreakingmc.gigachat.Stubs;
import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ChecksTest {

    private static final Text<Long> WAIT = Text.of("wait", key -> null);

    @Test
    void cooldownStopsAQuickSecondMessage() {
        final CooldownCheck cooldown = new CooldownCheck(60_000, "bypass", WAIT);
        final Player player = Stubs.player("Steve");
        assertSame(CheckResult.PASS, cooldown.check(player, "one"));
        assertInstanceOf(CheckResult.Deny.class, cooldown.check(player, "two"));
    }

    @Test
    void cooldownOutlivesARejoinAndAReload() {
        final CheckMemory memory = new CheckMemory();
        final Player player = Stubs.player("Steve");
        assertSame(CheckResult.PASS, new CooldownCheck(60_000, "bypass", WAIT, memory).check(player, "one"));
        final CooldownCheck reloaded = new CooldownCheck(60_000, "bypass", WAIT, memory);
        reloaded.forget(player.getUniqueId());
        assertInstanceOf(CheckResult.Deny.class, reloaded.check(player, "two"));
        assertSame(CheckResult.PASS, new CooldownCheck(60_000, "other", WAIT, memory).check(player, "three"));
    }

    @Test
    void cooldownLetsBypassersThrough() {
        final CooldownCheck cooldown = new CooldownCheck(60_000, "bypass", WAIT);
        final Player player = Stubs.player("Admin", "bypass");
        assertSame(CheckResult.PASS, cooldown.check(player, "one"));
        assertSame(CheckResult.PASS, cooldown.check(player, "two"));
    }

    @Test
    void aChainPassesRewritesAlongAndStopsAtADenial() {
        final MessageCheck upper = (sender, text) -> new CheckResult.Rewrite(text.toUpperCase(), null);
        final MessageCheck exclaim = (sender, text) -> new CheckResult.Rewrite(text + "!", null);
        final MessageCheck deny = (sender, text) -> new CheckResult.Deny(Component.text("no"));
        final Player player = Stubs.player("Steve");
        assertEquals("HI!", new CheckChain(List.of(upper, exclaim)).run(player, "hi"));
        assertNull(new CheckChain(List.of(upper, deny, exclaim)).run(player, "hi"));
        assertEquals("hi", CheckChain.EMPTY.run(player, "hi"));
    }
}
