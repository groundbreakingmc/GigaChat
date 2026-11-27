package com.github.groundbreakingmc.gigachat.chatgame;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnswerTest {

    @Test
    void ignoresCaseSpacesAndYo() {
        assertEquals("эндер дракон", ChatGameModule.normalize("  Эндер   ДРАКОН "));
        assertEquals("ежик", ChatGameModule.normalize("Ёжик"));
        assertEquals("64", ChatGameModule.normalize("64"));
    }
}
