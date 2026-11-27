package com.github.groundbreakingmc.gigachat.privatemessage;

import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** {@code /socialspy}: turns reading other players' private messages on or off. */
final class SocialSpyCommand implements TabExecutor {

    private final PrivateMessageModule module;
    private final PlayerDataStore players;

    SocialSpyCommand(PrivateMessageModule module, PlayerDataStore players) {
        this.module = module;
        this.players = players;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final PrivateMessageSettings settings = this.module.settings();
        if (!(sender instanceof Player player)) {
            sender.sendMessage(settings.common().playerOnly());
            return true;
        }
        if (!player.hasPermission(Messenger.SOCIAL_SPY_PERMISSION)) {
            player.sendMessage(settings.common().noPermission());
            return true;
        }

        final PlayerData data = this.players.get(player);
        final boolean enabled = !data.has(PlayerFlag.SOCIAL_SPY);
        data.set(PlayerFlag.SOCIAL_SPY, enabled);
        player.sendMessage(enabled ? settings.messages().socialSpyOn() : settings.messages().socialSpyOff());
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return List.of();
    }
}
