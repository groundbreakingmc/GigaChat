package com.github.groundbreakingmc.gigachat.common.network;

import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/**
 * Carries GigaChat's messages between the servers of a network.
 */
public interface NetworkTransport {

    /**
     * Starts listening.
     *
     * @param receiver gets each message another server sent
     */
    void start(@NotNull Consumer<byte[]> receiver);

    /**
     * Returns the largest payload the transport carries.
     *
     * @return the limit in bytes
     */
    int maxPayload();

    /**
     * Sends a message to every other server.
     *
     * @param payload the encoded message, no larger than {@link #maxPayload()}
     * @return {@code false} if it could not be sent now, such as with plugin messaging while this
     * server has no players
     */
    boolean send(byte @NotNull [] payload);

    /**
     * Stops listening.
     */
    void stop();
}
