package com.github.groundbreakingmc.gigachat.common.log;

import org.jetbrains.annotations.NotNull;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Writes chat and private messages to {@code logs/<date>.log} in the plugin folder, one file per
 * day. Lines are written on a thread of their own, in order, and flushed at once, so the file
 * stays complete if the server stops unexpectedly.
 */
public final class MessageLog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Logger logger;
    private final File folder;
    private final ExecutorService executor;
    private BufferedWriter writer;
    private LocalDate writerDate;

    /**
     * Creates the log.
     *
     * @param logger     where write errors go
     * @param dataFolder the plugin folder
     */
    public MessageLog(@NotNull Logger logger, @NotNull File dataFolder) {
        this.logger = logger;
        this.folder = new File(dataFolder, "logs");
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "GigaChat-Log");
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Writes a line, prefixed with the time and the category.
     *
     * @param category what the line is about, such as a channel id or {@code pm}
     * @param line     the plain text
     */
    public void write(@NotNull String category, @NotNull String line) {
        final LocalDate date = LocalDate.now();
        final String entry = '[' + LocalTime.now().format(TIME) + "] [" + category + "] " + line;
        try {
            this.executor.execute(() -> this.append(date, entry));
        } catch (RejectedExecutionException ignored) {
            // The plugin is stopping; the line is lost with whatever else is not written yet.
        }
    }

    /**
     * Writes the remaining lines and closes the file.
     */
    public void close() {
        this.executor.shutdown();
        try {
            this.executor.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        this.closeWriter();
    }

    private void append(LocalDate date, String entry) {
        try {
            if (!date.equals(this.writerDate)) {
                this.closeWriter();
                Files.createDirectories(this.folder.toPath());
                this.writer = Files.newBufferedWriter(new File(this.folder, date + ".log").toPath(),
                        StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                this.writerDate = date;
            }
            this.writer.write(entry);
            this.writer.newLine();
            this.writer.flush();
        } catch (IOException e) {
            this.logger.log(Level.WARNING, "Could not write the message log", e);
            this.closeWriter();
        }
    }

    private void closeWriter() {
        if (this.writer == null) return;
        try {
            this.writer.close();
        } catch (IOException ignored) {
            // Nothing more can be done for a file that fails to close.
        }
        this.writer = null;
        this.writerDate = null;
    }
}
