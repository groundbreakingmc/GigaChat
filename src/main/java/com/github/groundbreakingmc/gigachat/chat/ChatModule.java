package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.chat.deletion.DeleteCommand;
import com.github.groundbreakingmc.gigachat.chat.deletion.ForeignChatRecorder;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.chat.delivery.PacketDelivery;
import com.github.groundbreakingmc.gigachat.chat.channel.Channel;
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
import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import com.github.groundbreakingmc.mylib.config.Config;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiFunction;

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
        this.addPlaceholders(plugin.placeholders(), players);
    }

    /**
     * Adds {@code chat_hidden} and {@code mentions_hidden}, whether a player turned the chat or
     * the notices of their mentions off, {@code chat_locked}, whether {@code /chatlock} closed
     * the chat, {@code chat_locked_bypass}, whether the player may write to it anyway,
     * {@code channel} and {@code channel_name}, the channel their messages go to,
     * {@code channels}, every channel, and {@code spied_channels}, those they spy on. For any
     * channel: {@code channel_can_<channel>}, whether the player may use it,
     * {@code channel_name_<channel>}, {@code channel_symbol_<channel>},
     * {@code channel_prefix_<channel>}, {@code channel_network_<channel>},
     * {@code channel_spy_<channel>}, and {@code cooldown_<channel>}, the time left before the
     * player may write there again.
     */
    private void addPlaceholders(PlaceholderRegistry placeholders, PlayerDataStore players) {
        placeholders.add(this, "chat_hidden", player -> players.get(player).has(PlayerFlag.HIDE_CHAT));
        placeholders.add(this, "mentions_hidden", player -> players.get(player).has(PlayerFlag.HIDE_MENTIONS));
        placeholders.add(this, "chat_locked", player -> this.lock.isLocked());
        placeholders.add(this, "chat_locked_bypass", this.lock::bypasses);
        placeholders.add(this, "channel", player -> {
            final Channel channel = this.settings.channels().current(player, players.get(player));
            return channel == null ? null : channel.id();
        });
        placeholders.add(this, "channel_name", player -> {
            final Channel channel = this.settings.channels().current(player, players.get(player));
            return channel == null ? null : channel.displayName();
        });
        placeholders.addList(this, "channels", player -> this.settings.channels().ids());
        placeholders.addList(this, "spied_channels", player -> {
            final PlayerData data = players.get(player);
            return this.settings.channels().ids().stream().filter(data::spies).toList();
        });
        this.addChannel(placeholders, "channel_can_", (player, channel) -> channel.allows(player));
        this.addChannel(placeholders, "channel_name_", (player, channel) -> channel.displayName());
        this.addChannel(placeholders, "channel_symbol_", (player, channel) ->
                channel.symbol() == Channel.NO_SYMBOL ? "" : String.valueOf(channel.symbol()));
        this.addChannel(placeholders, "channel_prefix_", (player, channel) -> channel.prefix());
        this.addChannel(placeholders, "channel_network_", (player, channel) -> channel.network());
        this.addChannel(placeholders, "channel_spy_", (player, channel) -> players.get(player).spies(channel.id()));
        this.addChannel(placeholders, "cooldown_", (player, channel) -> channel.checks().cooldown(player));
    }

    /** Adds a placeholder of the channel named after its prefix. */
    private void addChannel(PlaceholderRegistry placeholders, String prefix, BiFunction<Player, Channel, ?> value) {
        placeholders.addWithArgument(this, prefix, (player, id) -> {
            final Channel channel = this.settings.channels().byId(id);
            return channel == null ? null : value.apply(player, channel);
        });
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
            this.plugin.sounds().serverSound(PlayerSetting.MENTION_SOUND, loaded.mentionSound());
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
            this.mentionToggleCommand.bind(configs.files().get(ChatSettingsLoader.MENTIONS_FILE, ChatSettingsLoader.VERSION)
                            .strListOr("toggle-command", List.of("mentiontoggle")),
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
        this.plugin.sounds().serverSound(PlayerSetting.MENTION_SOUND, null);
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
