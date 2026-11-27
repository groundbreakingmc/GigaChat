package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.config.Durations;
import com.github.groundbreakingmc.gigachat.chat.after.AfterSendAction;
import com.github.groundbreakingmc.gigachat.chat.after.LogAction;
import com.github.groundbreakingmc.gigachat.chat.after.NoOneHeardAction;
import com.github.groundbreakingmc.gigachat.chat.autoreply.AutoReplies;
import com.github.groundbreakingmc.gigachat.chat.channel.ChannelCommand;
import com.github.groundbreakingmc.gigachat.chat.clear.ClearCommand;
import com.github.groundbreakingmc.gigachat.chat.spy.SpyCommand;
import com.github.groundbreakingmc.gigachat.common.check.ChatLock;
import com.github.groundbreakingmc.gigachat.common.command.FlagToggleCommand;
import com.github.groundbreakingmc.gigachat.chat.channel.Channel;
import com.github.groundbreakingmc.gigachat.chat.channel.ChannelRegistry;
import com.github.groundbreakingmc.gigachat.common.check.CheckChain;
import com.github.groundbreakingmc.gigachat.common.check.CooldownCheck;
import com.github.groundbreakingmc.gigachat.common.check.MessageCheck;
import com.github.groundbreakingmc.gigachat.common.check.Protection;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.chat.delivery.AudienceDelivery;
import com.github.groundbreakingmc.gigachat.chat.delivery.MessageDelivery;
import com.github.groundbreakingmc.gigachat.chat.delivery.PacketDelivery;
import com.github.groundbreakingmc.gigachat.chat.mention.MentionNotice;
import com.github.groundbreakingmc.gigachat.chat.mention.Mentions;
import com.github.groundbreakingmc.gigachat.chat.recipient.RecipientSelector;
import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Sounds;
import com.github.groundbreakingmc.gigachat.common.player.NotificationSounds;
import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.groundbreakingmc.gigachat.common.player.MessageStyles;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.log.MessageLog;
import com.github.groundbreakingmc.gigachat.common.network.NetworkService;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.vanish.VisibleCheckerFactory;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * Reads {@code chat.yml} and every file in {@code channels/}. Missing channel files are created
 * from the jar.
 */
final class ChatSettingsLoader {

    /** The chat module's settings file. */
    static final String FILE = "chat.yml";
    static final double VERSION = 1.0;
    private static final String CHANNELS_FOLDER = "channels";
    private static final List<String> DEFAULT_CHANNELS = List.of("local.yml", "global.yml");

    private final Plugin plugin;
    private final Integrations integrations;
    private final Visibility visibility;
    private final NetworkService network;
    private final MessageLog log;
    private final FormatChoice formats;
    private final NotificationSounds sounds;
    private final Protection protection;
    private final PlayerDataStore players;

    ChatSettingsLoader(GigaChat plugin) {
        this.plugin = plugin;
        this.protection = plugin.protection();
        this.players = plugin.players();
        this.formats = plugin.formatChoice();
        this.sounds = plugin.sounds();
        this.integrations = plugin.integrations();
        this.visibility = plugin.visibility();
        this.log = plugin.messageLog();
        this.network = plugin.network();
    }

