package com.github.groundbreakingmc.gigachat.chat.deletion;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.chat.delivery.MessageDelivery;
import com.github.groundbreakingmc.gigachat.chat.delivery.PacketDelivery;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.network.NetworkMessage;
import com.github.groundbreakingmc.gigachat.common.network.NetworkService;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Deleting chat messages and broadcasts: turns {@link MessageDeletion} on with the settings of
 * {@code deletion.yml}, runs {@code /deletemessage} and takes deletions from other servers.
 *
 * <p>Runs only while the chat or broadcasts do, as only their messages can be deleted.
 */
public final class DeletionModule implements GigaModule, Listener {

    private static final String FILE = "deletion.yml";
    private static final double VERSION = 1.0;

    private final GigaChat plugin;
    /** Outlives reloads, so the chat histories stay. */
    private final MessageDeletion deletion;
    private final NetworkService network;
    private final CommandBinding command;
    private final DeleteCommand executor;
    /** A {@code ForeignChatRecorder} while it records; typed loosely so PacketEvents loads only when used. */
    private @Nullable Object recorder;
    private @Nullable Runnable networkSubscription;
    private volatile Settings settings;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the
     *               message deletion that chat and broadcasts share
     */
    public DeletionModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.deletion = plugin.deletion();
        this.network = plugin.network();
        this.command = new CommandBinding(plugin);
        this.executor = new DeleteCommand(this, this.deletion, this.network);
    }

    /**
     * Returns the settings in use.
     *
     * @return the current settings
     */
    @NotNull Settings settings() {
        return this.settings;
    }

    @Override
    public @NotNull String id() {
        return "deletion";
    }

    @Override
    public boolean wanted(@NotNull Config config) {
        return GigaModule.super.wanted(config)
                && (config.boolOr("modules.chat", true) || config.boolOr("modules.broadcast", true));
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Settings loaded = Settings.load(configs.files().get(FILE, VERSION), configs);
        final MessageDelivery delivery = MessageDelivery.choose(this.plugin, this.plugin.formatChoice(),
                configs.config());
        return () -> {
            this.settings = loaded;
            this.deletion.enable(loaded.deletion(), delivery);
            // Moderators clean up spam in a row, so the command has no cooldown.
            this.command.bind(loaded.command(), this.executor);
            this.updateRecorder(delivery);
            if (this.networkSubscription == null) this.start();
        };
    }

    /** Registers what lives as long as the module runs, the first time it is applied. */
    private void start() {
        Bukkit.getPluginManager().registerEvents(this, this.plugin);
        this.networkSubscription = this.network.subscribe(message -> {
            if (message instanceof NetworkMessage.Delete delete) {
                this.deletion.delete(this.deletion.idOf(delete.uuid()), delete.deletedBy());
            }
        });
    }

    @Override
    public void disable() {
        if (this.networkSubscription != null) this.networkSubscription.run();
        this.networkSubscription = null;
        HandlerList.unregisterAll(this);
        this.command.unbind();
        this.stopRecorder();
        this.deletion.disable();
    }

    /**
     * Lines of other plugins can only be seen through PacketEvents. With the server's API
     * delivering chat, GigaChat's own lines would pass the recorder too and be remembered twice,
     * so it records only next to the packet delivery.
     */
    private void updateRecorder(MessageDelivery delivery) {
        if (!(delivery instanceof PacketDelivery)) {
            this.stopRecorder();
        } else if (this.recorder == null) {
            final ForeignChatRecorder recorder = new ForeignChatRecorder(this.deletion);
            recorder.register();
            this.recorder = recorder;
        }
    }

    private void stopRecorder() {
        if (this.recorder instanceof ForeignChatRecorder recorder) recorder.unregister();
        this.recorder = null;
    }

    @EventHandler
    private void onQuit(PlayerQuitEvent event) {
        this.deletion.forget(event.getPlayer().getUniqueId());
    }

    /**
     * The module's settings. Immutable.
     *
     * @param deletion how deletion looks
     * @param command  the delete command name followed by its aliases
     * @param usage    its context is the command as typed
     * @param deleted  its context is the number of players whose chat was redrawn
     * @param notFound shown when nobody online saw the message
     * @param common   the messages several modules share
     */
    record Settings(MessageDeletion.Settings deletion, List<String> command, Text<String> usage,
                    Text<Long> deleted, Component notFound, CommonMessages common) {

        static Settings load(Config config, SharedConfigs configs) {
            final String rawColor = config.strOr("deleted-color", "#a87b7b");
            final TextColor color = TextColor.fromHexString(rawColor);
            if (color == null) {
                throw config.error("deleted-color", "must be a color like #a87b7b, got '" + rawColor + "'");
            }
            final List<String> command = config.strListOr("command", List.of("deletemessage"));
            if (command.isEmpty() || command.get(0).isBlank()) {
                throw config.error("command", "must name the command the delete button runs");
            }
            final Texts texts = configs.messageTexts();
            return new Settings(
                    new MessageDeletion.Settings(
                            configs.formats().deleteButtons(),
                            command.get(0).trim().toLowerCase(Locale.ROOT),
                            color,
                            texts.text("deletion.hover", Texts.single("name"))
                    ),
                    command,
                    texts.text("deletion.usage", Texts.single("command")),
                    texts.text("deletion.deleted", key -> key.equals("players")
                            ? (count, value) -> value.number(count)
                            : null),
                    texts.component("deletion.not-found"),
                    configs.common()
            );
        }
    }
}
