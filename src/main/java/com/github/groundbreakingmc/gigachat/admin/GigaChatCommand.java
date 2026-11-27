package com.github.groundbreakingmc.gigachat.admin;

import com.github.groundbreakingmc.mylib.command.CommandUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;

/**
 * {@code /gigachat reload} reloads every config file; {@code /gigachat update} downloads a new
 * version, which installs on the next restart.
 */
final class GigaChatCommand implements TabExecutor {

    private static final String PERMISSION = "gigachat.admin";
    private static final List<String> SUBCOMMANDS = List.of("reload", "update");

    private final AdminModule module;

    GigaChatCommand(AdminModule module) {
        this.module = module;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(this.module.common().noPermission());
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("update")) {
            this.update(sender);
            return true;
        }
        if (args.length != 1 || !args[0].equalsIgnoreCase("reload")) {
            sender.sendMessage(this.module.messages().usage());
            return true;
        }

        final List<String> failed = this.module.reloadAll();
        // Read the messages after the reload: they may have changed too.
        final AdminMessages messages = this.module.messages();
        sender.sendMessage(failed.isEmpty()
                ? messages.reloaded()
                : messages.reloadFailed().render(String.join(", ", failed)));
        return true;
    }

    private void update(CommandSender sender) {
        final AdminMessages.Updates messages = this.module.messages().updates();
        sender.sendMessage(messages.checking());
        this.module.updates().check(true).whenComplete((status, error) -> sender.sendMessage(error != null
                ? messages.failed()
                : switch (status) {
                    case NO_UPDATE -> messages.noUpdate();
                    case DOWNLOADED -> messages.downloaded();
                    case BUSY -> messages.busy();
                    default -> messages.failed();
                }));
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        // Offered without the permission too: running it then says why it is refused.
        if (args.length != 1) return List.of();
        return CommandUtils.tabComplete(args[0], SUBCOMMANDS);
    }
}
