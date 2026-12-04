package com.github.groundbreakingmc.gigachat.sound;

import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gigachat.common.placeholder.PlaceholderRegistry;
import com.github.groundbreakingmc.gigachat.common.player.NotificationSounds;
import com.github.groundbreakingmc.gigachat.common.player.PlayerData;
import com.github.groundbreakingmc.gigachat.common.player.PlayerDataStore;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import com.github.groundbreakingmc.gigachat.common.player.Visibility;
import com.github.groundbreakingmc.gikymessage.ResolverFactory;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.command.CommandBinding;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.utils.sound.Sounds;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Keyed;
import org.bukkit.Registry;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * {@code /chatsound}: lets a player choose the sound of a private message, a mention and a
 * broadcast, or turn it off; with a permission, for another player too.
 *
 * <p>{@code /chatsound} shows the current sounds; {@code /chatsound <kind> <sound|off|reset> [player]}
 * changes one. A new sound is played at once, so the player hears what they chose.
 */
public final class SoundModule implements GigaModule, TabExecutor {

    /** The file that holds the settings, under {@value #SECTION}, beside the other personal settings. */
    private static final String FILE = "preferences.yml";
    private static final String SECTION = "sounds";
    private static final double VERSION = 1.0;
    /** The file that holds the names of sounds, which placeholders show. */
    private static final String PLACEHOLDERS_FILE = "placeholders.yml";
    private static final double PLACEHOLDERS_VERSION = 1.0;
    private static final String PERMISSION = "gigachat.command.chatsound";
    private static final String OTHERS_PERMISSION = "gigachat.command.chatsound.others";
    private static final String RESET = "reset";
    private static final int MAX_SUGGESTIONS = 100;

    /** The kinds a player types, in the order they are listed. */
    private static final Map<String, PlayerSetting> KINDS = new LinkedHashMap<>();

    static {
        KINDS.put("pm", PlayerSetting.PRIVATE_MESSAGE_SOUND);
        KINDS.put("mention", PlayerSetting.MENTION_SOUND);
        KINDS.put("broadcast", PlayerSetting.BROADCAST_SOUND);
    }

