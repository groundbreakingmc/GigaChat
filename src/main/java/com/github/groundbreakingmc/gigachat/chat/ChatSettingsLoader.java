package com.github.groundbreakingmc.gigachat.chat;

import com.github.groundbreakingmc.gigachat.GigaChat;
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
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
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
import com.github.groundbreakingmc.mylib.config.exception.ConfigException;
import com.github.groundbreakingmc.mylib.utils.sound.Sounds;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * Reads {@code chat.yml}, {@code mentions.yml}, {@code deletion.yml} and every file in
 * {@code channels/}. Missing channel files are created from the jar.
 */
final class ChatSettingsLoader {

    /** The chat module's settings file. */
    static final String FILE = "chat.yml";
    /** The settings of mentions, switched on or off as {@code mentions} in {@code config.yml}. */
    static final String MENTIONS_FILE = "mentions.yml";
    /** The settings of message deletion, switched on or off as {@code deletion} in {@code config.yml}. */
    private static final String DELETION_FILE = "deletion.yml";
    static final double VERSION = 1.0;
    private static final String CHANNELS_FOLDER = "channels";
    private static final List<String> DEFAULT_CHANNELS = List.of("local.yml", "global.yml");
    /** MONITOR is where messages are delivered; checks there would run after other plugins could react. */
    private static final List<String> PRIORITIES = List.of("lowest", "low", "normal", "high", "highest");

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
        final Config mentionsConfig = configs.files().get(MENTIONS_FILE, VERSION);
        final Config deletionConfig = configs.files().get(DELETION_FILE, VERSION);
        final Mentions mentions = configs.config().boolOr("modules.mentions", true)
                ? new Mentions(mentionLook(mentionsConfig), this.visibility, mentionsConfig.boolOr("require-at", true))
                : null;
        final AfterSendAction mentionNotice = mentions == null ? null : new MentionNotice(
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
                mentions == null ? null : Sounds.read(mentionsConfig, "sound"),
                placeholders,
                configs.body(),
                this.deletion(configs, deletionConfig),
                deletionConfig.strListOr("command", List.of("deletemessage")),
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
                configs.config().boolOr("modules.autoreplies", true)
                        ? AutoReplies.load(configs.files(), this.plugin.getLogger(), this.integrations,
                                configs.config().boolOr("placeholders.minimessage-prefixes", false))
                        : AutoReplies.NONE,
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
        if (!configs.config().boolOr("modules.deletion", true)) return null;
        final String rawColor = config.strOr("deleted-color", "#a87b7b");
        final TextColor color = TextColor.fromHexString(rawColor);
        if (color == null) {
            throw config.error("deleted-color","must be a color like #a87b7b, got '" + rawColor + "'");
        }
        final List<String> command = config.strListOr("command", List.of("deletemessage"));
        if (command.isEmpty() || command.get(0).isBlank()) {
            throw config.error("command","must name the command the delete button runs");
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
        return EventPriority.valueOf(config.choiceOr("listener-priority", "high", PRIORITIES).toUpperCase(Locale.ROOT));
    }

    private List<Channel> loadChannels(ChatMessages messages, SharedConfigs configs, Placeholders<ChatView> placeholders,
                                       @Nullable AfterSendAction mentionNotice) {
        final Map<String, Config> files = configs.files().folder(CHANNELS_FOLDER, DEFAULT_CHANNELS);
        if (files.isEmpty()) {
            throw new ConfigException(CHANNELS_FOLDER, "has no channel files");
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
        final Texts texts = new Texts(config);

        final List<MessageCheck> checks = new ArrayList<>();
        checks.add(this.protection.check());
        final long cooldown = config.durationOr("cooldown", Duration.ZERO).toMillis();
        if (cooldown > 0) {
            checks.add(new CooldownCheck(cooldown, "gigachat.bypass.cooldown." + id, configs.common().cooldown(), configs.memory()));
        }
        checks.addAll(configs.filters().select(config, "filters"));
        if (config.boolOr("emoji", true)) checks.add(configs.emojis().check());

        final List<AfterSendAction> afterSend = new ArrayList<>();
        if (mentionNotice != null) afterSend.add(mentionNotice);
        if (configs.config().boolOr("logs.chat", true)) afterSend.add(new LogAction(this.log));
        if (config.boolOr("no-one-heard.enable", true)) {
            afterSend.add(new NoOneHeardAction(
                    messages.noOneHeard(),
                    config.boolOr("no-one-heard.ignore-hidden", true),
                    config.boolOr("no-one-heard.ignore-spectators", true),
                    this.visibility
            ));
        }

        return new Channel(
                id,
                texts.component("display-name"),
                texts.component(config.strOr("prefix", null) == null ? "display-name" : "prefix"),
                this.symbol(config),
                configs.formats().select(keys(config.strOr("format", "chat"), "chat"), placeholders, this.plugin.getLogger()),
                configs.formats().select(keys(config.strOr("spy-format", "chat-spy"), "chat-spy"), placeholders,
                        this.plugin.getLogger()),
                configs.formats().select(keys(config.strOr("network-format", "chat-network"),
                        config.strOr("format", "chat"), "chat"), placeholders, this.plugin.getLogger()),
                configs.config().boolOr("network.personal-formats", false),
                config.boolOr("restricted", false) ? "gigachat.channel." + id : null,
                this.recipients(config),
                this.network(config),
                new CheckChain(checks),
                afterSend,
                MessageStyles.loadGroups(config, "group-styles")
        );
    }

    /** A mention as shown, such as {@code @name}, in the style of {@code color} in {@code mentions.yml}. */
    private static Text<String> mentionLook(Config config) {
        final String typed = config.strOr("color", "yellow");
        final String style = MessageStyles.parse(typed);
        if (style == null) throw config.error("color", "'" + typed + "' is not a style");
        return Text.of("[{name}](style:\"" + style + "\")", Texts.single("name"));
    }

    private char symbol(Config config) {
        final String symbol = config.strOr("symbol", "");
        if (symbol.isEmpty()) return Channel.NO_SYMBOL;
        if (symbol.length() != 1 || Character.isWhitespace(symbol.charAt(0))) {
            throw config.error("symbol","must be one character or empty, got '" + symbol + "'");
        }
        return symbol.charAt(0);
    }

    /** The keys to look for in each format, in order, each once. */
    private static List<String> keys(String... keys) {
        return Arrays.stream(keys).distinct().toList();
    }

    /** Whether the channel reaches every server; only while the network runs. */
    private boolean network(Config config) {
        if (!this.range(config).equalsIgnoreCase("network")) return false;
        if (!this.network.enabled()) {
            throw config.error("range", "is network, but the network is off: set network.enable "
                    + "in config.yml and restart the server, or use server");
        }
        return true;
    }

    /** A radius is a number in YAML, the other ranges are words. */
    private String range(Config config) {
        return config.strOr("range", String.valueOf(config.intOr("range", 0)));
    }

    private RecipientSelector recipients(Config config) {
        final String range = this.range(config);
        try {
            return RecipientSelector.parse(range);
        } catch (IllegalArgumentException e) {
            throw config.error("range", e.getMessage());
        }
    }
}
