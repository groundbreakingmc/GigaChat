package com.github.groundbreakingmc.gigachat.common.text;

import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageBodyTest {

    private final MessageBody body = new MessageBody(Text.of("[{link}](url:{url})", MessageBody.Link.PLACEHOLDERS));

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void plainTextStaysPlain() {
        assertNull(this.body.render("hello world", code -> true, true, List.of()));
        assertNull(this.body.render("&chi", MessageBody.ColorAccess.NONE, true, List.of()));
    }

    @Test
    void appliesOnlyAllowedCodes() {
        final Component rendered = this.body.render("&chi &lbold", code -> code == 'c', true, List.of());
        assertNotNull(rendered);
        assertEquals("hi &lbold", plain(rendered));
        assertEquals(NamedTextColor.RED, rendered.children().get(0).color());
    }

    @Test
    void appliesHexWithItsPermission() {
        final Component rendered = this.body.render("&#ff8800orange", code -> code == MessageBody.HEX, true, List.of());
        assertNotNull(rendered);
        assertEquals("orange", plain(rendered));
        assertEquals(TextColor.color(0xff8800), rendered.children().get(0).color());
    }

    @Test
    void makesLinksClickableAsWritten() {
        final Component rendered = this.body.render("see www.example.com now", MessageBody.ColorAccess.NONE, true, List.of());
        assertNotNull(rendered);
        assertEquals("see www.example.com now", plain(rendered));
        final Component link = rendered.children().get(1);
        assertEquals(ClickEvent.openUrl("https://www.example.com"), link.clickEvent());
        assertNull(this.body.render("see www.example.com", MessageBody.ColorAccess.NONE, false, List.of()));
    }

    @Test
    void leavesMalformedLinksAsText() {
        for (final String text : List.of("https://|", "https://[x", "https://a.com/%zz", "https://a.com/a#b#c")) {
            assertNull(this.body.render(text, code -> true, true, List.of()), text);
        }
    }

    @Test
    void endsALinkBeforeACharacterAddressesCannotHave() {
        final Component rendered = this.body.render("\"https://example.com\"", code -> true, true, List.of());
        assertNotNull(rendered);
        assertEquals(ClickEvent.openUrl("https://example.com"), rendered.children().get(1).clickEvent());
        assertEquals("\"https://example.com\"", plain(rendered));
    }

    @Test
    void makesLinksToCyrillicDomainsClickable() {
        final Component rendered = this.body.render("https://пример.рф/путь", code -> true, true, List.of());
        assertNotNull(rendered);
        assertEquals(ClickEvent.openUrl("https://пример.рф/путь"), rendered.children().get(0).clickEvent());
    }

    @Test
    void findsLinksRightAfterAColorCode() {
        for (final String text : List.of("&bhttps://site.com", "&#ff8800https://site.com")) {
            final Component rendered = this.body.render(text, code -> true, true, List.of());
            assertNotNull(rendered);
            assertTrue(clicks(rendered, ClickEvent.openUrl("https://site.com")), text);
        }
        final Component word = this.body.render("xhttps://site.com", MessageBody.ColorAccess.NONE, true, List.of());
        assertNull(word);
    }

    private static boolean clicks(Component component, ClickEvent click) {
        if (click.equals(component.clickEvent())) return true;
        for (final Component child : component.children()) {
            if (clicks(child, click)) return true;
        }
        return false;
    }

    @Test
    void putsSpansInPlaceAndKeepsColorsAround() {
        final Component rendered = this.body.render("&chey @Bob!", code -> true, true,
                List.of(new MessageBody.Span(6, 10, Component.text("@Bob", NamedTextColor.YELLOW))));
        assertNotNull(rendered);
        assertEquals("hey @Bob!", plain(rendered));
    }

    @Test
    void remoteAccessReadsTheListedCodes() {
        final MessageBody.ColorAccess access = MessageBody.ColorAccess.of("ab#");
        assertEquals(true, access.allows('a'));
        assertEquals(true, access.allows(MessageBody.HEX));
        assertEquals(false, access.allows('c'));
    }

    @Test
    void aColorCodeAloneIsEmpty() {
        final MessageBody.ColorAccess all = code -> true;
        org.junit.jupiter.api.Assertions.assertTrue(MessageBody.isEmpty("&c", all));
        org.junit.jupiter.api.Assertions.assertTrue(MessageBody.isEmpty(" &c &l &#ff0000 ", all));
        org.junit.jupiter.api.Assertions.assertFalse(MessageBody.isEmpty("&c", MessageBody.ColorAccess.NONE));
        org.junit.jupiter.api.Assertions.assertFalse(MessageBody.isEmpty("&cA", all));
        org.junit.jupiter.api.Assertions.assertFalse(MessageBody.isEmpty("!", all));
    }

    @Test
    void appliesShadowsWithTheirPermission() {
        final MessageBody.ColorAccess shadows = code -> code == MessageBody.SHADOW || code == 'c';
        final Component rendered = this.body.render("$#112233:80dim &chi$445566 bright", shadows, true, List.of());
        assertNotNull(rendered);
        assertEquals("dim hi bright", plain(rendered));
        assertEquals(ShadowColor.shadowColor(0x80112233), rendered.children().get(0).shadowColor());
        // A color ends the shadow before it.
        assertNull(rendered.children().get(1).shadowColor());
        assertEquals(ShadowColor.shadowColor(0xFF445566), rendered.children().get(2).shadowColor());
        assertEquals(NamedTextColor.RED, rendered.children().get(2).color());

        assertNull(this.body.render("$#112233 costs $100", code -> code == 'c', true, List.of()));
        final Component partial = this.body.render("$#11223 $1122334", shadows, true, List.of());
        assertNotNull(partial);
        assertEquals("$#11223 4", plain(partial));
    }

    @Test
    void listsTheShadowPermissionForOtherServers() {
        final MessageBody.ColorAccess remote = MessageBody.ColorAccess.of("c$");
        org.junit.jupiter.api.Assertions.assertTrue(remote.allows(MessageBody.SHADOW));
        org.junit.jupiter.api.Assertions.assertTrue(MessageBody.isEmpty(" $#000000:80 $000000 &c", remote));
        org.junit.jupiter.api.Assertions.assertFalse(MessageBody.isEmpty("$#000000", code -> code == 'c'));
        org.junit.jupiter.api.Assertions.assertFalse(MessageBody.isEmpty("$#00000", remote));
    }
}
