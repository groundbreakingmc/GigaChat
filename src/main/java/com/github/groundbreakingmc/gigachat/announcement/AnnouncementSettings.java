package com.github.groundbreakingmc.gigachat.announcement;

import com.github.groundbreakingmc.gigachat.common.config.Durations;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Sounds;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * The announcements module's settings: {@code announcements.yml} and the {@code announcements}
 * section of {@code messages.yml}. Immutable.
 *
 * @param intervalMillis time between two announcements
 * @param random          {@code true} to go through the list in a random order
 * @param toggleCommand   the command name followed by its aliases
 * @param announcements   the list
 */
record AnnouncementSettings(long intervalMillis, boolean random, List<String> toggleCommand,
                            List<Announcement> announcements, Component turnedOn, Component turnedOff,
                            CommonMessages common) {

    private static final String FILE = "announcements.yml";
    private static final double VERSION = 1.0;

    static AnnouncementSettings load(Plugin plugin, SharedConfigs configs, Integrations integrations) {
        final Config config = configs.config();
        final Config file = configs.files().get(FILE, VERSION);
        final long interval = Durations.millis(file, FILE, "interval", "5m");
        if (interval <= 0) throw new ConfigException(FILE, "interval", "must be longer than 0");

        // The player of an announcement is the one who receives it.
        final Placeholders<Player> placeholders = Placeholders.<Player>builder(integrations,
                config.boolOr("placeholders.minimessage-prefixes", false)).viewer(player -> player).build();
        final Texts texts = new Texts(FILE, file);

        final List<Announcement> announcements = new ArrayList<>();
        final List<Config> entries = file.sectionListOr("announcements", List.of());
        for (int i = 0; i < entries.size(); i++) {
            final Config entry = entries.get(i);
            final String path = "announcements[" + i + "]";
            final Texts entryTexts = new Texts(FILE + ", " + path, entry);
            final Text<Player> text = entryTexts.template("text", placeholders, plugin.getLogger()).text();
            final String permission = entry.strOr("permission", "");
            announcements.add(new Announcement(
                    text,
                    text.keys().isEmpty() ? text.render() : null,
                    Sounds.parse(FILE, path + ".sound", entry.strOr("sound", null)),
                    permission.isEmpty() ? null : permission
            ));
        }

        final Texts messages = configs.messageTexts();
        return new AnnouncementSettings(
                interval,
                file.boolOr("random", true),
                file.strListOr("toggle-command", List.of("announcements")),
                List.copyOf(announcements),
                messages.component("announcements.turned-on"),
                messages.component("announcements.turned-off"),
                configs.common()
        );
    }
}
