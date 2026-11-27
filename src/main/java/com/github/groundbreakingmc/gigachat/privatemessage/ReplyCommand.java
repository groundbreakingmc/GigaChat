package com.github.groundbreakingmc.gigachat.privatemessage;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** {@code /reply <message>}: answers whom the sender last talked to, a player or the console. */
final class ReplyCommand implements TabExecutor {

    private static final String PERMISSION = "gigachat.command.reply";

    private final PrivateMessageModule module;
    private final Messenger messenger;

    ReplyCommand(PrivateMessageModule module, Messenger messenger) {
        this.module = module;
        this.messenger = messenger;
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
        if (args.length == 0) {
            sender.sendMessage(settings.messages().replyUsage().render(label));
            return true;
        }
        this.messenger.reply(sender, String.join(" ", args));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return List.of();
    }
}
