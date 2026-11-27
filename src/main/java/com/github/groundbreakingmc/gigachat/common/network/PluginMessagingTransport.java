package com.github.groundbreakingmc.gigachat.common.network;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.function.Consumer;

/**
 * Sends messages through the proxy's plugin messaging channel: the {@code BungeeCord} channel's
 * {@code Forward} to {@code ALL}. Works on BungeeCord and on Velocity with BungeeCord channels on.
 *
 * <p>A plugin message travels through a player's connection, so a server without players can
 * neither send nor receive. For chat that is fine: nobody there writes or reads.
 */
public final class PluginMessagingTransport implements NetworkTransport, PluginMessageListener {

    private static final String CHANNEL = "BungeeCord";
    private static final String SUBCHANNEL = "GigaChat";
    /** The proxy hands the payload to other servers in a packet that holds at most 32767 bytes. */
    private static final int MAX_PAYLOAD = 30_000;

    private final Plugin plugin;
    private Consumer<byte[]> receiver;

    /**
     * Creates the transport.
     *
     * @param plugin the plugin that owns the channel
     */
    public PluginMessagingTransport(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void start(@NotNull Consumer<byte[]> receiver) {
        this.receiver = receiver;
        Bukkit.getMessenger().registerOutgoingPluginChannel(this.plugin, CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(this.plugin, CHANNEL, this);
    }

    @Override
    public int maxPayload() {
        return MAX_PAYLOAD;
    }

    @Override
    public boolean send(byte @NotNull [] payload) {
        final Iterator<? extends Player> players = Bukkit.getOnlinePlayers().iterator();
        if (!players.hasNext()) return false;

        final ByteArrayOutputStream bytes = new ByteArrayOutputStream(payload.length + 32);
        try (final DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeUTF("Forward");
            out.writeUTF("ALL");
            out.writeUTF(SUBCHANNEL);
            out.writeShort(payload.length);
            out.write(payload);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        players.next().sendPluginMessage(this.plugin, CHANNEL, bytes.toByteArray());
        return true;
    }

    @Override
    public void stop() {
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(this.plugin, CHANNEL);
        Bukkit.getMessenger().unregisterIncomingPluginChannel(this.plugin, CHANNEL, this);
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!CHANNEL.equals(channel)) return;
        try (final DataInputStream in = new DataInputStream(new ByteArrayInputStream(message))) {
            if (!SUBCHANNEL.equals(in.readUTF())) return;
            final byte[] payload = new byte[in.readUnsignedShort()];
            in.readFully(payload);
            this.receiver.accept(payload);
        } catch (IOException e) {
            // Other plugins use the same channel with their own layouts; those are not ours.
        }
    }
}
