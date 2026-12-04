package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.chat.deletion.DeleteCommand;
import com.github.groundbreakingmc.gigachat.chat.deletion.ForeignChatRecorder;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.chat.delivery.PacketDelivery;
import com.github.groundbreakingmc.gigachat.chat.channel.ChannelCommand;
import com.github.groundbreakingmc.gigachat.chat.clear.ClearCommand;
import com.github.groundbreakingmc.gigachat.chat.spy.SpyCommand;
import com.github.groundbreakingmc.gigachat.chat.spy.SpyNotifier;
import com.github.groundbreakingmc.gigachat.common.check.ChatLock;
import com.github.groundbreakingmc.gigachat.common.command.CommandCooldown;
import com.github.groundbreakingmc.gigachat.common.command.FlagToggleCommand;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.network.NetworkMessage;
import com.github.groundbreakingmc.gigachat.common.network.NetworkService;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import com.github.groundbreakingmc.mylib.config.Config;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Public chat: channels, their checks, recipients and delivery.
 */
public final class ChatModule implements GigaModule, Listener {

    private final GigaChat plugin;
    private final ChatSettingsLoader loader;
    private final ChatListener chatListener;
    /** Outlives reloads, so the chat histories stay; broadcasts use it too. */
    private final MessageDeletion deletion;
    private final CommandBinding deleteCommand;
    private final DeleteCommand deleteExecutor;
    private final CommandBinding spyCommand;
    private final SpyCommand spyExecutor;
    private final CommandBinding clearCommand;
    private final ClearCommand clearExecutor;
    private final CommandBinding channelCommand;
    private final ChannelCommand channelExecutor;
    private final ChatLock lock;
    private final CommandBinding lockCommand;
    private final CommandBinding toggleCommand;
    private final FlagToggleCommand toggleExecutor;
    private final CommandBinding mentionToggleCommand;
    private final FlagToggleCommand mentionToggleExecutor;
    /** A {@code ForeignChatRecorder} while it records; typed loosely so PacketEvents loads only when used. */
    private @Nullable Object recorder;
    private final NetworkService network;
    private final ChatProcessor processor;
    private @Nullable Runnable networkSubscription;
    private volatile ChatSettings settings;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns listeners and files and holds the shared services; the
     *               chat lock and the chat histories belong to this module's commands and settings
     */
    public ChatModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.lock = plugin.chatLock();
        this.deletion = plugin.deletion();
        this.network = plugin.network();
        this.loader = new ChatSettingsLoader(plugin);
        final PlayerDataStore players = plugin.players();
        this.processor = new ChatProcessor(players, plugin.styles(), this.network,
                new SpyNotifier(players, plugin.formatChoice()), this.lock, this.deletion);
        this.chatListener = new ChatListener(plugin, this.processor, this, this.deletion);
        this.deleteCommand = new CommandBinding(plugin);
        this.deleteExecutor = new DeleteCommand(this, this.deletion, this.network);
        this.spyCommand = new CommandBinding(plugin);
        this.spyExecutor = new SpyCommand(this, players, plugin.visibility());
        this.clearCommand = new CommandBinding(plugin);
        this.clearExecutor = new ClearCommand(this, this.deletion);
        this.channelCommand = new CommandBinding(plugin);
        this.channelExecutor = new ChannelCommand(this, players);
        this.lockCommand = new CommandBinding(plugin);
        this.toggleCommand = new CommandBinding(plugin);
        this.toggleExecutor = new FlagToggleCommand("gigachat.command.chattoggle", PlayerFlag.HIDE_CHAT, players);
        this.mentionToggleCommand = new CommandBinding(plugin);
        this.mentionToggleExecutor = new FlagToggleCommand("gigachat.command.mentiontoggle", PlayerFlag.HIDE_MENTIONS,
                players);
    }

    /**
     * Returns the settings in use. Read them once per message or command: a reload swaps them.
     *
     * @return the current settings
     */
    public @NotNull ChatSettings settings() {
        return this.settings;
    }

    @Override
    public @NotNull String id() {
        return "chat";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Config config = configs.files().get(ChatSettingsLoader.FILE, ChatSettingsLoader.VERSION);
        final ChatSettings loaded = this.loader.load(configs, config);

        return () -> {
            if (loaded.deletion() != null) this.deletion.enable(loaded.deletion(), loaded.delivery());
            else this.deletion.disable();
            this.settings = loaded;
            this.lock.messages(loaded.lockMessages());
            this.toggleExecutor.messages(loaded.toggleMessages());
            this.mentionToggleExecutor.messages(loaded.mentionToggleMessages());

            this.chatListener.register(loaded.listenerPriority());
            this.deleteCommand.bind(loaded.deleteCommand(), this.deleteExecutor);
            final CommandCooldown cooldown = configs.commandCooldown();
            this.spyCommand.bind(config.strListOr("spy.command", List.of("chatspy")),
                    cooldown.guard(this.spyExecutor));
            this.clearCommand.bind(config.strListOr("clear.command", List.of("clearchat")),
                    cooldown.guard(this.clearExecutor));
            this.channelCommand.bind(config.strListOr("channel-command", List.of("channel")),
                    cooldown.guard(this.channelExecutor));
            this.lockCommand.bind(config.strListOr("lock-command", List.of("chatlock")),
                    cooldown.guard(this.lock));
            this.toggleCommand.bind(config.strListOr("toggle-command", List.of("chattoggle")),
                    cooldown.guard(this.toggleExecutor));
            this.mentionToggleCommand.bind(config.strListOr("mentions.toggle-command", List.of("mentiontoggle")),
                    cooldown.guard(this.mentionToggleExecutor));
            this.updateRecorder(loaded);
            if (this.networkSubscription == null) this.start();
        };
    }

    /** Registers what lives as long as the module runs, the first time it is applied. */
    private void start() {
        Bukkit.getPluginManager().registerEvents(this, this.plugin);
        this.networkSubscription = this.network.subscribe(message -> {
            final ChatSettings settings = this.settings;
            if (message instanceof NetworkMessage.Chat chat) {
                this.processor.receive(chat, settings, settings.deletion() == null ? null : this.deletion);
            } else if (message instanceof NetworkMessage.Delete delete && settings.deletion() != null) {
                this.deletion.delete(this.deletion.idOf(delete.uuid()), delete.deletedBy());
            }
        });
    }

    @Override
    public void disable() {
        this.chatListener.unregister();
        if (this.networkSubscription != null) this.networkSubscription.run();
        this.networkSubscription = null;
        this.deleteCommand.unbind();
        this.spyCommand.unbind();
        this.clearCommand.unbind();
        this.channelCommand.unbind();
        this.lockCommand.unbind();
        this.toggleCommand.unbind();
        this.mentionToggleCommand.unbind();
        this.stopRecorder();
        this.deletion.disable();
        HandlerList.unregisterAll(this);
    }

    /**
     * Lines of other plugins can only be seen through PacketEvents, and are only needed while
     * deletion is on. With the server's API delivering chat, GigaChat's own lines would pass the
     * recorder too and be remembered twice, so it records only next to the packet delivery.
     */
    private void updateRecorder(ChatSettings settings) {
        final boolean wanted = settings.deletion() != null && settings.delivery() instanceof PacketDelivery;
        if (!wanted) {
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
        this.settings.channels().forget(event.getPlayer().getUniqueId());
        this.settings.autoReplies().forgetExpired();
        this.deletion.forget(event.getPlayer().getUniqueId());
    }
}
