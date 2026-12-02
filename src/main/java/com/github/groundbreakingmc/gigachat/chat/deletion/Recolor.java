package com.github.groundbreakingmc.gigachat.chat.deletion;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;

/**
 * Paints a whole component in one color, children and translation arguments included.
 *
 * <p>Used for deleted messages. Strikethrough would keep every original color, so a colorful
 * message would stay just as loud; one pale color reads as "gone" at a glance.
 */
final class Recolor {

    /** Whether the server's Adventure has translation arguments, which came with 4.15; checked once. */
    private static final boolean HAS_ARGUMENTS = hasArguments();

    private Recolor() {
    }

    static Component deep(Component component, TextColor color) {
        Component result = component.color(color).decoration(TextDecoration.OBFUSCATED, false);
        if (HAS_ARGUMENTS && result instanceof TranslatableComponent translatable) {
            result = Arguments.recolor(translatable, color);
        }
        if (result.children().isEmpty()) return result;
        final List<Component> children = new ArrayList<>(result.children().size());
        for (final Component child : result.children()) {
            children.add(deep(child, color));
        }
        return result.children(children);
    }

    private static boolean hasArguments() {
        try {
            TranslatableComponent.class.getMethod("arguments");
            return true;
        } catch (NoSuchMethodException missing) {
            return false;
        }
    }

    /** The calls into the arguments API, loaded only where {@link #HAS_ARGUMENTS} is {@code true}. */
    private static final class Arguments {

        private static Component recolor(TranslatableComponent translatable, TextColor color) {
            if (translatable.arguments().isEmpty()) return translatable;
            final List<Component> arguments = new ArrayList<>(translatable.arguments().size());
            for (final var argument : translatable.arguments()) {
                arguments.add(deep(argument.asComponent(), color));
            }
            return translatable.arguments(arguments);
        }
    }
}
