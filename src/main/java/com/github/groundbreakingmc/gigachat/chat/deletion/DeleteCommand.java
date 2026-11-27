package com.github.groundbreakingmc.gigachat.chat.deletion;

import com.github.groundbreakingmc.gigachat.chat.ChatModule;
import com.github.groundbreakingmc.gigachat.chat.ChatSettings;
import com.github.groundbreakingmc.gigachat.common.network.NetworkMessage;
import com.github.groundbreakingmc.gigachat.common.network.NetworkService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * {@code /deletemessage <id>}: deletes a chat message or a broadcast. Moderators normally click
 * the delete button in front of a message, which runs this command with the message's id.
 */
public final class DeleteCommand implements TabExecutor {

    private final ChatModule module;
    private final MessageDeletion deletion;
    private final NetworkService network;

    /**
     * Creates the command.
     *
     * @param module   the chat module, for its current settings
     * @param deletion the chat histories
     * @param network  the other servers, which delete the message too
     */
    public DeleteCommand(@NotNull ChatModule module, @NotNull MessageDeletion deletion,
                         @NotNull NetworkService network) {
        this.module = module;
        this.deletion = deletion;
        this.network = network;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final ChatSettings settings = this.module.settings();
        final ChatSettings.DeleteMessages messages = settings.deleteMessages();
        if (!sender.hasPermission(MessageDeletion.DELETE_PERMISSION)) {
            sender.sendMessage(settings.common().noPermission());
            return true;
        }
        if (settings.deletion() == null) {
            sender.sendMessage(messages.disabled());
            return true;
        }

        final int id;
        try {
            id = args.length == 1 ? Integer.parseInt(args[0]) : -1;
        } catch (NumberFormatException e) {
            sender.sendMessage(messages.usage().render(label));
            return true;
        }
        if (id <= 0) {
            sender.sendMessage(messages.usage().render(label));
            return true;
        }

        final UUID uuid = this.deletion.uuidOf(id);
        final int redrawn = this.deletion.delete(id, sender.getName());
        // Other servers know the message by its network id; they delete it even if nobody here saw it.
        if (uuid != null) this.network.publish(new NetworkMessage.Delete(uuid, sender.getName()));
        sender.sendMessage(uuid == null && redrawn == 0 ? messages.notFound() : messages.deleted().render((long) redrawn));
        return true;
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        return List.of();
    }
}
