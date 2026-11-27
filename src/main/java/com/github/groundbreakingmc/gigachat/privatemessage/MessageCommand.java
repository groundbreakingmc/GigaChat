package com.github.groundbreakingmc.gigachat.privatemessage;

import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;

/** {@code /msg <player> <message>}, for players and the console. */
final class MessageCommand implements TabExecutor {

    private static final String PERMISSION = "gigachat.command.message";

    private final PrivateMessageModule module;
    private final Messenger messenger;
    private final Visibility visibility;

    MessageCommand(PrivateMessageModule module, Messenger messenger, Visibility visibility) {
        this.module = module;
        this.messenger = messenger;
        this.visibility = visibility;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final PrivateMessageSettings settings = this.module.settings();
        if (!(sender instanceof Player) && !(sender instanceof ConsoleCommandSender)) {
            sender.sendMessage(settings.common().playerOnly());
            return true;
        }
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(settings.common().noPermission());
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(settings.messages().messageUsage().render(label));
            return true;
        }

        final Player target = this.visibility.find(sender instanceof Player player ? player : null, args[0]);
        if (target == null) {
            sender.sendMessage(settings.common().playerNotFound().render(args[0]));
            return true;
        }
        this.messenger.send(sender, target, String.join(" ", Arrays.asList(args).subList(1, args.length)));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        // Offered without the permission too: running it then says why it is refused.
        if (args.length != 1) return List.of();
        return this.visibility.complete(sender, args);
    }
}
