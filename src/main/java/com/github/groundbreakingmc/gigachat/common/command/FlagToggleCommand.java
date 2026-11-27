package com.github.groundbreakingmc.gigachat.common.command;

import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * A command that turns one of the sender's own on/off settings around, such as hiding the chat.
 */
public final class FlagToggleCommand implements TabExecutor {

    private final String permission;
    private final PlayerFlag flag;
    private final PlayerDataStore players;
    private volatile Messages messages;

    /**
     * Creates the command.
     *
     * @param permission needed to use it
     * @param flag       the setting it turns around
     * @param players    where the setting is kept
     */
    public FlagToggleCommand(@NotNull String permission, @NotNull PlayerFlag flag, @NotNull PlayerDataStore players) {
        this.permission = permission;
        this.flag = flag;
        this.players = players;
    }

    /**
     * Switches to the replies of a new load. The module that owns the command gives them before
     * binding it.
     *
     * @param messages the replies
     */
    public void messages(@NotNull Messages messages) {
        this.messages = messages;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final Messages messages = this.messages;
        if (!(sender instanceof Player player)) {
            sender.sendMessage(messages.common().playerOnly());
            return true;
        }
        if (!player.hasPermission(this.permission)) {
            player.sendMessage(messages.common().noPermission());
            return true;
        }
        final PlayerData data = this.players.get(player);
        final boolean enabled = !data.has(this.flag);
        data.set(this.flag, enabled);
        player.sendMessage(enabled ? messages.enabled() : messages.disabled());
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return List.of();
    }

    /**
     * The replies.
     *
     * @param enabled  shown when the setting was turned on
     * @param disabled shown when it was turned off
     * @param common   the shared messages
     */
    public record Messages(@NotNull Component enabled, @NotNull Component disabled, @NotNull CommonMessages common) {
    }
}
