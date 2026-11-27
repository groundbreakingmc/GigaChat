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

    private Recolor() {
    }

    static Component deep(Component component, TextColor color) {
        Component result = component.color(color).decoration(TextDecoration.OBFUSCATED, false);
        if (result instanceof TranslatableComponent translatable && !translatable.arguments().isEmpty()) {
            final List<Component> arguments = new ArrayList<>(translatable.arguments().size());
            for (final var argument : translatable.arguments()) {
                arguments.add(deep(argument.asComponent(), color));
            }
            result = translatable.arguments(arguments);
        }
        if (result.children().isEmpty()) return result;
        final List<Component> children = new ArrayList<>(result.children().size());
        for (final Component child : result.children()) {
            children.add(deep(child, color));
        }
        return result.children(children);
    }
}
