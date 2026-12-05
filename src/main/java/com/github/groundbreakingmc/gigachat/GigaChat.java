package com.github.groundbreakingmc.gigachat;

import com.github.groundbreakingmc.gigachat.common.schedule.AnnouncementTimes;
import com.github.groundbreakingmc.gigachat.admin.AdminModule;
import com.github.groundbreakingmc.gigachat.announcement.AnnouncementModule;
import com.github.groundbreakingmc.gigachat.broadcast.BroadcastModule;
import com.github.groundbreakingmc.gigachat.chat.ChatModule;
import com.github.groundbreakingmc.gigachat.chat.deletion.DeletionModule;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.chatgame.ChatGameModule;
import com.github.groundbreakingmc.gigachat.color.ColorModule;
import com.github.groundbreakingmc.gigachat.common.check.ChatLock;
import com.github.groundbreakingmc.gigachat.common.check.Protection;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.filter.FilterLoader;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.groundbreakingmc.gigachat.format.FormatModule;
import com.github.groundbreakingmc.gigachat.common.log.MessageLog;
import com.github.groundbreakingmc.gigachat.common.network.NetworkService;
import com.github.groundbreakingmc.gigachat.common.module.ModuleManager;
import com.github.groundbreakingmc.gigachat.common.player.MessageStyles;
import com.github.groundbreakingmc.gigachat.common.player.NotificationSounds;
import com.github.groundbreakingmc.gigachat.emoji.EmojiModule;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerStorage;
import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import com.github.groundbreakingmc.gigachat.common.stats.SetupCharts;
import com.github.groundbreakingmc.gigachat.common.storage.SqlPlayerStorage;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gigachat.ignore.IgnoreModule;
import com.github.groundbreakingmc.gigachat.placeholder.PlaceholderModule;
import com.github.groundbreakingmc.gigachat.privatemessage.PrivateMessageModule;
import com.github.groundbreakingmc.gigachat.protection.ProtectionModule;
import com.github.groundbreakingmc.gigachat.sound.SoundModule;
import com.github.groundbreakingmc.mylib.config.exception.ConfigException;
import com.github.groundbreakingmc.mylib.scheduler.PluginScheduler;
import com.github.groundbreakingmc.mylib.server.ServerInfo;
import com.github.groundbreakingmc.mylib.updateschecker.UpdatesChecker;
import org.bstats.bukkit.Metrics;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.sql.SQLException;
import java.util.List;
import java.util.logging.Level;

/**
 * GigaChat plugin entry point: starts storage and the shared services, then the modules.
 *
 * <p>Runs on Paper, its forks and Folia. Platform-specific behaviour is chosen once at
 * startup, so the chat path itself never checks which server it runs on.
 */
public final class GigaChat extends JavaPlugin {

    /** https://bstats.org/plugin/bukkit/GigaChat/23871 */
    private static final int BSTATS_ID = 23871;
    /** The first line is {@code version->jar URL}, the rest is the changelog. */
    private static final String UPDATE_FEED = "https://raw.githubusercontent.com/groundbreakingmc/GigaChat/main/update.txt";

    private FilterLoader filters;
    private PlayerStorage storage;
    private PlayerDataStore players;
    private ModuleManager modules;
    private MessageLog log;
    private NetworkService network;
    private Metrics metrics;
    private PluginScheduler scheduler;
    private Integrations integrations;
    private UpdatesChecker updates;
    private Visibility visibility;
    private FormatChoice formatChoice;
    private NotificationSounds sounds;
    private Protection protection;
    private MessageStyles styles;
    private ChatLock lock;
    private MessageDeletion deletion;
    private AnnouncementTimes announcementTimes;
    private PlaceholderRegistry placeholders;

