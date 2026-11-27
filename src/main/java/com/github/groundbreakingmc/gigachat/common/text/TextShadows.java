package com.github.groundbreakingmc.gigachat.common.text;

import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.Style;

import java.lang.reflect.Method;

/**
 * Text shadows, which Adventure has from 4.18 (Paper 1.21.4). Every call into the shadow API is
 * in {@link Api}, which is loaded only where {@link #SUPPORTED} is {@code true}.
 */
final class TextShadows {

    /** Whether the server's Adventure has shadow colors; checked once. */
    static final boolean SUPPORTED = supported();

    private TextShadows() {
    }

    /**
     * Returns a style with a shadow. Call only where {@link #SUPPORTED} is {@code true}.
     *
     * @param style the style
     * @param argb  the shadow's alpha and color, such as {@code 0x80000000}
     * @return the style with the shadow
     */
    static Style with(Style style, int argb) {
        return Api.with(style, argb);
    }

    private static boolean supported() {
        try {
            Class.forName("net.kyori.adventure.text.format.ShadowColor", false, TextShadows.class.getClassLoader());
            for (final Method method : Style.class.getMethods()) {
                if (method.getName().equals("shadowColor")) return true;
            }
            return false;
        } catch (ClassNotFoundException | LinkageError missing) {
            return false;
        }
    }

    private static final class Api {

        private static Style with(Style style, int argb) {
            return style.shadowColor(ShadowColor.shadowColor(argb));
        }
    }
}
