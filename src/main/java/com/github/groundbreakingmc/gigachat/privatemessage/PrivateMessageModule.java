package com.github.groundbreakingmc.gigachat.privatemessage;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.check.ChatLock;
import com.github.groundbreakingmc.gigachat.common.check.Protection;
import com.github.groundbreakingmc.gigachat.common.command.FlagToggleCommand;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import com.github.groundbreakingmc.gigachat.common.player.NotificationSounds;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Private messages: {@code /msg}, {@code /reply} and {@code /socialspy}.
 */
public final class PrivateMessageModule implements GigaModule, Listener {

    private final Plugin plugin;
    private final Integrations integrations;
    private final Protection protection;
    private final ChatLock lock;
    private final NotificationSounds sounds;
    private final Messenger messenger;
    private final CommandBinding messageCommand;
    private final CommandBinding replyCommand;
    private final CommandBinding socialSpyCommand;
    private final CommandBinding toggleCommand;
    private final FlagToggleCommand toggleExecutor;
    private final MessageCommand messageExecutor;
    private final ReplyCommand replyExecutor;
    private final SocialSpyCommand socialSpyExecutor;
    private volatile PrivateMessageSettings settings;
    private boolean listening;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public PrivateMessageModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.integrations = plugin.integrations();
        this.protection = plugin.protection();
        this.lock = plugin.chatLock();
        this.sounds = plugin.sounds();
        this.messenger = new Messenger(this, plugin);
        this.messageCommand = new CommandBinding(plugin);
        this.replyCommand = new CommandBinding(plugin);
        this.socialSpyCommand = new CommandBinding(plugin);
        this.messageExecutor = new MessageCommand(this, this.messenger, plugin.visibility());
        this.replyExecutor = new ReplyCommand(this, this.messenger);
        this.socialSpyExecutor = new SocialSpyCommand(this, plugin.players());
        this.toggleCommand = new CommandBinding(plugin);
        this.toggleExecutor = new FlagToggleCommand("gigachat.command.pmtoggle", PlayerFlag.HIDE_PRIVATE_MESSAGES,
                plugin.players());
        this.addPlaceholders(plugin.placeholders(), plugin.players());
    }

    /**
     * Adds {@code pm_hidden}, whether a player turned private messages off, {@code socialspy},
     * whether they read others' private messages, {@code reply_target}, whom {@code /reply}
     * writes to, {@code reply_target_online}, whether a reply reaches them now, and
     * {@code cooldown_pm}, the time left before the player may send a private message again.
     */
    private void addPlaceholders(PlaceholderRegistry placeholders, PlayerDataStore players) {
        placeholders.add(this, "pm_hidden", player -> players.get(player).has(PlayerFlag.HIDE_PRIVATE_MESSAGES));
        placeholders.add(this, "socialspy", player -> players.get(player).has(PlayerFlag.SOCIAL_SPY));
        placeholders.add(this, "reply_target", player -> {
            final UUID target = this.messenger.replyTarget(player);
            return target == null ? null : this.messenger.nameOf(target);
        });
        placeholders.add(this, "reply_target_online", player -> {
            final UUID target = this.messenger.replyTarget(player);
            return target != null && this.messenger.reachable(player, target) != null;
        });
        placeholders.add(this, "cooldown_pm", player -> this.settings.checks().cooldown(player));
    }

    /**
     * Returns the settings in use. Read them once per message or command: a reload swaps them.
     *
     * @return the current settings
     */
    @NotNull PrivateMessageSettings settings() {
        return this.settings;
    }

    @Override
    public @NotNull String id() {
        return "private-messages";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final PrivateMessageSettings loaded = PrivateMessageSettings.load(this.plugin, configs, this.integrations,
                this.protection, this.lock);
        return () -> {
            this.settings = loaded;
            this.sounds.serverSound(PlayerSetting.PRIVATE_MESSAGE_SOUND, loaded.sound());
            this.toggleExecutor.messages(loaded.toggleMessages());
            this.messageCommand.bind(loaded.messageCommand(), this.messageExecutor);
            this.replyCommand.bind(loaded.replyCommand(), this.replyExecutor);
            this.socialSpyCommand.bind(loaded.socialSpyCommand(), configs.commandCooldown().guard(this.socialSpyExecutor));
            this.toggleCommand.bind(loaded.toggleCommand(), configs.commandCooldown().guard(this.toggleExecutor));
            if (!this.listening) {
                Bukkit.getPluginManager().registerEvents(this, this.plugin);
                this.listening = true;
            }
        };
    }

    @Override
    public void disable() {
        this.sounds.serverSound(PlayerSetting.PRIVATE_MESSAGE_SOUND, null);
        this.messageCommand.unbind();
        this.replyCommand.unbind();
        this.socialSpyCommand.unbind();
        this.toggleCommand.unbind();
        HandlerList.unregisterAll(this);
        this.listening = false;
    }

    @EventHandler
    private void onQuit(PlayerQuitEvent event) {
        this.messenger.forget(event.getPlayer().getUniqueId());
    }
}
