package com.github.groundbreakingmc.gigachat.common.filter.impl;

import com.github.groundbreakingmc.gigachat.common.filter.Verdict;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class PatternFilterTest {

    private static final Map<Character, Character> STAND_INS = Map.of('0', 'o', '@', 'a', '$', 's', '3', 'з');
    private final PatternFilter words = PatternFilter.words(List.of("дурак", "scam"), true, true,
            new Normalizer(true, STAND_INS), "*");

    private static String corrected(Verdict verdict) {
        return assertInstanceOf(Verdict.Correct.class, verdict).text();
    }

    @Test
    void censorsAWordInPlace() {
        assertEquals("ты *****", corrected(this.words.check(null, "ты дурак")));
    }

    @Test
    void seesThroughCaseStretchingAndSeparators() {
        assertEquals("ты ********!", corrected(this.words.check(null, "ты ДУРААААК!")));
        assertEquals("ты *********", corrected(this.words.check(null, "ты д.у.р.а.к")));
        assertEquals("ты *********", corrected(this.words.check(null, "ты д у р а к")));
        assertEquals("*******", corrected(this.words.check(null, "s c a m")));
    }

    @Test
    void seesThroughLookAlikesAndStandIns() {
        assertEquals("ты *****", corrected(this.words.check(null, "ты дypaк")));
        assertEquals("ты *****", corrected(this.words.check(null, "ты дур@к")));
        assertEquals("it is a ****", corrected(this.words.check(null, "it is a $c@m")));
    }

    @Test
    void leavesLongerWordsAlone() {
        assertEquals(Verdict.PASS, this.words.check(null, "дураки"));
        assertEquals(Verdict.PASS, this.words.check(null, "scammer"));
        assertEquals(Verdict.PASS, this.words.check(null, "привет мир"));
    }

    @Test
    void anEmptyListMatchesNothing() {
        final PatternFilter none = PatternFilter.words(List.of(), true, true, new Normalizer(true, Map.of()), "*");
        assertEquals(Verdict.PASS, none.check(null, "anything at all"));
    }

    @Test
    void findsAdvertisingButNotWhitelistOrVersions() {
        final PatternFilter ads = PatternFilter.ads(List.of("com", "ru", "рф"), List.of("myserver.ru"),
                new Normalizer(true, Map.of('@', 'a')), null);
        assertInstanceOf(Verdict.Block.class, ads.check(null, "join play.example.com now"));
        assertInstanceOf(Verdict.Block.class, ads.check(null, "join play . example , com"));
        assertInstanceOf(Verdict.Block.class, ads.check(null, "join plаy.ехаmple.соm"));
        assertInstanceOf(Verdict.Block.class, ads.check(null, "ip 123.45.67.89:25565"));
        assertInstanceOf(Verdict.Block.class, ads.check(null, "сайт.рф"));
        assertEquals(Verdict.PASS, ads.check(null, "visit myserver.ru or shop.myserver.ru"));
        assertEquals(Verdict.PASS, ads.check(null, "version 1.21 is out"));
    }

    @Test
    void findsAddressesWrittenWithSpacesAndCommas() {
        final PatternFilter ads = PatternFilter.ads(List.of("com", "ru"), List.of(),
                new Normalizer(true, Map.of('@', 'a')), null);
        assertInstanceOf(Verdict.Block.class, ads.check(null, "play. example. com"));
        assertInstanceOf(Verdict.Block.class, ads.check(null, "play . example , com"));
        assertInstanceOf(Verdict.Block.class, ads.check(null, "play ,example ,ru"));
        assertInstanceOf(Verdict.Block.class, ads.check(null, "123.45.67.89"));
        assertInstanceOf(Verdict.Block.class, ads.check(null, "123 . 45 . 67 . 89"));
        assertEquals(Verdict.PASS, ads.check(null, "1, 2, 3, 4"));
        assertEquals(Verdict.PASS, ads.check(null, "изи, gg"));
    }

    @Test
    void normalizerFollowsChainsOnce() {
        final Normalizer normalizer = new Normalizer(true, Map.of('0', 'O'));
        assertEquals('y', normalizer.map('У'));
        assertEquals('o', normalizer.map('0'));
        assertEquals("дypak", normalizer.normalize("ДУРАК"));
        assertEquals(5, normalizer.view("abcde").length());
    }
}
