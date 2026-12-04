package com.github.groundbreakingmc.gigachat.privatemessage;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.groundbreakingmc.gigachat.common.log.MessageLog;
import com.github.groundbreakingmc.gigachat.common.text.MessageBody;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gigachat.common.text.Template;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.MessageStyles;
import com.github.groundbreakingmc.gigachat.common.player.NotificationSounds;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends private messages and remembers whom each player last talked to, for replies. The console
 * may write to players, and players may reply to it.
 */
final class Messenger {

    static final String SOCIAL_SPY_PERMISSION = "gigachat.command.socialspy";
    private static final String BYPASS_IGNORE_PERMISSION = "gigachat.bypass.ignore";
    private static final String BYPASS_TOGGLE_PERMISSION = "gigachat.bypass.pmtoggle";
    /** Keeps the private messages a player sends out of social spy. */
    private static final String HIDE_SENT_PERMISSION = "gigachat.socialspy.hide-sent";
    /** Keeps the private messages a player receives out of social spy. */
    private static final String HIDE_RECEIVED_PERMISSION = "gigachat.socialspy.hide-received";
    /** Stands for the console in {@link #replyTargets}. */
    private static final UUID CONSOLE_ID = new UUID(0L, 0L);

    private final PrivateMessageModule module;
    private final PlayerDataStore players;
    private final MessageStyles styles;
    private final MessageLog log;
    private final FormatChoice formats;
    private final NotificationSounds sounds;
    private final Visibility visibility;
    /** Whom each player, and the console, last sent a message to or received one from. */
    private final Map<UUID, UUID> replyTargets = new ConcurrentHashMap<>();

    Messenger(PrivateMessageModule module, GigaChat plugin) {
        this.module = module;
        this.players = plugin.players();
        this.styles = plugin.styles();
        this.log = plugin.messageLog();
        this.formats = plugin.formatChoice();
        this.sounds = plugin.sounds();
        this.visibility = plugin.visibility();
    }

    /**
     * Sends a message between two players, or between a player and the console. A player's
     * message goes through the checks and reaches another player only if they do not ignore the
     * sender and accept private messages. The console is not checked and may use every color and
     * link, as in broadcasts.
     *
     * @param sender the player or the console who writes
     * @param target the player or the console it is for
     * @param text   the message as typed
     */
    void send(@NotNull CommandSender sender, @NotNull CommandSender target, @NotNull String text) {
        final PrivateMessageSettings settings = this.module.settings();
        if (sender == target) {
            sender.sendMessage(settings.messages().self());
            return;
        }
        final Player player = sender instanceof Player found ? found : null;
        final Player recipient = target instanceof Player found ? found : null;
        if (player != null && recipient != null && !this.accepts(settings, player, recipient)) return;

        final String checked = player == null ? text : settings.checks().run(player, text);
        if (checked == null) return;
        final MessageBody.ColorAccess colors = player == null ? code -> true : MessageBody.colorsOf(player);
        if (MessageBody.isEmpty(checked, colors)) {
            sender.sendMessage(settings.common().emptyMessage());
            return;
        }

        final Map<String, Component> console = player != null && recipient != null ? null
                : Placeholders.nameValues(Placeholders.legacyColors((player == null ? sender : target).getName()));
        final PrivateMessage message = new PrivateMessage(player, recipient, console, checked,
                settings.body().render(checked, colors, player == null || MessageBody.mayLink(player), List.of()),
                player == null ? "" : this.styles.of(player));
        final PrivateMessageSettings.Formats formats = settings.formats();
        // Each side sees the message in the format they chose; the console sees the default one.
        sender.sendMessage(formats.sent().get(this.formats.of(player)).text().render(message));
        target.sendMessage(formats.received().get(this.formats.of(recipient)).text().render(message));
        if (recipient != null) this.sounds.play(recipient, PlayerSetting.PRIVATE_MESSAGE_SOUND, settings.sound());

        this.notifySpies(message, settings);
        // A message from or to the console is already in the console.
        if (settings.consoleLog() && console == null) {
            Bukkit.getConsoleSender().sendMessage(formats.console().fallback().text().render(message));
        }
        if (settings.fileLog()) this.log.write("pm", sender.getName() + " -> " + target.getName() + ": " + checked);

        this.replyTargets.put(idOf(sender), idOf(target));
        this.replyTargets.put(idOf(target), idOf(sender));
    }

