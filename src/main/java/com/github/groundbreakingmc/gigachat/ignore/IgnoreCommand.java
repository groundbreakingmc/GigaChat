package com.github.groundbreakingmc.gigachat.ignore;

import com.github.groundbreakingmc.mylib.command.CommandUtils;
import com.github.groundbreakingmc.gigachat.common.player.IgnoreList;
import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * {@code /ignore chat <player>} and {@code /ignore private <player>} toggle ignoring a player;
 * {@code /ignore list} shows both lists.
 *
 * <p>Every subcommand is offered in tab completion even when the sender may not use it, and
 * using it then says why: an option that is visible and refused is clearer than one that is
 * silently missing.
 */
final class IgnoreCommand implements TabExecutor {

    private static final String PERMISSION = "gigachat.command.ignore.";
    private static final List<String> SUBCOMMANDS = List.of("chat", "private", "list");

    private final Plugin plugin;
    private final IgnoreModule module;
    private final PlayerDataStore players;
    private final Visibility visibility;

    IgnoreCommand(Plugin plugin, IgnoreModule module, PlayerDataStore players, Visibility visibility) {
        this.plugin = plugin;
        this.module = module;
        this.players = players;
        this.visibility = visibility;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final IgnoreSettings settings = this.module.settings();
        final IgnoreSettings.Messages messages = settings.messages();
        if (!(sender instanceof Player player)) {
            sender.sendMessage(settings.common().playerOnly());
            return true;
        }

        final String subcommand = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        final boolean valid = subcommand.equals("list") ? args.length == 1
                : SUBCOMMANDS.contains(subcommand) && args.length == 2;
        if (!valid) {
            player.sendMessage(messages.usage().render(label));
            return true;
        }
        if (!player.hasPermission(PERMISSION + subcommand)) {
            player.sendMessage(settings.common().noPermission());
            return true;
        }
        if (subcommand.equals("private") && !settings.privateMessagesEnabled()) {
            player.sendMessage(messages.privateUnavailable());
            return true;
        }

        final PlayerData data = this.players.get(player);
        if (subcommand.equals("list")) {
            this.sendList(player, data, messages);
            return true;
        }

        final OfflinePlayer target = Bukkit.getOfflinePlayerIfCached(args[1]);
        if (target == null) {
            player.sendMessage(settings.common().playerNotFound().render(args[1]));
            return true;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(messages.self());
            return true;
        }

        final String name = target.getName() == null ? args[1] : target.getName();
        if (subcommand.equals("chat")) {
            player.sendMessage(toggle(data.chatIgnores(), target.getUniqueId())
                    ? messages.ignoredChat().render(name) : messages.unignoredChat().render(name));
        } else {
            player.sendMessage(toggle(data.privateIgnores(), target.getUniqueId())
                    ? messages.ignoredPrivate().render(name) : messages.unignoredPrivate().render(name));
        }
        return true;
    }

    /** Flips one list and tells whether the player is ignored now. */
    private static boolean toggle(IgnoreList list, UUID targetId) {
        if (list.remove(targetId)) return false;
        list.add(targetId);
        return true;
    }

    private void sendList(Player player, PlayerData data, IgnoreSettings.Messages messages) {
        final Set<UUID> chat = data.chatIgnores().view();
        final Set<UUID> privateMessages = data.privateIgnores().view();
        if (chat.isEmpty() && privateMessages.isEmpty()) {
            player.sendMessage(messages.listEmpty());
            return;
        }
        final Set<UUID> chatCopy = Set.copyOf(chat);
        final Set<UUID> privateCopy = Set.copyOf(privateMessages);
        // Names of offline players may be read from their files on disk.
        Bukkit.getAsyncScheduler().runNow(this.plugin, task -> {
            if (!chatCopy.isEmpty()) player.sendMessage(messages.listChat().render(String.join(", ", names(chatCopy))));
            if (!privateCopy.isEmpty()) player.sendMessage(messages.listPrivate().render(String.join(", ", names(privateCopy))));
        });
    }

    /**
     * Returns the names of players, in alphabetical order. Names of offline players may be read
     * from their files on disk.
     *
     * @param ids the players
     * @return their names; the id of a player the server never saw
     */
    static List<String> names(Set<UUID> ids) {
        final Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (final UUID id : ids) {
            final String name = Bukkit.getOfflinePlayer(id).getName();
            names.add(name == null ? id.toString() : name);
        }
        return List.copyOf(names);
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        if (args.length == 1) {
            return CommandUtils.tabComplete(args[0], SUBCOMMANDS);
        }
        if (args.length == 2 && !args[0].equalsIgnoreCase("list")) {
            return this.visibility.complete(sender, args);
        }
        return List.of();
    }
}
