package com.github.groundbreakingmc.gigachat.format;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import com.github.groundbreakingmc.mylib.command.CommandUtils;
import com.github.groundbreakingmc.mylib.config.exception.ConfigException;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.format.FormatBook;
import com.github.groundbreakingmc.gigachat.common.format.FormatChoice;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import com.github.groundbreakingmc.gikymessage.ResolverFactory;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.gikymessage.TextFormatException;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code /chatformat}: lets each player choose how they see chat, private messages and
 * broadcasts. Without arguments it lists every format, the locked ones too: a player sees what
 * exists and why it is closed, instead of wondering what is missing. {@code /chatformat <format>
 * <player>} gives a format to another player, who then sees it without its permission until they
 * choose another one.
 */
public final class FormatModule implements GigaModule, TabExecutor {

    private static final String PERMISSION = "gigachat.command.chatformat";
    private static final String OTHERS_PERMISSION = "gigachat.command.chatformat.others";

    private final PlayerDataStore players;
    private final Visibility visibility;
    private final CommandBinding command;
    private volatile Settings settings;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public FormatModule(@NotNull GigaChat plugin) {
        this.players = plugin.players();
        this.visibility = plugin.visibility();
        this.command = new CommandBinding(plugin);
        this.addPlaceholders(plugin.placeholders());
    }

    /**
     * Adds {@code format}, the format a player sees messages in, {@code format_description} its
     * description, {@code format_given} whether it was given to them, {@code formats} every
     * format, and for any format {@code format_can_<format>}, whether the player may choose it,
     * and {@code format_description_<format>}.
     */
    private void addPlaceholders(PlaceholderRegistry placeholders) {
        placeholders.add(this, "format", this::current);
        placeholders.add(this, "format_description", player -> this.settings.descriptions().get(this.current(player)));
        placeholders.add(this, "format_given", player -> this.players.get(player).has(PlayerFlag.FORMAT_GIVEN));
        placeholders.addList(this, "formats", player -> this.settings.names());
        placeholders.addWithArgument(this, "format_can_", (player, format) ->
                this.settings.descriptions().containsKey(format) ? FormatChoice.mayUse(player, format) : null);
        placeholders.addWithArgument(this, "format_description_", (player, format) ->
                this.settings.descriptions().get(format));
    }

    /** The format a player sees messages in: {@code default} too for a format removed from formats.yml. */
    private String current(Player player) {
        final String chosen = FormatChoice.current(player, this.players.get(player));
        return chosen != null && this.settings.descriptions().containsKey(chosen) ? chosen : FormatBook.DEFAULT;
    }

    @Override
    public @NotNull String id() {
        return "formats";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Settings loaded = Settings.load(configs);
        return () -> {
            this.settings = loaded;
            this.command.bind(loaded.command(), configs.commandCooldown().guard(this));
        };
    }

