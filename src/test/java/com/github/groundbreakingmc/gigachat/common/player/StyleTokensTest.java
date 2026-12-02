package com.github.groundbreakingmc.gigachat.common.player;

import com.github.groundbreakingmc.gigachat.Stubs;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StyleTokensTest {

    private static StyleTokens.Reading.Valid valid(StylePart only, String... typed) {
        return assertInstanceOf(StyleTokens.Reading.Valid.class, StyleTokens.read(List.of(typed), only));
    }

    private static Look look(String... typed) {
        return valid(null, typed).look();
    }

    private static StyleTokens.Problem problem(StylePart only, String... typed) {
        return assertInstanceOf(StyleTokens.Reading.Invalid.class, StyleTokens.read(List.of(typed), only)).problem();
    }

    @Test
    void addingKeepsWhatIsNotTyped() {
        final Look look = look("gold").plus(look("bold")).plus(look("italic"));
        assertEquals(new Look("gold", "bold italic", null), look);
        assertEquals(new Look("red", "bold italic", "$#000000"), look.plus(look("red", "$#000000")));
        assertEquals(new Look("gold", "italic", null), look.minusDecorations("bold"));
        assertEquals(new Look("gold", null, null), look.minusDecorations("bold italic"));
    }

    @Test
    void writesLooksAsLegacyCodesAndMiniMessage() {
        assertEquals("&6&l&o", StyleTokens.legacy(look("gold", "bold", "italic")));
        assertEquals("&#ff5555&n", StyleTokens.legacy(look("#ff5555-#5555ff", "underlined", "$#000000")));
        assertEquals("<gold><bold>", StyleTokens.miniMessage(look("gold", "bold")));
        assertEquals("<gradient:#ff5555:#5555ff><shadow:#000000:0.50>",
                StyleTokens.miniMessage(look("#ff5555-#5555ff", "$#000000:80")));
        assertEquals("", StyleTokens.legacy(Look.NONE));
    }

    @Test
    void readsColorsAsNamesAndHex() {
        assertEquals(new Look("gold", null, null), look("GOLD"));
        assertEquals(new Look("gold", null, null), look("&6"));
        assertEquals(new Look("#ff8800", null, null), look("#FF8800"));
        assertEquals(new Look("#ff8800", null, null), look("&#ff8800"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "#ff880"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "#ff88001"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "rainbow"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "#\uFF11\uFF12\uFF13\uFF14\uFF15\uFF16"));
    }

    @Test
    void readsGradientsWithHexStops() {
        assertEquals(new Look("#ff5555-#5555ff", null, null), look("#FF5555-#5555ff"));
        assertEquals(new Look("#ff5555-#ffaa00-#0000aa", null, null), look("red-&#ffaa00-&1"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "#ff5555-"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "red--blue"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "red-bold"));
    }

    @Test
    void readsDecorationsAsWordsInOrder() {
        assertEquals(new Look(null, "bold italic", null), look("italic", "&l"));
        assertEquals(new Look(null, "underlined strikethrough obfuscated", null), look("&k&m", "underline"));
        assertEquals(new Look(null, "bold", null), look("bold", "&l"));
    }

    @Test
    void splitsCodesWrittenTogether() {
        assertEquals(new Look("gold", "bold", null), look("&6&l"));
        assertEquals(new Look("#ff8800", "italic", null), look("&#ff8800&o"));
    }

    @Test
    void readsShadowsAndShadowGradients() {
        assertEquals(new Look(null, null, "$#000000"), look("$#000000"));
        assertEquals(new Look(null, null, "$#112233:80"), look("$112233:80"));
        assertEquals(new Look(null, null, "$#000000-#333333:80"), look("$#000000-#333333:80"));
        assertEquals(new Look(null, null, "$#000000:40-#333333"), look("$000000:40-$333333"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "$#00000"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "$#000000:8"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "$#000000-"));
        assertEquals(StyleTokens.Problem.UNKNOWN, problem(null, "$"));
    }

    @Test
    void readsAWholeLook() {
        assertEquals(new Look("#ff5555-#5555ff", "bold", "$#000000"), look("#ff5555-#5555ff", "bold", "$#000000"));
        assertEquals("gold bold $#000000:80", look("$#000000:80", "bold", "gold").style());
        assertEquals("", Look.NONE.style());
    }

    @Test
    void refusesRepeatedAndMisplacedParts() {
        assertEquals(StyleTokens.Problem.REPEATED, problem(null, "gold", "red"));
        assertEquals(StyleTokens.Problem.REPEATED, problem(null, "&6&c"));
        assertEquals(StyleTokens.Problem.REPEATED, problem(null, "$#000000", "$#111111"));
        assertEquals(StyleTokens.Problem.WRONG_PART, problem(StylePart.COLOR, "bold"));
        assertEquals(StyleTokens.Problem.WRONG_PART, problem(StylePart.DECORATIONS, "&6&l"));
        assertEquals(StyleTokens.Problem.WRONG_PART, problem(StylePart.SHADOW, "#000000"));
        assertEquals(new Look(null, "bold italic", null), valid(StylePart.DECORATIONS, "bold", "italic").look());
    }

    @Test
    void refusesPartsLongerThanAColumn() {
        final String stops = String.join("-", java.util.Collections.nCopies(17, "#000000"));
        final var invalid = assertInstanceOf(StyleTokens.Reading.Invalid.class, StyleTokens.read(List.of(stops), null));
        assertEquals(StyleTokens.Problem.TOO_LONG, invalid.problem());
        assertInstanceOf(StyleTokens.Reading.Valid.class,
                StyleTokens.read(List.of(String.join("-", java.util.Collections.nCopies(16, "#000000"))), null));
    }

    @Test
    void tellsTokensFromOtherWords() {
        assertTrue(StyleTokens.isToken("Bold"));
        assertTrue(StyleTokens.isToken("$#000000-#111111"));
        assertFalse(StyleTokens.isToken("Notch"));
        assertFalse(StyleTokens.isToken(""));
        assertEquals(List.of("gold", "bold"), StyleTokens.split("  gold   bold "));
        assertEquals(List.of(), StyleTokens.split("  "));
    }

    @Test
    void listsThePermissionsOfEachValue() {
        assertEquals(List.of("gigachat.chatcolor.color.gold"), valid(null, "&6").permissions());
        assertEquals(List.of("gigachat.chatcolor.gradient"), valid(null, "red-#5555ff-&c").permissions());
        assertEquals(List.of("gigachat.chatcolor.style.bold", "gigachat.chatcolor.style.italic"),
                valid(null, "&l&o").permissions());
        assertEquals(List.of("gigachat.chatcolor.shadow-gradient"), valid(null, "$#000000-#111111").permissions());
    }

    @Test
    void namesTheValuesAPlayerMayNotUse() {
        final var reading = valid(null, "red-#5555ff", "bold", "$#000000");
        final var player = Stubs.player("Alex", "gigachat.chatcolor.gradient", "gigachat.chatcolor.style.bold");
        assertEquals(List.of("shadow"), reading.denied(player));
        assertEquals(List.of("color.red"), valid(null, "red", "bold").denied(player));
    }

    @Test
    void parsesTheTokensOfAConfigLook() {
        assertEquals("yellow", MessageStyles.parse("yellow"));
        assertEquals("gold bold $#000000:80", MessageStyles.parse(" &6  bold $#000000:80 "));
        assertNull(MessageStyles.parse("gold,bold"));
        assertNull(MessageStyles.parse(""));
    }
}
