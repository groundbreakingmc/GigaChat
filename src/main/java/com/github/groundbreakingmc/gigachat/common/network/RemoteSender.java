package com.github.groundbreakingmc.gigachat.common.network;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;

/**
 * The author of a message from another server, as that server saw them.
 *
 * @param id     the player's id, for ignore lists
 * @param name   the player's name
 * @param values the player's {@code sender:} placeholder values, by key
 * @param colors the color codes the player may use, as {@code MessageBody#allowedCodes} lists them
 * @param links  whether the player may post clickable links
 * @param style  the player's message style for {@code {color}}, empty for none
 */
public record RemoteSender(@NotNull UUID id, @NotNull String name, @NotNull Map<String, Component> values,
                           @NotNull String colors, boolean links, @NotNull String style) {
}
