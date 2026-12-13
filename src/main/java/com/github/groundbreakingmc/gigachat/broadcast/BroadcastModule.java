package com.github.groundbreakingmc.gigachat.broadcast;

import com.github.groundbreakingmc.gigachat.common.schedule.AnnouncementTimes;
import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.chat.deletion.MessageDeletion;
import com.github.groundbreakingmc.gigachat.common.check.ChatLock;
import com.github.groundbreakingmc.gigachat.common.check.CheckChain;
import com.github.groundbreakingmc.gigachat.common.check.CooldownCheck;
import com.github.groundbreakingmc.gigachat.common.check.MessageCheck;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.delivery.MessageDelivery;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.groundbreakingmc.gigachat.common.format.FormatSelector;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.player.NotificationSounds;
import com.github.groundbreakingmc.gigachat.common.player.MessageStyles;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import com.github.groundbreakingmc.gigachat.common.network.NetworkMessage;
import com.github.groundbreakingmc.gigachat.common.network.NetworkService;
import com.github.groundbreakingmc.gigachat.common.network.RemoteSender;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gigachat.common.text.MessageBody;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gigachat.common.text.Template;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.utils.sound.Sounds;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * {@code /broadcast <message>}: a message to everyone on the server in a format of its own.
 * Moderators can delete it like a chat message, while deletion is on.
 */
public final class BroadcastModule implements GigaModule, Listener, TabExecutor {

    private static final String PERMISSION = "gigachat.command.broadcast";
    /** The module's id, the section of its messages in {@code messages.yml} and the end of its cooldown bypass permission. */
    private static final String SECTION = "broadcast";
    private static final String FILE = "broadcast.yml";
    private static final double VERSION = 1.0;

