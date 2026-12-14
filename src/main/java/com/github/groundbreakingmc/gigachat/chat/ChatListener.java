package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Takes over Paper's chat.
 *
 * <p>The event is not cancelled, so logging and bridge plugins still see every message that was
 * sent. Instead, players are removed from its viewers and GigaChat delivers the message itself.
 * The console stays a viewer until {@link EventPriority#MONITOR}, so a plugin can still hide a
 * message from it; then GigaChat takes the console out and writes its line to the server log.
 *
 * <p>Checks run at the configured priority. Delivery waits for {@link EventPriority#MONITOR}, so a
 * plugin that cancels the event after GigaChat's checks still stops the message.
 */
public final class ChatListener implements Listener {

    /** The logger the server writes chat with. */
    private static final ComponentLogger CHAT_LOG = ComponentLogger.logger("net.minecraft.server.MinecraftServer");
    /** How long the server trusts a signed message. */
    private static final Duration TRUSTED_FOR = Duration.ofMinutes(5);

    private final Plugin plugin;
    private final ChatProcessor processor;
    private final ChatModule module;
    private final MessageDeletion deletion;
    /** Messages that passed the checks, waiting for MONITOR. Keys are compared by identity. */
    private final Map<AsyncChatEvent, Pending> pending;

    private @Nullable EventPriority priority;

    /**
     * Creates the listener. It starts listening on {@link #register}.
     *
     * @param plugin    the plugin that owns the listener
     * @param processor the processor that checks and sends messages
     * @param module    the chat module, whose settings are read for every message, so a reload applies at once
     * @param deletion  remembers chat for deletions, used while deletion is on
     */
    public ChatListener(@NotNull Plugin plugin, @NotNull ChatProcessor processor,
                        @NotNull ChatModule module, @NotNull MessageDeletion deletion) {
        this.plugin = plugin;
        this.processor = processor;
        this.module = module;
        this.deletion = deletion;
        this.pending = new ConcurrentHashMap<>();
    }

    /**
     * Starts listening, or moves the checks to another priority.
     *
     * @param priority the priority at which messages are checked
     */
    public void register(@NotNull EventPriority priority) {
        if (priority == this.priority) return;
        HandlerList.unregisterAll(this);

        Bukkit.getPluginManager().registerEvent(AsyncChatEvent.class, this, priority,
                (listener, event) -> {
                    if (event instanceof AsyncChatEvent chat) this.check(chat);
                }, this.plugin, true);
        Bukkit.getPluginManager().registerEvent(AsyncChatEvent.class, this, EventPriority.MONITOR,
                (listener, event) -> {
                    if (event instanceof AsyncChatEvent chat) this.deliver(chat);
                }, this.plugin, false);
        this.priority = priority;
    }

    /**
     * Stops listening.
     */
    public void unregister() {
        HandlerList.unregisterAll(this);
        this.priority = null;
        this.pending.clear();
    }

    private void check(AsyncChatEvent event) {
        // Read once: the checks and the delivery use the same settings even if a reload happens between.
        final ChatSettings settings = this.module.settings();
        final String text = PlainTextComponentSerializer.plainText().serialize(event.message());
        final ChatLine line = this.processor.prepare(settings, event.getPlayer(), text);
        if (line == null) {
            event.setCancelled(true);
            return;
        }

        event.viewers().removeIf(Player.class::isInstance);
        // Bridges such as DiscordSRV and the chat game read the event's message: give them the
        // message as players see it, after the filters and without the color codes that were applied.
        event.message(line.body() != null ? line.body() : Component.text(line.text()));
        final var consoleLine = line.render(line.channel().template(line, null, false));
        event.renderer(ChatRenderer.viewerUnaware((source, displayName, message) -> consoleLine));
        this.pending.put(event, new Pending(line, settings,
                this.deletion.isEnabled() ? this.deletion : null, consoleLine));
    }

    private void deliver(AsyncChatEvent event) {
        final Pending pending = this.pending.remove(event);
        if (pending == null || event.isCancelled()) return;

        this.processor.send(pending.line(), pending.settings(), pending.deletion());
        if (event.viewers().remove(Bukkit.getConsoleSender())) {
            final boolean notSecure = !pending.settings().hideNotSecure() && !trusted(event.signedMessage());
            log(pending.consoleLine(), notSecure);
        }
    }

    /**
     * Writes a chat line to the server log the way the server writes chat: the same logger, message
     * and arguments, so log settings and filters treat both lines alike. The server would turn the
     * line into its own component and back before writing it.
     *
     * @param line      the line the console gets
     * @param notSecure whether to mark the line {@code [Not Secure]}
     */
    private static void log(Component line, boolean notSecure) {
        if (notSecure) {
            CHAT_LOG.info("[{}] {}", "Not Secure", line);
        } else {
            CHAT_LOG.info("{}", line);
        }
    }

    /** Tells whether the server trusts a message: it is signed and at most five minutes old. */
    private static boolean trusted(SignedMessage message) {
        return message.signature() != null && !Instant.now().isAfter(message.timestamp().plus(TRUSTED_FOR));
    }

    private record Pending(ChatLine line, ChatSettings settings, @Nullable MessageDeletion deletion,
                           Component consoleLine) {
    }
}