    /**
     * Loads the chat settings.
     *
     * @param configs the shared files
     * @param config  {@code chat.yml}
     * @throws ConfigException if a value cannot be used
     */
    ChatSettings load(SharedConfigs configs, Config config) {
        final ChatMessages messages = ChatMessages.load(configs);
        final Mentions mentions = config.boolOr("mentions.enable", true)
                ? new Mentions(mentionLook(config), this.visibility, config.boolOr("mentions.require-at", true))
                : null;
        final AfterSendAction mentionNotice = mentions == null ? null : new MentionNotice(
                Sounds.parse(FILE, "mentions.sound", config.strOr("mentions.sound", null)),
                configs.messages().strOr("chat.mention-action-bar", "").isEmpty()
                        ? null
                        : configs.messageTexts().text("chat.mention-action-bar", Texts.single("name")),
                this.sounds, this.players);
        final Placeholders<ChatView> placeholders = ChatView.placeholders(this.integrations,
                configs.config().boolOr("placeholders.minimessage-prefixes", false));
        final Texts texts = configs.messageTexts();
        return new ChatSettings(
                this.priority(config),
                new ChannelRegistry(this.loadChannels(messages, configs, placeholders, mentionNotice)),
                this.delivery(config),
                mentions,
                placeholders,
                configs.body(),
                this.deletion(configs, config),
                config.strListOr("deletion.command", List.of("deletemessage")),
                new ChatSettings.DeleteMessages(
                        texts.text("chat.delete-usage", Texts.single("command")),
                        texts.text("chat.deleted", key -> key.equals("players")
                                ? (count, value) -> value.number(count)
                                : null),
                        texts.component("chat.delete-not-found"),
                        texts.component("chat.deletion-disabled")
                ),
                texts.text("chat.no-channel-access", key -> key.equals("channel")
                        ? (channel, value) -> value.component(channel)
                        : null),
                AutoReplies.load(configs.files(), this.plugin.getLogger(), this.integrations,
                        configs.config().boolOr("placeholders.minimessage-prefixes", false)),
                configs.common().emptyMessage(),
                SpyCommand.Messages.load(configs),
                ClearCommand.Messages.load(configs),
                ChannelCommand.Messages.load(configs),
                ChatLock.Messages.load(configs),
                new FlagToggleCommand.Messages(texts.component("chat.hidden"), texts.component("chat.shown"),
                        configs.common()),
                new FlagToggleCommand.Messages(texts.component("chat.mentions-hidden"),
                        texts.component("chat.mentions-shown"), configs.common()),
                configs.common()
        );
    }

    private MessageDeletion.@Nullable Settings deletion(SharedConfigs configs, Config config) {
        if (!config.boolOr("deletion.enable", true)) return null;
        final String rawColor = config.strOr("deletion.deleted-color", "#a87b7b");
        final TextColor color = TextColor.fromHexString(rawColor);
        if (color == null) {
            throw new ConfigException(FILE, "deletion.deleted-color", "must be a color like #a87b7b, got '" + rawColor + "'");
        }
        final List<String> command = config.strListOr("deletion.command", List.of("deletemessage"));
        if (command.isEmpty() || command.get(0).isBlank()) {
            throw new ConfigException(FILE, "deletion.command", "must name the command the delete button runs");
        }
        return new MessageDeletion.Settings(
                configs.formats().deleteButtons(),
                command.get(0).trim().toLowerCase(Locale.ROOT),
                color,
                configs.messageTexts().text("chat.deleted-hover", Texts.single("name"))
        );
    }

    private MessageDelivery delivery(Config config) {
        final boolean packetEvents = this.plugin.getServer().getPluginManager().isPluginEnabled("packetevents");
        // PacketDelivery is only touched here, so its PacketEvents classes load only when installed.
        return packetEvents && config.boolOr("use-packetevents", true)
                ? new PacketDelivery(this.formats)
                : new AudienceDelivery(this.formats);
    }

    private EventPriority priority(Config config) {
        final String raw = config.strOr("listener-priority", "HIGH");
        try {
            final EventPriority priority = EventPriority.valueOf(raw.toUpperCase(Locale.ROOT));
            // MONITOR is where messages are delivered; checks there would run after other plugins could react.
            if (priority == EventPriority.MONITOR) throw new IllegalArgumentException();
            return priority;
        } catch (IllegalArgumentException e) {
            throw new ConfigException(FILE, "listener-priority",
                    "must be LOWEST, LOW, NORMAL, HIGH or HIGHEST, got '" + raw + "'");
        }
    }

    private List<Channel> loadChannels(ChatMessages messages, SharedConfigs configs, Placeholders<ChatView> placeholders,
                                       @Nullable AfterSendAction mentionNotice) {
        final Map<String, Config> files = configs.files().folder(CHANNELS_FOLDER, DEFAULT_CHANNELS);
        if (files.isEmpty()) {
            throw new ConfigException(CHANNELS_FOLDER, "", "has no channel files");
        }

        final List<Channel> channels = new ArrayList<>(files.size());
        for (final Map.Entry<String, Config> file : files.entrySet()) {
            channels.add(this.loadChannel(file.getKey(), file.getValue(), messages, configs, placeholders, mentionNotice));
        }
        return channels;
    }