    private final Plugin plugin;
    private final PlayerDataStore players;
    private final NotificationSounds sounds;
    private final Visibility visibility;
    private final CommandBinding command;
    private volatile Settings settings;
    /** Every sound of the server, for tab completion; read on first use. */
    private volatile List<String> soundKeys;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public SoundModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.players = plugin.players();
        this.sounds = plugin.sounds();
        this.visibility = plugin.visibility();
        this.command = new CommandBinding(plugin);
        this.addPlaceholders(plugin.placeholders());
    }

    /**
     * Adds, for each kind, such as {@code pm}: {@code sound_<kind>}, the key of the sound the
     * player hears, {@code off} if they turned it off; {@code sound_<kind>_state}: {@code own},
     * {@code off} or {@code default}; and {@code sound_<kind>_volume}, {@code sound_<kind>_pitch}
     * and {@code sound_<kind>_name}, its name from {@code sound-names} in placeholders.yml or its
     * key. The server's sound counts while the module that sends the notification runs.
     */
    private void addPlaceholders(PlaceholderRegistry placeholders) {
        for (final Map.Entry<String, PlayerSetting> kind : KINDS.entrySet()) {
            final String name = "sound_" + kind.getKey();
            final PlayerSetting setting = kind.getValue();
            placeholders.add(this, name, player -> {
                if (this.isOff(player, setting)) return NotificationSounds.OFF;
                final Sound sound = this.sounds.resolve(player, setting);
                return sound == null ? null : keyOf(sound.name());
            });
            placeholders.add(this, name + "_state", player -> {
                if (this.isOff(player, setting)) return NotificationSounds.OFF;
                return this.own(player, setting) != null ? "own" : "default";
            });
            placeholders.add(this, name + "_volume", player -> {
                final Sound sound = this.sounds.resolve(player, setting);
                return sound == null ? null : sound.volume();
            });
            placeholders.add(this, name + "_pitch", player -> {
                final Sound sound = this.sounds.resolve(player, setting);
                return sound == null ? null : sound.pitch();
            });
            placeholders.add(this, name + "_name", player -> {
                final Sound sound = this.sounds.resolve(player, setting);
                if (sound == null) return null;
                final String key = keyOf(sound.name());
                return this.settings.soundNames().getOrDefault(key, key);
            });
        }
    }

    private boolean isOff(Player player, PlayerSetting setting) {
        return NotificationSounds.OFF.equals(this.players.get(player).get(setting));
    }

    /** The sound the player chose; {@code null} for the server's sound, for none, or for a value that no longer parses. */
    private @Nullable Sound own(Player player, PlayerSetting setting) {
        final String value = this.players.get(player).get(setting);
        return value == null || value.equals(NotificationSounds.OFF) ? null : Sounds.parse(value);
    }

    /** The key as players type it: without the {@code minecraft:} namespace. */
    private static String keyOf(Key key) {
        return key.namespace().equals(Key.MINECRAFT_NAMESPACE) ? key.value() : key.asString();
    }

    @Override
    public @NotNull String id() {
        return "sounds";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Settings loaded = Settings.load(configs.files().get(FILE, VERSION), configs);
        this.warnUnknownSounds(loaded.soundNames().keySet());
        return () -> {
            this.settings = loaded;
            this.command.bind(loaded.command(), configs.commandCooldown().guard(this));
        };
    }

    /**
     * Names in one line the sounds of {@code sound-names} that this server does not have, such as
     * those of a newer version. Sounds of other namespaces, from resource packs, are not checked.
     */
    private void warnUnknownSounds(Set<String> named) {
        final Set<String> known = Set.copyOf(this.soundKeys());
        // A server without the sound registry cannot tell.
        if (known.isEmpty()) return;
        final List<String> unknown = named.stream()
                .filter(key -> key.indexOf(':') < 0 && !known.contains(key))
                .sorted()
                .toList();
        if (!unknown.isEmpty()) {
            this.plugin.getLogger().warning(PLACEHOLDERS_FILE + ", 'sound-names': this server has no sounds "
                    + String.join(", ", unknown));
        }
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
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(settings.common().playerOnly());
                return true;
            }
            this.sendList(player, this.players.get(player), settings);
            return true;
        }
        if (args.length < 2 || args.length > 3) {
            sender.sendMessage(settings.usage().render(label));
            return true;
        }

        final PlayerSetting setting = KINDS.get(args[0].toLowerCase(Locale.ROOT));
        if (setting == null) {
            sender.sendMessage(settings.unknownKind().render(args[0]));
            return true;
        }

        final Player target;
        if (args.length == 3) {
            if (!sender.hasPermission(OTHERS_PERMISSION)) {
                sender.sendMessage(settings.common().noPermission());
                return true;
            }
            target = this.visibility.find(sender instanceof Player player ? player : null, args[2]);
            if (target == null) {
                sender.sendMessage(settings.common().playerNotFound().render(args[2]));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage(settings.common().playerOnly());
            return true;
        }

        final String value = args[1].toLowerCase(Locale.ROOT);
        final PlayerData data = this.players.get(target);
        final Line line = new Line(args[0].toLowerCase(Locale.ROOT), value, target.getName());
        if (value.equals(RESET)) {
            data.set(setting, null);
            sender.sendMessage(settings.reset().render(line));
        } else if (value.equals(NotificationSounds.OFF)) {
            data.set(setting, NotificationSounds.OFF);
            sender.sendMessage(settings.off().render(line));
        } else {
            final Sound sound = value.length() <= PlayerSetting.MAX_LENGTH ? Sounds.parse(value) : null;
            if (sound == null) {
                sender.sendMessage(settings.invalidSound().render(args[1]));
                return true;
            }
            data.set(setting, value);
            sender.sendMessage(settings.set().render(line));
            // Let whoever chose it hear it.
            if (sender instanceof Player player) player.playSound(sound);
        }
        return true;
    }

    private void sendList(Player player, PlayerData data, Settings settings) {
        player.sendMessage(settings.listHeader());
        for (final Map.Entry<String, PlayerSetting> kind : KINDS.entrySet()) {
            final String value = data.get(kind.getValue());
            player.sendMessage(settings.listEntry().render(new Line(kind.getKey(),
                    value == null ? RESET : value, player.getName())));
        }
    }

    @Override
    public @NotNull List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                               @NotNull String label, @NotNull String @NotNull [] args) {
        // Every argument is offered without its permission too: using it then says why it is refused.
        return switch (args.length) {
            case 1 -> startingWith(new ArrayList<>(KINDS.keySet()), args[0]);
            case 2 -> {
                final List<String> values = new ArrayList<>(List.of(NotificationSounds.OFF, RESET));
                values.addAll(this.soundKeys());
                yield startingWith(values, args[1]);
            }
            case 3 -> this.visibility.complete(sender, args);
            default -> List.of();
        };
    }

    @SuppressWarnings("deprecation") // the registry of sounds is the only list of them on every supported version
    private List<String> soundKeys() {
        List<String> keys = this.soundKeys;
        if (keys == null) {
            final List<String> found = new ArrayList<>();
            try {
                for (final Keyed sound : Registry.SOUNDS) {
                    found.add(sound.getKey().getKey());
                }
            } catch (LinkageError e) {
                // A server version without this registry: suggestions stay empty, typing a key still works.
            }
            keys = List.copyOf(found);
            this.soundKeys = keys;
        }
        return keys;
    }

    private static List<String> startingWith(List<String> values, String typed) {
        final String lower = typed.toLowerCase(Locale.ROOT);
        final List<String> matching = new ArrayList<>();
        for (final String value : values) {
            if (value.startsWith(lower)) matching.add(value);
            if (matching.size() == MAX_SUGGESTIONS) break;
        }
        return matching;
    }

    /**
     * One reply of the command.
     *
     * @param kind  {@code pm}, {@code mention} or {@code broadcast}
     * @param value the sound, {@code off} or {@code reset}
     * @param name  the player whose sound it is
     */
    record Line(String kind, String value, String name) {
    }

    private record Settings(List<String> command, Component listHeader, Text<Line> listEntry,
                            Text<Line> set, Text<Line> off, Text<Line> reset, Text<String> unknownKind,
                            Text<String> invalidSound, Text<String> usage, CommonMessages common,
                            Map<String, String> soundNames) {

        static Settings load(Config config, SharedConfigs configs) {
            final ResolverFactory<Line> line = key -> switch (key) {
                case "kind" -> (reply, value) -> value.text(reply.kind());
                case "value" -> (reply, value) -> value.text(reply.value());
                case "name" -> (reply, value) -> value.text(reply.name());
                default -> null;
            };
            final Texts texts = configs.messageTexts();
            return new Settings(
                    config.strListOr(SECTION + ".command", List.of("chatsound")),
                    texts.component("sounds.list-header"),
                    texts.text("sounds.list-entry", line),
                    texts.text("sounds.set", line),
                    texts.text("sounds.muted", line),
                    texts.text("sounds.reset", line),
                    texts.text("sounds.unknown-kind", Texts.single("kind")),
                    texts.text("sounds.invalid-sound", Texts.single("value")),
                    texts.text("sounds.usage", Texts.single("command")),
                    configs.common(),
                    soundNames(configs.files().get(PLACEHOLDERS_FILE, PLACEHOLDERS_VERSION))
            );
        }

        /** The names of sounds by key, from entries such as {@code { sound: ui.button.click, name: "Click" }}. */
        private static Map<String, String> soundNames(Config config) {
            final Map<String, String> names = new HashMap<>();
            for (final Config entry : config.sectionListOr("sound-names", List.of())) {
                final String sound = entry.findStr("sound");
                try {
                    names.put(keyOf(Key.key(sound.toLowerCase(Locale.ROOT))), entry.findStr("name"));
                } catch (InvalidKeyException e) {
                    throw entry.error("sound", "is not a sound key: " + sound);
                }
            }
            return Map.copyOf(names);
        }
    }
}