    @Override
    public void disable() {
        this.command.unbind();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] args) {
        final Settings settings = this.settings;
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(settings.common().noPermission());
            return true;
        }
        if (args.length > 2) {
            sender.sendMessage(settings.usage().render(label));
            return true;
        }
        if (args.length < 2 && !(sender instanceof Player)) {
            sender.sendMessage(settings.common().playerOnly());
            return true;
        }
        if (args.length == 0) {
            final Player player = (Player) sender;
            this.sendList(player, settings);
            return true;
        }

        final String name = settings.descriptions().keySet().stream()
                .filter(format -> format.equalsIgnoreCase(args[0]))
                .findFirst().orElse(null);
        if (name == null) {
            sender.sendMessage(settings.unknown().render(args[0]));
            return true;
        }
        if (args.length == 1) {
            final Player player = (Player) sender;
            if (!FormatChoice.mayUse(player, name)) {
                player.sendMessage(settings.locked().render(name));
                return true;
            }
            this.choose(player, name, false);
            player.sendMessage(settings.chosen().render(name));
            return true;
        }

        if (!sender.hasPermission(OTHERS_PERMISSION)) {
            sender.sendMessage(settings.common().noPermission());
            return true;
        }
        final Player target = this.visibility.find(sender instanceof Player player ? player : null, args[1]);
        if (target == null) {
            sender.sendMessage(settings.common().playerNotFound().render(args[1]));
            return true;
        }
        this.choose(target, name, true);
        sender.sendMessage(settings.chosenOther().render(new Choice(name, target.getName())));
        if (target != sender) target.sendMessage(settings.chosen().render(name));
        return true;
    }

    private void choose(Player player, String format, boolean given) {
        final PlayerData data = this.players.get(player);
        final boolean isDefault = format.equals(FormatBook.DEFAULT);
        data.set(PlayerSetting.FORMAT, isDefault ? null : format);
        data.set(PlayerFlag.FORMAT_GIVEN, given && !isDefault);
    }

    private void sendList(Player player, Settings settings) {
        final String current = this.current(player);
        player.sendMessage(settings.header());
        for (final Map.Entry<String, Component> format : settings.descriptions().entrySet()) {
            final Entry entry = new Entry(format.getKey(), format.getValue());
            final Text<Entry> line = format.getKey().equals(current) ? settings.current()
                    : FormatChoice.mayUse(player, format.getKey()) ? settings.available()
                    : settings.lockedEntry();
            player.sendMessage(line.render(entry));
        }
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        // Locked formats are offered too: choosing one says it is locked.
        if (args.length == 1) return CommandUtils.tabComplete(args[0], this.settings.names());
        if (args.length == 2 && sender.hasPermission(OTHERS_PERMISSION)) return this.visibility.complete(sender, args);
        return List.of();
    }

    /**
     * One line of the format list.
     *
     * @param name        the format name
     * @param description its description from {@code formats.yml}
     */
    record Entry(String name, Component description) {
    }

    /**
     * A format chosen for another player.
     *
     * @param name   the format name
     * @param player the player it is chosen for
     */
    record Choice(String name, String player) {

        static final ResolverFactory<Choice> PLACEHOLDERS = key -> switch (key) {
            case "name" -> (choice, value) -> value.text(choice.name());
            case "player" -> (choice, value) -> value.text(choice.player());
            default -> null;
        };
    }

    private record Settings(List<String> command, List<String> names, Map<String, Component> descriptions, Component header,
                            Text<Entry> current, Text<Entry> available, Text<Entry> lockedEntry,
                            Text<String> chosen, Text<String> locked, Text<String> unknown,
                            Text<Choice> chosenOther, Text<String> usage,
                            CommonMessages common) {

        static Settings load(SharedConfigs configs) {
            final FormatBook book = configs.formats();
            final Map<String, Component> descriptions = new LinkedHashMap<>();
            for (final String name : book.names()) {
                try {
                    descriptions.put(name, Text.of(book.description(name)).render());
                } catch (TextFormatException e) {
                    throw new ConfigException("formats.yml", "formats." + name + ".description", e.getMessage());
                }
            }

            final ResolverFactory<Entry> entry = key -> switch (key) {
                case "name" -> (line, value) -> value.text(line.name());
                case "description" -> (line, value) -> value.component(line.description());
                default -> null;
            };
            final Texts texts = configs.messageTexts();
            return new Settings(
                    configs.formats().command(),
                    List.copyOf(descriptions.keySet()),
                    descriptions,
                    texts.component("formats.list-header"),
                    texts.text("formats.entry-current", entry),
                    texts.text("formats.entry-available", entry),
                    texts.text("formats.entry-locked", entry),
                    texts.text("formats.chosen", Texts.single("name")),
                    texts.text("formats.locked", Texts.single("name")),
                    texts.text("formats.unknown", Texts.single("name")),
                    texts.text("formats.chosen-other", Choice.PLACEHOLDERS),
                    texts.text("formats.usage", Texts.single("command")),
                    configs.common()
            );
        }
    }
}