    private Channel loadChannel(String name, Config config, ChatMessages messages, SharedConfigs configs,
                                Placeholders<ChatView> placeholders, @Nullable AfterSendAction mentionNotice) {
        // Ids are lowercase, so permissions and commands work whatever case the file name has.
        final String id = name.substring(0, name.length() - ".yml".length()).toLowerCase(Locale.ROOT);
        final String fileName = CHANNELS_FOLDER + '/' + name;
        final Texts texts = new Texts(fileName, config);

        final List<MessageCheck> checks = new ArrayList<>();
        checks.add(this.protection.check());
        final long cooldown = Durations.millis(config, fileName, "cooldown", "0");
        if (cooldown > 0) {
            checks.add(new CooldownCheck(cooldown, "gigachat.bypass.cooldown." + id, configs.common().cooldown(), configs.memory()));
        }
        checks.addAll(configs.filters().select(config.strListOr("filters", List.of()), fileName, "filters"));
        if (config.boolOr("emoji", true)) checks.add(configs.emojis().check());

        final List<AfterSendAction> afterSend = new ArrayList<>();
        if (mentionNotice != null) afterSend.add(mentionNotice);
        if (configs.config().boolOr("logs.chat", true)) afterSend.add(new LogAction(this.log));
        if (config.boolOr("no-one-heard.enable", true)) {
            afterSend.add(new NoOneHeardAction(
                    messages.noOneHeard(),
                    config.boolOr("no-one-heard.ignore-hidden", true),
                    config.boolOr("no-one-heard.ignore-spectators", true),
                    config.boolOr("no-one-heard.ignore-vanished", true) ? VisibleCheckerFactory.create() : null
            ));
        }

        return new Channel(
                id,
                texts.component("display-name"),
                texts.component(config.strOr("prefix", null) == null ? "display-name" : "prefix"),
                this.symbol(fileName, config),
                configs.formats().select(keys(config.strOr("format", "chat"), "chat"), placeholders, this.plugin.getLogger()),
                configs.formats().select(keys(config.strOr("spy-format", "chat-spy"), "chat-spy"), placeholders,
                        this.plugin.getLogger()),
                configs.formats().select(keys(config.strOr("network-format", "chat-network"),
                        config.strOr("format", "chat"), "chat"), placeholders, this.plugin.getLogger()),
                configs.config().boolOr("network.personal-formats", false),
                config.boolOr("restricted", false) ? "gigachat.channel." + id : null,
                this.recipients(fileName, config),
                this.network(fileName, config),
                new CheckChain(checks),
                afterSend,
                MessageStyles.loadGroups(config, fileName, "group-styles")
        );
    }

    /** A mention as shown, such as {@code @name}, in the style of {@code mentions.color}. */
    private static Text<String> mentionLook(Config config) {
        final String typed = config.strOr("mentions.color", "yellow");
        final String style = MessageStyles.parse(typed);
        if (style == null) throw new ConfigException(FILE, "mentions.color", "'" + typed + "' is not a style");
        return Text.of("[{name}](style:\"" + style + "\")", Texts.single("name"));
    }

    private char symbol(String fileName, Config config) {
        final String symbol = config.strOr("symbol", "");
        if (symbol.isEmpty()) return Channel.NO_SYMBOL;
        if (symbol.length() != 1 || Character.isWhitespace(symbol.charAt(0))) {
            throw new ConfigException(fileName, "symbol", "must be one character or empty, got '" + symbol + "'");
        }
        return symbol.charAt(0);
    }

    /** The keys to look for in each format, in order, each once. */
    private static List<String> keys(String... keys) {
        return Arrays.stream(keys).distinct().toList();
    }

    /** Whether the channel reaches every server; only while the network runs. */
    private boolean network(String fileName, Config config) {
        if (!this.range(config).equalsIgnoreCase("network")) return false;
        if (!this.network.enabled()) {
            throw new ConfigException(fileName, "range", "is network, but the network is off: set network.enable "
                    + "in config.yml and restart the server, or use server");
        }
        return true;
    }

    /** A radius is a number in YAML, the other ranges are words. */
    private String range(Config config) {
        return config.strOr("range", String.valueOf(config.intOr("range", 0)));
    }

    private RecipientSelector recipients(String fileName, Config config) {
        final String range = this.range(config);
        try {
            return RecipientSelector.parse(range);
        } catch (IllegalArgumentException e) {
            throw new ConfigException(fileName, "range", e.getMessage());
        }
    }
}
