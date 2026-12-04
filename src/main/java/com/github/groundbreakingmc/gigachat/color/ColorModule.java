package com.github.groundbreakingmc.gigachat.color;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import com.github.groundbreakingmc.gigachat.common.player.Look;
import com.github.groundbreakingmc.gigachat.common.player.MessageStyles;
import com.github.groundbreakingmc.gigachat.common.player.StylePart;
import com.github.groundbreakingmc.gigachat.common.player.StyleTokens;
import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import com.github.groundbreakingmc.gikymessage.ResolverFactory;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import com.github.groundbreakingmc.mylib.config.Config;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * {@code /chatcolor}: the look of a player's messages, which formats apply with
 * {@code [{message}](style:{color})}. A look has three parts, read by {@link StyleTokens}: a color
 * or gradient, decorations, and a text shadow or shadow gradient.
 *
 * <ul>
 *     <li>{@code /chatcolor} shows the sender's parts.</li>
 *     <li>{@code /chatcolor <tokens…> [player]} adds the tokens to the look: a color or shadow
 *     replaces the one set, decorations join those set, the other parts stay. The last argument
 *     names a player when it is not a token and the sender may set others' looks.</li>
 *     <li>{@code /chatcolor reset [color|style|shadow|decoration…] [player]} clears the whole
 *     look, or only the named parts and decorations, such as {@code reset bold}.</li>
 * </ul>
 *
 * <p>A player setting their own look needs the permission of each value, listed in
 * {@link StyleTokens}; the console and players setting another's look do not. Parts a player did
 * not set come from {@code colors.group-styles} in preferences.yml, or from their channel's in chat.
 */
public final class ColorModule implements GigaModule, TabExecutor {

    /** The file that holds the settings, under {@value #SECTION}, beside the other personal settings. */
    private static final String FILE = "preferences.yml";
    private static final String SECTION = "colors";
    private static final double VERSION = 1.0;
    private static final String PERMISSION = "gigachat.command.chatcolor";
    private static final String OTHERS_PERMISSION = "gigachat.command.chatcolor.others";
    private static final String RESET = "reset";
    /** What {@code reset} can clear besides single decorations. */
    private static final List<String> PARTS = Arrays.stream(StylePart.values()).map(StylePart::key).toList();

    private final Visibility visibility;
    private final MessageStyles styles;
    private final CommandBinding command;
    private volatile Settings settings;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public ColorModule(@NotNull GigaChat plugin) {
        this.visibility = plugin.visibility();
        this.styles = plugin.styles();
        this.command = new CommandBinding(plugin);
        this.addPlaceholders(plugin.placeholders());
    }

    @Override
    public @NotNull String id() {
        return "colors";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Settings loaded = Settings.load(configs.files().get(FILE, VERSION), configs);
        return () -> {
            this.settings = loaded;
            this.styles.groups(loaded.groupStyles());
            this.command.bind(loaded.command(), configs.commandCooldown().guard(this));
        };
    }

    @Override
    public void disable() {
        this.styles.groups(List.of());
        this.command.unbind();
    }

    /**
     * Adds {@code color}, {@code style} and {@code shadow}, the parts a player set, empty when
     * unset, and {@code look}, the look their messages get, group styles included. They are
     * written as GikyMessage's {@code style:} reads them; with {@code _legacy}, such as
     * {@code look_legacy}, as {@code &} codes, and with {@code _mm} as MiniMessage tags. For each
     * part, {@code <part>_set} tells whether the player set it, and {@code <part>_source} where it
     * comes from: {@code own}, {@code group} or {@code none}. {@code look_can_<values>}, such as
     * {@code look_can_gold bold}, tells whether the player may set the values themselves.
     */
    private void addPlaceholders(PlaceholderRegistry placeholders) {
        for (final StylePart part : StylePart.values()) {
            this.addLook(placeholders, part.key(), player -> Look.NONE.with(part, this.styles.own(player).get(part)));
            placeholders.add(this, part.key() + "_set", player -> this.styles.own(player).get(part) != null);
            placeholders.add(this, part.key() + "_source", player -> {
                if (this.styles.own(player).get(part) != null) return "own";
                final MessageStyles.GroupStyle group = this.styles.group(player);
                return group != null && group.look().get(part) != null ? "group" : "none";
            });
        }
        this.addLook(placeholders, "look", this.styles::applied);
        placeholders.addWithArgument(this, "look_can_", (player, values) ->
                StyleTokens.read(StyleTokens.split(values), null) instanceof StyleTokens.Reading.Valid valid
                        ? valid.denied(player).isEmpty()
                        : null);
    }

