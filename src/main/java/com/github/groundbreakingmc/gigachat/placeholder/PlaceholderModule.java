package com.github.groundbreakingmc.gigachat.placeholder;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.command.CommandCooldown;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.module.ModuleManager;
import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.utils.time.TimeFormatter;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The PlaceholderAPI expansion {@code gigachat} with the placeholders every module adds to
 * {@link PlaceholderRegistry}, and the placeholders of the plugin itself:
 * {@code module_<id>}, whether a module runs, and {@code cooldown_command_<command>}, the time
 * left before a player may use a GigaChat command again. Always on, so placeholders of switched
 * off modules can say why they are empty. Its settings are in {@code placeholders.yml}.
 */
public final class PlaceholderModule implements GigaModule {

    private static final String FILE = "placeholders.yml";
    private static final double VERSION = 1.0;

    private final Plugin plugin;
    private final Integrations integrations;
    private final PlaceholderRegistry placeholders;
    private volatile @Nullable CommandCooldown commandCooldown;
    private @Nullable GigaChatExpansion expansion;

    /**
     * Creates the module and adds its placeholders. It registers the expansion once loaded.
     *
     * @param plugin the plugin whose placeholders the expansion answers with, and whose modules it reports
     */
    public PlaceholderModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.integrations = plugin.integrations();
        this.placeholders = plugin.placeholders();

        this.placeholders.addWithArgument(this, "module_", (player, id) -> {
            final ModuleManager modules = plugin.modules();
            final GigaModule module = modules.byId(id);
            return module == null ? null : modules.isRunning(module);
        });
        this.placeholders.addWithArgument(this, "cooldown_command_", (player, command) -> {
            final CommandCooldown cooldown = this.commandCooldown;
            return cooldown == null ? null : cooldown.remaining(player, command);
        });
    }

    @Override
    public @NotNull String id() {
        return "placeholders";
    }

    @Override
    public boolean canBeDisabled() {
        return false;
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Config config = configs.files().get(FILE, VERSION);
        final TimeFormatter time = new TimeFormatter(
                config.strOr("time-units.weeks", "w"),
                config.strOr("time-units.days", "d"),
                config.strOr("time-units.hours", "h"),
                config.strOr("time-units.minutes", "m"),
                config.strOr("time-units.seconds", "s"));
        final Text<String> moduleDisabled = new Texts(config).text("module-disabled", Texts.single("module"));
        return () -> {
            this.placeholders.texts(moduleDisabled, time);
            this.commandCooldown = configs.commandCooldown();
            if (this.expansion == null && this.integrations.hasPlaceholderApi()) {
                final var expansion = new GigaChatExpansion(this.plugin, this.placeholders);
                if (expansion.register()) this.expansion = expansion;
            }
        };
    }

    @Override
    public void disable() {
        if (this.expansion != null) {
            this.expansion.unregister();
            this.expansion = null;
        }
    }
}
