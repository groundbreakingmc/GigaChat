package com.github.groundbreakingmc.gigachat.admin;

import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gikymessage.Text;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * The admin module's messages, from the {@code admin} section of {@code messages.yml}.
 *
 * @param reloaded     shown after a reload in which every module loaded
 * @param reloadFailed shown when some files did not load; its context is the comma-separated list of what failed
 * @param usage        shown for an unknown subcommand
 * @param updates      replies of {@code /gigachat update}
 */
public record AdminMessages(@NotNull Component reloaded,
                            @NotNull Text<String> reloadFailed,
                            @NotNull Component usage,
                            @NotNull Updates updates) {

    /**
     * Replies of {@code /gigachat update}.
     *
     * @param checking   shown when the check starts
     * @param noUpdate   shown when the running version is the newest
     * @param downloaded shown when the update waits for a restart
     * @param busy       shown while another check or download runs
     * @param failed     shown when the check or the download failed
     */
    public record Updates(@NotNull Component checking, @NotNull Component noUpdate, @NotNull Component downloaded,
                          @NotNull Component busy, @NotNull Component failed) {
    }

    /**
     * Compiles the messages.
     *
     * @param configs the loaded shared files
     * @return the messages
     */
    public static @NotNull AdminMessages load(@NotNull SharedConfigs configs) {
        final Texts texts = configs.messageTexts();
        return new AdminMessages(
                texts.component("admin.reloaded"),
                texts.text("admin.reload-failed", key -> key.equals("failed")
                        ? (failed, value) -> value.text(failed)
                        : null),
                texts.component("admin.usage"),
                new Updates(
                        texts.component("admin.update-checking"),
                        texts.component("admin.update-none"),
                        texts.component("admin.update-downloaded"),
                        texts.component("admin.update-busy"),
                        texts.component("admin.update-failed")
                )
        );
    }
}
