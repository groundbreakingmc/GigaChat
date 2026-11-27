package com.github.groundbreakingmc.gigachat.common.network;

import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.mylib.config.Config;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Connects this server to the others of the network and hands their messages to the modules
 * that subscribed. Set up once at startup: switching the network on or off needs a restart.
 *
 * <p>Received messages are read and handled one after another on a thread of their own, in the
 * order they came, so rendering and delivering them stays off the server thread.
 */
public final class NetworkService {

    private final Logger logger;
    private final @Nullable NetworkTransport transport;
    private final @Nullable ExecutorService handler;
    private final List<Consumer<NetworkMessage>> subscribers = new CopyOnWriteArrayList<>();

    private NetworkService(Logger logger, @Nullable NetworkTransport transport) {
        this.logger = logger;
        this.transport = transport;
        this.handler = transport == null ? null : Executors.newSingleThreadExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "GigaChat-Network");
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Starts the transport chosen in {@code config.yml}, or nothing when the network is off.
     *
     * @param plugin the plugin that owns the transport
     * @param config {@code config.yml}
     * @return the service
     * @throws ConfigException if the transport is unknown
     */
    public static @NotNull NetworkService start(@NotNull Plugin plugin, @NotNull Config config) {
        if (!config.boolOr("network.enable", false)) return new NetworkService(plugin.getLogger(), null);

        final String name = config.strOr("network.transport", "plugin-messaging").toLowerCase(Locale.ROOT);
        final NetworkTransport transport = switch (name) {
            case "plugin-messaging" -> new PluginMessagingTransport(plugin);
            default -> throw new ConfigException("config.yml", "network.transport",
                    "must be plugin-messaging, got '" + name + "'");
        };
        final NetworkService service = new NetworkService(plugin.getLogger(), transport);
        transport.start(service::receive);
        return service;
    }

    /**
     * Tells whether this server is part of a network.
     *
     * @return {@code true} if messages go to other servers
     */
    public boolean enabled() {
        return this.transport != null;
    }

    /**
     * Sends a message to every other server. Does nothing when the network is off.
     *
     * @param message the message
     */
    public void publish(@NotNull NetworkMessage message) {
        if (this.transport == null) return;
        try {
            final byte[] payload = NetworkCodec.encode(message);
            if (payload.length > this.transport.maxPayload()) {
                this.logger.warning("A network message of " + payload.length + " bytes was not sent: the transport carries at most "
                        + this.transport.maxPayload() + ". Long formats with many sender placeholders make messages larger.");
                return;
            }
            // Plugin messaging needs an online player to carry it; without one nobody here is chatting.
            this.transport.send(payload);
        } catch (IOException | RuntimeException e) {
            this.logger.log(Level.WARNING, "Could not send a network message", e);
        }
    }

    /**
     * Starts receiving messages from other servers.
     *
     * @param subscriber gets each message, on the network thread
     * @return stops this subscription
     */
    public @NotNull Runnable subscribe(@NotNull Consumer<NetworkMessage> subscriber) {
        this.subscribers.add(subscriber);
        return () -> this.subscribers.remove(subscriber);
    }

    /**
     * Stops the transport.
     */
    public void stop() {
        if (this.transport != null) this.transport.stop();
        if (this.handler != null) this.handler.shutdown();
        this.subscribers.clear();
    }

    private void receive(byte[] payload) {
        if (this.handler == null) return;
        try {
            this.handler.execute(() -> this.handle(payload));
        } catch (RejectedExecutionException e) {
            // The service is stopping.
        }
    }

    private void handle(byte[] payload) {
        final NetworkMessage message;
        try {
            message = NetworkCodec.decode(payload);
        } catch (IOException | RuntimeException e) {
            this.logger.log(Level.FINE, "Ignoring a network message that cannot be read", e);
            return;
        }
        if (message == null) return;
        for (final Consumer<NetworkMessage> subscriber : this.subscribers) {
            try {
                subscriber.accept(message);
            } catch (RuntimeException e) {
                this.logger.log(Level.SEVERE, "Could not handle a network message", e);
            }
        }
    }
}