    @Override
    public void onEnable() {
        // Chat handling is built on Paper's AsyncChatEvent and native Adventure, which Spigot lacks.
        if (!ServerInfo.isPaperOrFork()) {
            this.getLogger().severe("GigaChat requires Paper or one of its forks (Purpur, Folia, ...). Disabling.");
            this.getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.scheduler = PluginScheduler.of(this);
        this.filters = new FilterLoader(this, this.scheduler);
        // Storage and the network read config.yml before any module starts.
        final SharedConfigs configs = this.loadConfigs();
        if (configs == null) {
            this.disableOnStart();
            return;
        }

        this.filters.start();
        this.storage = this.connectStorage(configs);
        if (this.storage == null) {
            this.disableOnStart();
            return;
        }
        this.players = new PlayerDataStore(this.getLogger(), this.storage);
        this.players.start(this);

        this.log = new MessageLog(this.getLogger(), this.getDataFolder());
        this.network = this.startNetwork(configs);
        if (this.network == null) {
            this.disableOnStart();
            return;
        }
        this.integrations = Integrations.detect(this);
        final boolean autoDownload = configs.config().boolOr("updates.auto-download", false);
        this.updates = new UpdatesChecker(this, UPDATE_FEED, autoDownload ? "" : "/gigachat update");
        this.visibility = new Visibility();
        this.formatChoice = new FormatChoice(this.players);
        this.sounds = new NotificationSounds(this.players);
        this.protection = new Protection();
        this.styles = new MessageStyles(this.players);
        this.styles.start(this);
        this.lock = new ChatLock();
        this.deletion = new MessageDeletion();
        this.announcementTimes = new AnnouncementTimes();
        // Modules add their placeholders as they are created, before the manager exists.
        this.placeholders = new PlaceholderRegistry(module -> this.modules.isRunning(module));
        this.modules = new ModuleManager(this.getLogger(), List.of(
                new AdminModule(this),
                new PlaceholderModule(this),
                new ProtectionModule(this),
                new DeletionModule(this),
                new ChatModule(this),
                new PrivateMessageModule(this),
                new IgnoreModule(this),
                new AnnouncementModule(this),
                new BroadcastModule(this),
                new FormatModule(this),
                new SoundModule(this),
                new ColorModule(this),
                new EmojiModule(this),
                new ChatGameModule(this)
        ));
        if (!this.modules.reload(configs).isEmpty()) {
            this.disableOnStart();
            return;
        }
        this.metrics = new Metrics(this, BSTATS_ID);
        SetupCharts.add(this.metrics, configs, this.modules, this.network);
        if (configs.config().boolOr("updates.check", true)) this.updates.check(autoDownload);
    }

    /**
     * Returns the data of online players.
     *
     * @return the shared player data
     */
    public @NotNull PlayerDataStore players() {
        return this.players;
    }

    /**
     * Returns the server's scheduler, which also runs on Folia.
     *
     * @return the scheduler
     */
    public @NotNull PluginScheduler scheduler() {
        return this.scheduler;
    }

    /**
     * Returns where placeholders read prefixes and PlaceholderAPI values.
     *
     * @return the installed integrations
     */
    public @NotNull Integrations integrations() {
        return this.integrations;
    }

    /**
     * Returns the update checker.
     *
     * @return the checker shared with the startup check
     */
    public @NotNull UpdatesChecker updates() {
        return this.updates;
    }

    /**
     * Returns which players a player may see and find by name.
     *
     * @return the visibility rules
     */
    public @NotNull Visibility visibility() {
        return this.visibility;
    }

    /**
     * Returns where chat and private messages are logged.
     *
     * @return the message log
     */
    public @NotNull MessageLog messageLog() {
        return this.log;
    }

    /**
     * Returns the other servers of the network.
     *
     * @return the network, which does nothing while it is off
     */
    public @NotNull NetworkService network() {
        return this.network;
    }

    /**
     * Returns which format each player sees messages in.
     *
     * @return the format choice
     */
    public @NotNull FormatChoice formatChoice() {
        return this.formatChoice;
    }

    /**
     * Returns the notification sounds each player chose.
     *
     * @return the sounds
     */
    public @NotNull NotificationSounds sounds() {
        return this.sounds;
    }

    /**
     * Returns the protection against bots and brand-new players.
     *
     * @return the protection, which the protection module fills in
     */
    public @NotNull Protection protection() {
        return this.protection;
    }

    /**
     * Returns the look of each player's messages.
     *
     * @return the message styles
     */
    public @NotNull MessageStyles styles() {
        return this.styles;
    }

    /**
     * Returns the lock that closes the chat for everyone.
     *
     * @return the chat lock
     */
    public @NotNull ChatLock chatLock() {
        return this.lock;
    }

    /**
     * Returns the chat histories, which chat messages and broadcasts share.
     *
     * @return the message deletion
     */
    public @NotNull MessageDeletion deletion() {
        return this.deletion;
    }

    /**
     * Returns when announcements and broadcasts reach the chat, for other automatic messages.
     *
     * @return the announcement times
     */
    public @NotNull AnnouncementTimes announcementTimes() {
        return this.announcementTimes;
    }

    /**
     * Returns the placeholders of the PlaceholderAPI expansion, which modules add theirs to.
     *
     * @return the placeholders
     */
    public @NotNull PlaceholderRegistry placeholders() {
        return this.placeholders;
    }

    /**
     * Returns the modules, to tell which of them run.
     *
     * @return the module manager
     */
    public @NotNull ModuleManager modules() {
        return this.modules;
    }

    @Override
    public void onDisable() {
        if (this.metrics != null) this.metrics.shutdown();
        if (this.modules != null) this.modules.disableAll();
        if (this.network != null) this.network.stop();
        if (this.players != null) this.players.stop();
        if (this.log != null) this.log.close();
        if (this.storage != null) this.storage.close();
        if (this.filters != null) this.filters.stop();
    }

    /**
     * Reads every file again and applies it to the modules. If anything fails to load, nothing
     * changes and the errors are logged.
     *
     * @return what failed to load: {@code config} for the shared files, otherwise module ids; empty on success
     */
    public @NotNull List<String> reload() {
        final SharedConfigs configs = this.loadConfigs();
        if (configs == null) return List.of("config");
        return this.modules.reload(configs);
    }

    /** Reads the shared files; {@code null}, with the error logged, if they cannot be used. */
    private @Nullable SharedConfigs loadConfigs() {
        try {
            return SharedConfigs.load(this, this.filters);
        } catch (ConfigException e) {
            this.getLogger().severe("Could not load the shared files: " + e.getMessage());
        } catch (RuntimeException e) {
            this.getLogger().log(Level.SEVERE, "Could not load the shared files", e);
        }
        return null;
    }

    /** Joins the network if config.yml says so; {@code null} if its settings cannot be used. */
    private @Nullable NetworkService startNetwork(SharedConfigs configs) {
        try {
            return NetworkService.start(this, configs.config());
        } catch (ConfigException e) {
            this.getLogger().severe("Could not start the network: " + e.getMessage());
            return null;
        }
    }

    /**
     * Something did not load: nothing half-working is left running. Whatever started is stopped
     * by {@link #onDisable}, which the server calls when the plugin is disabled.
     */
    private void disableOnStart() {
        this.getLogger().severe("GigaChat did not start: fix the errors above and restart the server, or reload the plugin.");
        this.getServer().getPluginManager().disablePlugin(this);
    }

    /** Connects to the configured database; {@code null} if it cannot be reached. */
    private @Nullable PlayerStorage connectStorage(SharedConfigs configs) {
        try {
            return SqlPlayerStorage.connect(this.getLogger(), configs.config(), this.getDataFolder());
        } catch (ConfigException e) {
            this.getLogger().severe("Could not set up storage: " + e.getMessage());
        } catch (SQLException | RuntimeException e) {
            this.getLogger().log(Level.SEVERE, "Could not connect to the database", e);
        }
        return null;
    }
}
