package com.github.groundbreakingmc.gigachat.common.text;

import com.github.groundbreakingmc.gikymessage.Text;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

/**
 * A compiled template and what its result depends on.
 *
 * @param text            the compiled template
 * @param viewerDependent {@code true} if it uses {@code viewer:} or {@code rel:} placeholders, so
 *                        it must be rendered for each viewer; otherwise one render serves everyone
 * @param senderKeys      the names it uses under {@code sender:}, such as {@code prefix}; a message
 *                        sent to another server carries the values of exactly these
 * @param <C>             the render context
 */
public record Template<C>(@NotNull Text<C> text, boolean viewerDependent, @NotNull Set<String> senderKeys) {
}
