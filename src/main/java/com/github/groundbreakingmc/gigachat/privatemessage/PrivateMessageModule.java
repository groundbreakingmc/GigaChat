package com.github.groundbreakingmc.gigachat.privatemessage;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.check.ChatLock;
import com.github.groundbreakingmc.gigachat.common.check.Protection;
import com.github.groundbreakingmc.gigachat.common.command.FlagToggleCommand;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Private messages: {@code /msg}, {@code /reply} and {@code /socialspy}.
 */
public final class PrivateMessageModule implements GigaModule, Listener {

    private final Plugin plugin;
    private final Integrations integrations;
    private final Protection protection;
    private final ChatLock lock;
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
