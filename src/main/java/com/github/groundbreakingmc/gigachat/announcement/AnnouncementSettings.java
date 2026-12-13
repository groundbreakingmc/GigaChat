package com.github.groundbreakingmc.gigachat.announcement;

import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.delivery.MessageDelivery;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.utils.sound.Sounds;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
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
 * @param delivery        how announcements reach players
 */
record AnnouncementSettings(long intervalMillis, boolean random, List<String> toggleCommand,
                            List<Announcement> announcements, Component turnedOn, Component turnedOff,
                            CommonMessages common, MessageDelivery delivery) {

    private static final String FILE = "announcements.yml";
    private static final double VERSION = 1.0;

    static AnnouncementSettings load(Plugin plugin, SharedConfigs configs, Integrations integrations) {
        final Config config = configs.config();
        final Config file = configs.files().get(FILE, VERSION);
        final long interval = file.durationOr("interval", Duration.ofMinutes(5)).toMillis();
        if (interval <= 0) throw file.error("interval", "must be longer than 0");

        // The player of an announcement is the one who receives it.
        final Placeholders<Player> placeholders = Placeholders.<Player>builder(integrations,
                config.boolOr("minimessage-prefixes", false)).viewer(player -> player).build();

        final List<Announcement> announcements = new ArrayList<>();
        for (final Config entry : file.sectionListOr("announcements", List.of())) {
            final Text<Player> text = new Texts(entry).template("text", placeholders, plugin.getLogger()).text();
            final String permission = entry.strOr("permission", "");
            announcements.add(new Announcement(
                    text,
                    text.keys().isEmpty() ? text.render() : null,
                    Sounds.read(entry, "sound"),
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
                configs.common(),
                configs.delivery()
        );
    }
}