    private final Plugin plugin;
    private final Integrations integrations;
    private final NetworkService network;
    private final ChatLock lock;
    private final FormatChoice formats;
    private final NotificationSounds sounds;
    private final MessageStyles styles;
    private final MessageDeletion deletion;
    private final AnnouncementTimes times;
    private final CommandBinding command;
    private @Nullable Runnable networkSubscription;
    private volatile Settings settings;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public BroadcastModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.integrations = plugin.integrations();
        this.network = plugin.network();
        this.formats = plugin.formatChoice();
        this.sounds = plugin.sounds();
        this.styles = plugin.styles();
        this.lock = plugin.chatLock();
        this.deletion = plugin.deletion();
        this.times = plugin.announcementTimes();
        this.command = new CommandBinding(plugin);
    }

    @Override
    public @NotNull String id() {
        return SECTION;
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Settings loaded = Settings.load(configs, this.integrations, this.plugin, this.lock);
        return () -> {
            this.settings = loaded;
            this.sounds.serverSound(PlayerSetting.BROADCAST_SOUND, loaded.sound());
            this.command.bind(loaded.command(), this);
            if (this.networkSubscription != null) return;
            Bukkit.getPluginManager().registerEvents(this, this.plugin);
            this.networkSubscription = this.network.subscribe(message -> {
                if (message instanceof NetworkMessage.Broadcast broadcast && this.settings.network()) {
                    this.receive(broadcast);
                }
            });
        };
    }

    private void receive(NetworkMessage.Broadcast broadcast) {
        final RemoteSender remote = broadcast.sender();
        final Map<String, Component> values = remote != null ? remote.values() : Placeholders.nameValues(broadcast.consoleName());
        this.show(new Broadcast(null, values, true, broadcast.text(), this.settings.body().render(broadcast.text(),
                remote == null ? code -> true : MessageBody.ColorAccess.of(remote.colors()),
                remote == null || remote.links(), List.of()), remote == null ? "" : remote.style(), null), broadcast.uuid());
    }

    @Override
    public void disable() {
        if (this.networkSubscription != null) this.networkSubscription.run();
        this.networkSubscription = null;
        this.sounds.serverSound(PlayerSetting.BROADCAST_SOUND, null);
        this.command.unbind();
        HandlerList.unregisterAll(this);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final Settings settings = this.settings;
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(settings.common().noPermission());
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(settings.usage().render(label));
            return true;
        }

        String text = String.join(" ", args);
        final Player player = sender instanceof Player p ? p : null;
        if (player != null) {
            text = settings.checks().run(player, text);
            if (text == null) return true;
            if (MessageBody.isEmpty(text, MessageBody.colorsOf(player))) {
                sender.sendMessage(settings.common().emptyMessage());
                return true;
            }
        }

        // The console may use every color and link; a player, those their permissions allow.
        final String style = player == null ? "" : this.styles.of(player);
        final Component consoleName = player == null ? Placeholders.legacyColors(sender.getName()) : null;
        final Broadcast broadcast = new Broadcast(player, consoleName == null ? null : Placeholders.nameValues(consoleName),
                false, text, settings.body().render(text,
                player == null ? code -> true : MessageBody.colorsOf(player),
                player == null || MessageBody.mayLink(player), List.of()), style, null);
        final UUID uuid = UUID.randomUUID();
        this.show(broadcast, uuid);
        if (settings.network() && this.network.enabled()) {
            final RemoteSender remote = player == null ? null : new RemoteSender(player.getUniqueId(), player.getName(),
                    settings.placeholders().snapshot(senderKeys(settings), broadcast),
                    MessageBody.allowedCodes(player), MessageBody.mayLink(player), broadcast.style());
            this.network.publish(new NetworkMessage.Broadcast(uuid, remote,
                    consoleName == null ? Component.empty() : consoleName, text));
        }
        return true;
    }

    private static Set<String> senderKeys(Settings settings) {
        final Set<String> keys = new HashSet<>(settings.format().senderKeys());
        keys.addAll(settings.networkFormat().senderKeys());
        return keys;
    }

    /**
     * Shows a broadcast to everyone on this server, each in the format they chose, with the delete
     * button in place of {@code {del}} for moderators.
     *
     * @param uuid the broadcast's id across the network, by which other servers delete it
     */
    private void show(Broadcast broadcast, UUID uuid) {
        final Settings settings = this.settings;
        this.times.sent(System.currentTimeMillis());
        final int id = this.deletion.nextId();
        this.deletion.remember(id, uuid);
        final Map<Template<Broadcast>, Component> rendered = new IdentityHashMap<>(4);
        // By format name: formats that share a template may still have delete buttons of their own.
        final Map<String, Component> withButton = new HashMap<>(2);
        try (final MessageDelivery.Batch batch = settings.delivery().batch()) {
            for (final Player recipient : Bukkit.getOnlinePlayers()) {
                final String formatName = this.formats.of(recipient);
                final Template<Broadcast> format = this.template(settings, broadcast, formatName);
                final Component content = rendered.computeIfAbsent(format, template -> template.text().render(broadcast));
                final Component shown = !this.deletion.showsButton(recipient) ? content
                        : withButton.computeIfAbsent(formatName, name -> format.text().render(
                        broadcast.withDeleteButton(this.deletion.button(name, id))));
                batch.send(recipient, shown);
                this.deletion.record(recipient, id, shown, content);
                this.sounds.play(recipient, PlayerSetting.BROADCAST_SOUND);
            }
        }
        Bukkit.getConsoleSender().sendMessage(this.template(settings, broadcast, null).text().render(broadcast));
    }

    /** A broadcast from another server has one shared look, unless personal formats are allowed for it. */
    private Template<Broadcast> template(Settings settings, Broadcast broadcast, @Nullable String viewerFormat) {
        if (!broadcast.network()) return settings.format().get(viewerFormat);
        return settings.networkFormat().get(settings.personalNetworkFormats() ? viewerFormat : null);
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return List.of();
    }

    @EventHandler
    private void onQuit(PlayerQuitEvent event) {
        this.settings.checks().forget(event.getPlayer().getUniqueId());
    }

    /**
     * A broadcast: the render context of its format.
     *
     * @param sender  the player who sent it on this server, or {@code null}
     * @param values  the {@code sender:} values of a sender who is not a player here: a player on
     *                another server, or any other sender with only its name; {@code null} for a
     *                player here
     * @param network whether it came from another server
     * @param text    the message
     * @param body         the text with colors and links, or {@code null} when it is plain text
     * @param style        the sender's message style for {@code {color}}, empty for none
     * @param deleteButton shown in place of {@code {del}}, or {@code null} for those who may not delete
     */
    record Broadcast(@Nullable Player sender, @Nullable Map<String, Component> values, boolean network, String text,
                     @Nullable Component body, String style, @Nullable Component deleteButton) {

        /** The same broadcast with a delete button, for a moderator. */
        Broadcast withDeleteButton(Component button) {
            return new Broadcast(this.sender, this.values, this.network, this.text, this.body, this.style, button);
        }
    }

    private record Settings(List<String> command, FormatSelector<Broadcast> format,
                            FormatSelector<Broadcast> networkFormat, boolean personalNetworkFormats, MessageBody body,
                            Placeholders<Broadcast> placeholders, boolean network, @Nullable Sound sound,
                            CheckChain checks, Text<String> usage, CommonMessages common, MessageDelivery delivery) {

        static Settings load(SharedConfigs configs, Integrations integrations, Plugin plugin, ChatLock lock) {
            final Config config = configs.files().get(FILE, VERSION);
            final Texts texts = configs.messageTexts();
            final Placeholders<Broadcast> placeholders = Placeholders.<Broadcast>builder(integrations,
                            configs.config().boolOr("minimessage-prefixes", false))
                    .sender(Broadcast::sender, Broadcast::values)
                    .own("color", (broadcast, value) -> value.text(broadcast.style()))
                    .own("message", (broadcast, value) -> {
                        if (broadcast.body() == null) value.text(broadcast.text());
                        else value.component(broadcast.body());
                    })
                    .own("del", (broadcast, value) -> value.component(broadcast.deleteButton() != null
                            ? broadcast.deleteButton()
                            : Component.empty()))
                    .build();

            final List<MessageCheck> checks = new ArrayList<>();
            checks.add(lock.check());
            final long cooldown = config.durationOr("cooldown", Duration.ZERO).toMillis();
            if (cooldown > 0) {
                checks.add(new CooldownCheck(cooldown, "gigachat.bypass.cooldown." + SECTION, configs.common().cooldown(), configs.memory()));
            }
            checks.addAll(configs.filters().select(config, "filters"));

            return new Settings(
                    config.strListOr("command", List.of("broadcast")),
                    configs.formats().select("broadcast", placeholders, plugin.getLogger()),
                    configs.formats().select(List.of("broadcast-network", "broadcast"), placeholders, plugin.getLogger()),
                    configs.config().boolOr("network.personal-formats", false),
                    configs.body(),
                    placeholders,
                    config.boolOr("network", true),
                    Sounds.read(config, "sound"),
                    new CheckChain(checks),
                    texts.text(SECTION + ".usage", Texts.single("command")),
                    configs.common(),
                    configs.delivery()
            );
        }
    }
}
