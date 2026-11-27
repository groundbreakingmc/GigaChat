package com.github.groundbreakingmc.gigachat.privatemessage;

import com.github.groundbreakingmc.gigachat.common.config.Durations;
import com.github.groundbreakingmc.gigachat.common.check.ChatLock;
import com.github.groundbreakingmc.gigachat.common.check.CheckChain;
import com.github.groundbreakingmc.gigachat.common.command.FlagToggleCommand;
import com.github.groundbreakingmc.gigachat.common.check.CooldownCheck;
import com.github.groundbreakingmc.gigachat.common.check.MessageCheck;
import com.github.groundbreakingmc.gigachat.common.check.Protection;
import com.github.groundbreakingmc.gigachat.common.config.CommonMessages;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Sounds;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.format.FormatSelector;
import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.gigachat.common.text.MessageBody;
import com.github.groundbreakingmc.gigachat.common.text.Placeholders;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.config.Config;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * The private messages module's settings, from {@code private-messages.yml} and the
 * {@code private-messages} section of {@code messages.yml}. Immutable.
 */
record PrivateMessageSettings(List<String> messageCommand,
                              List<String> replyCommand,
                              List<String> socialSpyCommand,
                              List<String> toggleCommand,
                              FlagToggleCommand.Messages toggleMessages,
                              CheckChain checks,
                              @Nullable Sound sound,
                              boolean consoleLog,
                              boolean consoleSpy,
                              boolean fileLog,
                              Formats formats,
                              Messages messages,
                              MessageBody body,
                              CommonMessages common) {

    /** The section of the module's messages in {@code messages.yml} and the end of its cooldown bypass permission. */
    private static final String SECTION = "private-messages";
    private static final String FILE = "private-messages.yml";
    private static final double VERSION = 1.0;

    static PrivateMessageSettings load(Plugin plugin, SharedConfigs configs, Integrations integrations,
                                       Protection protection, ChatLock lock) {
        final Config config = configs.files().get(FILE, VERSION);
        final Logger logger = plugin.getLogger();
        final Texts texts = configs.messageTexts();
        final Placeholders<PrivateMessage> placeholders = PrivateMessage.placeholders(integrations,
                configs.config().boolOr("placeholders.minimessage-prefixes", false));

        final List<MessageCheck> checks = new ArrayList<>();
        checks.add(lock.check());
        checks.add(protection.check());
        final long cooldown = Durations.millis(config, FILE, "cooldown", "0");
        if (cooldown > 0) {
            checks.add(new CooldownCheck(cooldown, "gigachat.bypass.cooldown." + SECTION, configs.common().cooldown(), configs.memory()));
        }
        checks.addAll(configs.filters().select(config.strListOr("filters", List.of()), FILE, "filters"));
        if (config.boolOr("emoji", true)) checks.add(configs.emojis().check());

        return new PrivateMessageSettings(
                config.strListOr("commands.message", List.of("msg")),
                config.strListOr("commands.reply", List.of("reply")),
                config.strListOr("commands.socialspy", List.of("socialspy")),
                config.strListOr("commands.toggle", List.of("pmtoggle")),
                new FlagToggleCommand.Messages(texts.component(SECTION + ".turned-off"),
                        texts.component(SECTION + ".turned-on"), configs.common()),
                new CheckChain(checks),
                Sounds.parse(FILE, "sound", config.strOr("sound", null)),
                config.boolOr("console-log", true),
                config.boolOr("socialspy-console", true),
                configs.config().boolOr("logs.private-messages", true),
                new Formats(
                        configs.formats().select("private-sent", placeholders, logger),
                        configs.formats().select("private-received", placeholders, logger),
                        configs.formats().select("social-spy", placeholders, logger),
                        configs.formats().select("private-console", placeholders, logger)
                ),
                new Messages(
                        texts.text(SECTION + ".message-usage", Texts.single("command")),
                        texts.text(SECTION + ".reply-usage", Texts.single("command")),
                        texts.component(SECTION + ".self"),
                        texts.component(SECTION + ".no-reply-target"),
                        texts.component(SECTION + ".reply-target-offline"),
                        texts.component(SECTION + ".ignored-by-target"),
                        texts.text(SECTION + ".ignoring-target", Texts.single("name")),
                        texts.component(SECTION + ".target-disabled"),
                        texts.component(SECTION + ".socialspy-on"),
                        texts.component(SECTION + ".socialspy-off")
                ),
                configs.body(),
                configs.common()
        );
    }

    /**
     * How a private message looks to each side, in the format each of them chose.
     *
     * @param sent     shown to the sender
     * @param received shown to the recipient
     * @param spy      shown to players with social spy on
     * @param console  written to the console
     */
    record Formats(FormatSelector<PrivateMessage> sent, FormatSelector<PrivateMessage> received,
                   FormatSelector<PrivateMessage> spy, FormatSelector<PrivateMessage> console) {
    }

    /**
     * Replies of the module's commands.
     *
     * @param messageUsage       usage of the message command; its context is the command as typed
     * @param replyUsage         usage of the reply command; its context is the command as typed
     * @param self               shown when a player messages themselves
     * @param noReplyTarget      shown when there is nobody to reply to
     * @param replyTargetOffline shown when the player to reply to has left
     * @param ignoredByTarget    shown when the recipient ignores the sender
     * @param ignoringTarget     shown when the sender ignores the recipient; its context is the recipient's name
     * @param targetDisabled     shown when the recipient turned private messages off
     * @param socialSpyOn        shown when social spy is turned on
     * @param socialSpyOff       shown when social spy is turned off
     */
    record Messages(Text<String> messageUsage, Text<String> replyUsage, Component self, Component noReplyTarget,
                    Component replyTargetOffline, Component ignoredByTarget, Text<String> ignoringTarget,
                    Component targetDisabled,
                    Component socialSpyOn, Component socialSpyOff) {
    }
}
