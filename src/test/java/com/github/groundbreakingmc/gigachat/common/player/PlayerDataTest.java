package com.github.groundbreakingmc.gigachat.common.player;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerDataTest {

    @Test
    void savedDataLoadedLateKeepsWhatThePlayerChangedMeanwhile() {
        final UUID ignoredThenForgiven = UUID.randomUUID();
        final UUID stillIgnored = UUID.randomUUID();
        final PlayerData data = new PlayerData(UUID.randomUUID(), PlayerChanges.NONE);
        data.set(PlayerSetting.MESSAGE_COLOR, null);
        data.set(PlayerFlag.HIDE_CHAT, false);
        data.spy("local", false);
        data.chatIgnores().remove(ignoredThenForgiven);

        data.merge(new StoredPlayer(Set.of(ignoredThenForgiven, stillIgnored), Set.of(), Set.of(PlayerFlag.HIDE_CHAT),
                Map.of(PlayerSetting.MESSAGE_COLOR, "gold", PlayerSetting.CHANNEL, "global"), Set.of("local")));

        assertNull(data.get(PlayerSetting.MESSAGE_COLOR));
        assertEquals("global", data.get(PlayerSetting.CHANNEL));
        assertFalse(data.has(PlayerFlag.HIDE_CHAT));
        assertFalse(data.spies("local"));
        assertFalse(data.chatIgnores().contains(ignoredThenForgiven));
        assertTrue(data.chatIgnores().contains(stillIgnored));
    }
}
