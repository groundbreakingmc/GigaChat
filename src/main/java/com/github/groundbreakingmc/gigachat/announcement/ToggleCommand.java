package com.github.groundbreakingmc.gigachat.announcement;

import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** {@code /announcements}: stops or resumes announcements for the sender. */
final class ToggleCommand implements TabExecutor {

    private static final String PERMISSION = "gigachat.command.announcements";

    private final AnnouncementModule module;
    private final PlayerDataStore players;

    ToggleCommand(AnnouncementModule module, PlayerDataStore players) {
        this.module = module;
        this.players = players;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final AnnouncementSettings settings = this.module.settings();
        if (!(sender instanceof Player player)) {
            sender.sendMessage(settings.common().playerOnly());
            return true;
        }
        if (!player.hasPermission(PERMISSION)) {
            player.sendMessage(settings.common().noPermission());
            return true;
        }
        final PlayerData data = this.players.get(player);
        final boolean hide = !data.has(PlayerFlag.HIDE_ANNOUNCEMENTS);
        data.set(PlayerFlag.HIDE_ANNOUNCEMENTS, hide);
        player.sendMessage(hide ? settings.turnedOff() : settings.turnedOn());
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return List.of();
    }
}
