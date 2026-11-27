package com.github.groundbreakingmc.gigachat.common.command;

import com.github.groundbreakingmc.mylib.command.CommandRuntimeUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * A command whose name and aliases come from the config, registered at runtime with MyLib's
 * {@link CommandRuntimeUtils}. On reload the command is registered again only when its names
 * changed; its cooldown is replaced every time.
 *
 * <p>The configured names win over commands that already have them, such as vanilla {@code /msg}
 * or another plugin's: the server owner chose them. Those commands get the names back when the
 * binding is removed or renamed.
 */
public final class CommandBinding {

    private final Plugin plugin;
    private @Nullable List<String> names;
    private @Nullable PluginCommand registered;
    private volatile @Nullable CommandCooldown cooldown;

    /**
     * Creates an unregistered binding.
     *
     * @param plugin the plugin that owns the command
     */
    public CommandBinding(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Registers the command under these names without a cooldown, replacing the previous
     * registration if the names changed. An empty list unregisters it. For commands that limit
     * their use themselves, such as those that send messages with a cooldown of their own.
     *
     * @param names    the command name followed by its aliases, as written in the config
     * @param executor runs the command and completes its arguments
     */
    public void bind(@NotNull List<String> names, @NotNull TabExecutor executor) {
        this.bind(names, executor, null);
    }

    /**
     * Registers the command under these names, replacing the previous registration if the names
     * changed. An empty list unregisters it.
     *
     * @param names    the command name followed by its aliases, as written in the config
     * @param executor runs the command and completes its arguments
     * @param cooldown limits how often a player may run it, or {@code null} for no limit; it is
     *                 replaced even when the names stay the same
     */
    public void bind(@NotNull List<String> names, @NotNull TabExecutor executor, @Nullable CommandCooldown cooldown) {
        this.cooldown = cooldown;
        final List<String> normalized = names.stream()
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .filter(name -> !name.isEmpty())
                .distinct()
                .toList();
        if (normalized.equals(this.names)) return;

        this.unbind();
        if (normalized.isEmpty()) return;
        this.registered = CommandRuntimeUtils.registerOverriding(this.plugin, normalized, new CooledExecutor(executor));
        this.names = normalized;
    }

    /**
     * Unregisters the command, if it is registered.
     */
    public void unbind() {
        if (this.registered != null) CommandRuntimeUtils.unregisterCommand(this.registered);
        this.registered = null;
        this.names = null;
    }

    /** Runs the binding's cooldown before the executor; completions go straight to it. */
    private final class CooledExecutor implements TabExecutor {

        private final TabExecutor executor;

        CooledExecutor(TabExecutor executor) {
            this.executor = executor;
        }

        @Override
        public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                                 @NotNull String label, @NotNull String @NotNull [] args) {
            final CommandCooldown cooldown = CommandBinding.this.cooldown;
            final Component wait = cooldown == null ? null : cooldown.use(sender, command.getName());
            if (wait != null) {
                sender.sendMessage(wait);
                return true;
            }
            return this.executor.onCommand(sender, command, label, args);
        }

        @Override
        public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                   @NotNull String label, @NotNull String @NotNull [] args) {
            return this.executor.onTabComplete(sender, command, label, args);
        }
    }
}