    private void addLook(PlaceholderRegistry placeholders, String name, Function<Player, Look> look) {
        placeholders.add(this, name, player -> look.apply(player).style());
        placeholders.add(this, name + "_legacy", player -> StyleTokens.legacy(look.apply(player)));
        placeholders.add(this, name + "_mm", player -> StyleTokens.miniMessage(look.apply(player)));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String @NotNull [] typed) {
        final Settings settings = this.settings;
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(settings.common().noPermission());
            return true;
        }
        final String[] args = Arrays.stream(typed).filter(arg -> !arg.isEmpty()).toArray(String[]::new);
        if (args.length == 0) {
            if (sender instanceof Player player) {
                this.show(sender, player, settings);
            } else {
                sender.sendMessage(settings.common().playerOnly());
            }
            return true;
        }

        if (args[0].equalsIgnoreCase(RESET)) {
            this.reset(sender, args, settings);
        } else {
            this.add(sender, args, settings);
        }
        return true;
    }

    /** Adds the typed tokens to the look: a color or shadow replaces the one set, decorations join those set. */
    private void add(CommandSender sender, String[] args, Settings settings) {
        final int end = valuesEnd(sender, args, 0);
        final Player target = this.target(sender, end < args.length ? args[end] : null, settings);
        if (target == null) return;
        final Look added = accepted(sender, target, StyleTokens.read(Arrays.asList(args).subList(0, end), null), settings);
        if (added == null) return;
        final Look look = this.styles.own(target).plus(added);
        this.styles.set(target, look);
        sender.sendMessage(settings.set().render(this.line(target, "", look.style())));
    }

    /** Clears the whole look, or the parts and decorations named after {@code reset}. */
    private void reset(CommandSender sender, String[] args, Settings settings) {
        int end = args.length;
        if (end > 1 && sender.hasPermission(OTHERS_PERMISSION) && !resettable(args[end - 1])) end--;
        final Player target = this.target(sender, end < args.length ? args[end] : null, settings);
        if (target == null) return;
        if (end == 1) {
            this.styles.set(target, Look.NONE);
            sender.sendMessage(settings.reset().render(this.line(target, "", "")));
            return;
        }

        Look look = this.styles.own(target);
        final List<String> cleared = new ArrayList<>();
        for (int i = 1; i < end; i++) {
            final String name = args[i].toLowerCase(Locale.ROOT);
            final StylePart part = StylePart.byKey(name);
            if (part != null) {
                look = look.with(part, null);
            } else if (StyleTokens.read(List.of(name), StylePart.DECORATIONS) instanceof StyleTokens.Reading.Valid valid) {
                look = look.minusDecorations(Objects.requireNonNull(valid.look().decorations()));
            } else {
                sender.sendMessage(settings.notResettable().render(args[i]));
                return;
            }
            cleared.add(name);
        }
        this.styles.set(target, look);
        sender.sendMessage(settings.partReset().render(this.line(target, String.join(", ", cleared), "")));
    }

    /** Whether {@code reset} can clear what an argument names: a part or a decoration. */
    private static boolean resettable(String arg) {
        return StylePart.byKey(arg.toLowerCase(Locale.ROOT)) != null
                || StyleTokens.read(List.of(arg), StylePart.DECORATIONS) instanceof StyleTokens.Reading.Valid;
    }

    private static int valuesEnd(CommandSender sender, String[] args, int from) {
        final int last = args.length - 1;
        if (last > from && sender.hasPermission(OTHERS_PERMISSION) && !StyleTokens.isToken(args[last])) return last;
        return args.length;
    }

    /** The player whose look is set, or {@code null} after telling the sender why there is none. */
    private @Nullable Player target(CommandSender sender, @Nullable String name, Settings settings) {
        if (name == null) {
            if (sender instanceof Player player) return player;
            sender.sendMessage(settings.common().playerOnly());
            return null;
        }
        if (!sender.hasPermission(OTHERS_PERMISSION)) {
            sender.sendMessage(settings.common().noPermission());
            return null;
        }
        final Player target = this.visibility.find(sender instanceof Player player ? player : null, name);
        if (target == null) sender.sendMessage(settings.common().playerNotFound().render(name));
        return target;
    }

    /**
     * The look the tokens make, or {@code null} after telling the sender why it cannot be used. A
     * player setting their own look needs the permissions of its values.
     */
    private static @Nullable Look accepted(CommandSender sender, Player target, StyleTokens.Reading reading,
                                           Settings settings) {
        return switch (reading) {
            case StyleTokens.Reading.Invalid invalid -> {
                final Text<String> reply = switch (invalid.problem()) {
                    case TOO_LONG -> settings.tooLong();
                    case REPEATED -> settings.repeated();
                    case UNKNOWN, WRONG_PART -> settings.invalid();
                };
                sender.sendMessage(reply.render(invalid.token()));
                yield null;
            }
            case StyleTokens.Reading.Valid valid -> {
                if (sender instanceof Player player && player.getUniqueId().equals(target.getUniqueId())) {
                    final List<String> denied = valid.denied(target);
                    if (!denied.isEmpty()) {
                        sender.sendMessage(settings.denied().render(String.join(", ", denied)));
                        yield null;
                    }
                }
                yield valid.look();
            }
        };
    }

    private void show(CommandSender sender, Player player, Settings settings) {
        final String look = this.styles.of(player);
        if (look.isEmpty()) {
            sender.sendMessage(settings.none().render(this.line(player, "", "")));
            return;
        }
        sender.sendMessage(settings.current().render(this.line(player, "", look)));
        final Look own = this.styles.own(player);
        final MessageStyles.GroupStyle group = this.styles.group(player);
        for (final StylePart part : StylePart.values()) {
            final String value = own.get(part);
            final String groupValue = group == null ? null : group.look().get(part);
            if (value != null) {
                sender.sendMessage(settings.part().render(this.line(player, part.key(), value)));
            } else if (groupValue != null) {
                sender.sendMessage(settings.partGroup().render(this.line(player, part.key(), groupValue)));
            } else {
                sender.sendMessage(settings.partUnset().render(this.line(player, part.key(), "")));
            }
        }
    }

    private Line line(Player player, String part, String value) {
        return new Line(player.getName(), part, value, this.styles.of(player));
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        final Player self = sender instanceof Player player ? player : null;
        final Look own = self == null ? Look.NONE : this.styles.own(self);
        final String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        final Set<String> offered = new LinkedHashSet<>();
        if (args.length == 1) {
            if (!own.isEmpty()) offered.add(own.style());
            for (final StylePart part : StylePart.values()) {
                final String value = own.get(part);
                if (value != null) offered.addAll(StyleTokens.split(value));
            }
            offered.add(RESET);
            for (final StylePart part : StylePart.values()) {
                offered.addAll(values(sender, part));
            }
            return matching(offered, typed, List.of());
        }

        final List<String> previous = Arrays.stream(args, 0, args.length - 1).map(arg -> arg.toLowerCase(Locale.ROOT)).toList();
        if (previous.getFirst().equals(RESET)) {
            offered.addAll(PARTS);
            offered.addAll(StyleTokens.DECORATIONS);
            return this.withPlayers(matching(offered, typed, previous), sender, args);
        }
        final Set<StylePart> given = EnumSet.noneOf(StylePart.class);
        for (final String arg : previous) {
            if (!(StyleTokens.read(List.of(arg), null) instanceof StyleTokens.Reading.Valid valid)) continue;
            for (final StylePart set : StylePart.values()) {
                if (valid.look().get(set) != null) given.add(set);
            }
        }
        for (final StylePart missing : StylePart.values()) {
            if (missing == StylePart.DECORATIONS || !given.contains(missing)) offered.addAll(values(sender, missing));
        }
        return this.withPlayers(matching(offered, typed, previous), sender, args);
    }

    /**
     * The values of a part the sender may set. The console and players who may set others' looks
     * get every value; gradients are offered as an example.
     */
    private static List<String> values(CommandSender sender, StylePart part) {
        final List<String> values = new ArrayList<>();
        switch (part) {
            case COLOR -> {
                for (final String name : StyleTokens.COLORS) {
                    if (allows(sender, "color." + name)) values.add(name);
                }
                if (allows(sender, "gradient")) values.add("#ff5555-#5555ff");
            }
            case DECORATIONS -> {
                for (final String decoration : StyleTokens.DECORATIONS) {
                    if (allows(sender, "style." + decoration)) values.add(decoration);
                }
            }
            case SHADOW -> {
                if (allows(sender, "shadow")) {
                    values.add("$#000000");
                    values.add("$#000000:80");
                }
                if (allows(sender, "shadow-gradient")) values.add("$#000000-#555555");
            }
        }
        return values;
    }

    private static boolean allows(CommandSender sender, String value) {
        return !(sender instanceof Player) || sender.hasPermission(OTHERS_PERMISSION)
                || sender.hasPermission(StyleTokens.PERMISSION + value);
    }

    private static List<String> matching(Collection<String> values, String typed, List<String> previous) {
        final List<String> matching = new ArrayList<>();
        for (final String value : values) {
            if (value.startsWith(typed) && !previous.contains(value)) matching.add(value);
        }
        return matching;
    }

    private List<String> withPlayers(List<String> values, CommandSender sender, String[] args) {
        final List<String> players = this.players(sender, args);
        if (players.isEmpty()) return values;
        final List<String> all = new ArrayList<>(values);
        all.addAll(players);
        return all;
    }

    private List<String> players(CommandSender sender, String[] args) {
        return sender.hasPermission(OTHERS_PERMISSION) ? this.visibility.complete(sender, args) : List.of();
    }

    /**
     * One reply of the command.
     *
     * @param name  the player whose look it is
     * @param part  {@code color}, {@code style} or {@code shadow}, or what {@code reset} cleared; empty for the whole look
     * @param value the part's value, or the player's own parts joined
     * @param look  the look the player's messages get, for {@code style:{look}}
     */
    record Line(String name, String part, String value, String look) {

        static final ResolverFactory<Line> PLACEHOLDERS = key -> switch (key) {
            case "name" -> (line, value) -> value.text(line.name());
            case "part" -> (line, value) -> value.text(line.part());
            case "value" -> (line, value) -> value.text(line.value());
            case "look" -> (line, value) -> value.text(line.look());
            default -> null;
        };
    }

    private record Settings(List<String> command, List<MessageStyles.GroupStyle> groupStyles,
                            Text<Line> current, Text<Line> none, Text<Line> part, Text<Line> partGroup,
                            Text<Line> partUnset, Text<Line> set, Text<Line> partReset,
                            Text<Line> reset, Text<String> invalid, Text<String> notResettable,
                            Text<String> repeated, Text<String> tooLong, Text<String> denied, Text<String> usage,
                            CommonMessages common) {

        static Settings load(Config config, SharedConfigs configs) {
            final Texts texts = configs.messageTexts();
            return new Settings(
                    config.strListOr(SECTION + ".command", List.of("chatcolor")),
                    Objects.requireNonNullElse(MessageStyles.loadGroups(config, SECTION + ".group-styles"), List.of()),
                    texts.text("colors.current", Line.PLACEHOLDERS),
                    texts.text("colors.none", Line.PLACEHOLDERS),
                    texts.text("colors.part", Line.PLACEHOLDERS),
                    texts.text("colors.part-group", Line.PLACEHOLDERS),
                    texts.text("colors.part-unset", Line.PLACEHOLDERS),
                    texts.text("colors.set", Line.PLACEHOLDERS),
                    texts.text("colors.part-reset", Line.PLACEHOLDERS),
                    texts.text("colors.reset", Line.PLACEHOLDERS),
                    texts.text("colors.invalid", Texts.single("value")),
                    texts.text("colors.not-resettable", Texts.single("value")),
                    texts.text("colors.repeated", Texts.single("value")),
                    texts.text("colors.too-long", Texts.single("value")),
                    texts.text("colors.denied", Texts.single("values")),
                    texts.text("colors.usage", Texts.single("command")),
                    configs.common()
            );
        }
    }
}