    /** Tells whether the target takes messages from the sender; if not, tells the sender why. */
    private boolean accepts(PrivateMessageSettings settings, Player sender, Player target) {
        if (this.players.get(sender).privateIgnores().contains(target.getUniqueId())) {
            sender.sendMessage(settings.messages().ignoringTarget().render(target.getName()));
            return false;
        }
        if (this.players.get(target).privateIgnores().contains(sender.getUniqueId())
                && !sender.hasPermission(BYPASS_IGNORE_PERMISSION)) {
            sender.sendMessage(settings.messages().ignoredByTarget());
            return false;
        }
        if (this.players.get(target).has(PlayerFlag.HIDE_PRIVATE_MESSAGES) && !sender.hasPermission(BYPASS_TOGGLE_PERMISSION)) {
            sender.sendMessage(settings.messages().targetDisabled());
            return false;
        }
        return true;
    }

    /**
     * Replies to whom the sender last talked to. A player replies to a player they can see, as
     * {@code /msg} needs, or to the console after it wrote to them: players cannot write to the
     * console first.
     *
     * @param sender the player or the console who replies
     * @param text   the message as typed
     */
    void reply(@NotNull CommandSender sender, @NotNull String text) {
        final PrivateMessageSettings.Messages messages = this.module.settings().messages();
        final UUID targetId = this.replyTargets.get(idOf(sender));
        if (targetId == null) {
            sender.sendMessage(messages.noReplyTarget());
            return;
        }
        final CommandSender target = this.reachable(sender, targetId);
        if (target == null) {
            sender.sendMessage(messages.replyTargetOffline());
            return;
        }
        this.send(sender, target, text);
    }

    /**
     * Returns whom a player last talked to.
     *
     * @param player the player
     * @return the other side's id, or {@code null} if the player talked to no one since joining
     */
    @Nullable UUID replyTarget(@NotNull Player player) {
        return this.replyTargets.get(player.getUniqueId());
    }

    /**
     * Returns the name of a side of {@link #replyTarget}.
     *
     * @param targetId the side's id
     * @return the player's name, online or not, or the console's; {@code null} for a player the server never saw
     */
    @Nullable String nameOf(@NotNull UUID targetId) {
        return targetId.equals(CONSOLE_ID) ? Bukkit.getConsoleSender().getName() : Bukkit.getOfflinePlayer(targetId).getName();
    }

    /**
     * Finds a side of {@link #replyTarget} that a reply of the sender reaches now: the console,
     * or a player online whom the sender can see.
     *
     * @param sender   who replies
     * @param targetId the side's id
     * @return the side, or {@code null} if a reply would not reach it
     */
    @Nullable CommandSender reachable(@NotNull CommandSender sender, @NotNull UUID targetId) {
        final CommandSender target = targetId.equals(CONSOLE_ID) ? Bukkit.getConsoleSender() : Bukkit.getPlayer(targetId);
        if (sender instanceof Player player && target instanceof Player found && !this.visibility.canSee(player, found)) {
            return null;
        }
        return target;
    }

    /** The key of a side in {@link #replyTargets}: a player's id, or {@link #CONSOLE_ID}. */
    private static UUID idOf(CommandSender side) {
        return side instanceof Player player ? player.getUniqueId() : CONSOLE_ID;
    }

    /** Forgets whom a player who left talked to. Others keep their target and learn it left on reply. */
    void forget(@NotNull UUID playerId) {
        this.replyTargets.remove(playerId);
        this.module.settings().checks().forget(playerId);
    }

    /**
     * Shows the message to social spies who are not part of it. Players with a hide permission
     * keep what they send or receive out of it; messages of the console follow the settings.
     */
    private void notifySpies(PrivateMessage message, PrivateMessageSettings settings) {
        if (message.console() != null && !settings.consoleSpy()) return;
        if (message.sender() != null && message.sender().hasPermission(HIDE_SENT_PERMISSION)) return;
        if (message.target() != null && message.target().hasPermission(HIDE_RECEIVED_PERMISSION)) return;

        // Spies who chose the same format share one render.
        final Map<Template<PrivateMessage>, Component> rendered = new IdentityHashMap<>(2);
        for (final Player spy : Bukkit.getOnlinePlayers()) {
            if (spy == message.sender() || spy == message.target()) continue;
            if (!this.players.get(spy).has(PlayerFlag.SOCIAL_SPY) || !spy.hasPermission(SOCIAL_SPY_PERMISSION)) continue;
            final Template<PrivateMessage> format = settings.formats().spy().get(this.formats.of(spy));
            spy.sendMessage(rendered.computeIfAbsent(format, template -> template.text().render(message)));
        }
    }
}
