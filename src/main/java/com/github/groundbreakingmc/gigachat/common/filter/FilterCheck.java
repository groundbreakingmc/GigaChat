package com.github.groundbreakingmc.gigachat.common.filter;

import com.github.groundbreakingmc.gigachat.common.check.CheckResult;
import com.github.groundbreakingmc.gigachat.common.check.MessageCheck;
import com.github.groundbreakingmc.mylib.scheduler.PluginScheduler;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs a {@link Filter} as a message check and handles what is the same for every filter: the
 * bypass permission, the notice and sound for the sender, and punishments by violation count.
 */
public final class FilterCheck implements MessageCheck {

    private final String id;
    private final Filter filter;
    private final String bypassPermission;
    private final @Nullable Component notice;
    private final @Nullable Sound sound;
    private final Map<Integer, List<String>> punishments;
    private final ViolationTracker violations;
    private final long violationWindowMillis;
    private final PluginScheduler scheduler;

    /**
     * Creates the check.
     *
     * @param id                    the filter's name in {@code filters.yml}; the bypass permission is
     *                              {@code gigachat.bypass.filter.<id>}
     * @param filter                the filter
     * @param notice                shown to the sender when the filter finds something, or {@code null}
     * @param sound                 played to the sender then, or {@code null}
     * @param punishments           console commands by violation count; {@code {name}} is the sender's name
     * @param violations            where violations are counted
     * @param violationWindowMillis how long a violation counts toward punishments
     * @param scheduler             runs punishment commands on the server thread
     */
    public FilterCheck(@NotNull String id, @NotNull Filter filter, @Nullable Component notice, @Nullable Sound sound,
                       @NotNull Map<Integer, List<String>> punishments, @NotNull ViolationTracker violations,
                       long violationWindowMillis, @NotNull PluginScheduler scheduler) {
        this.id = id;
        this.filter = filter;
        this.bypassPermission = "gigachat.bypass.filter." + id;
        this.notice = notice;
        this.sound = sound;
        this.punishments = Map.copyOf(punishments);
        this.violations = violations;
        this.violationWindowMillis = violationWindowMillis;
        this.scheduler = scheduler;
    }

    @Override
    public @NotNull CheckResult check(@NotNull Player sender, @NotNull String text) {
        if (sender.hasPermission(this.bypassPermission)) return CheckResult.PASS;

        final Verdict verdict = this.filter.check(sender, text);
        if (verdict instanceof Verdict.Pass) return CheckResult.PASS;

        if (this.sound != null) sender.playSound(this.sound);
        this.punish(sender, this.violations.record(sender.getUniqueId(), this.id, this.violationWindowMillis));
        return verdict instanceof Verdict.Correct correct
                ? new CheckResult.Rewrite(correct.text(), this.notice)
                : new CheckResult.Deny(this.notice);
    }

    @Override
    public void forget(@NotNull UUID playerId) {
        this.filter.forget(playerId);
    }

    private void punish(Player sender, int count) {
        final List<String> commands = this.punishments.get(count);
        if (commands == null) return;
        final String name = sender.getName();
        // Commands may touch the world, so they run on the server thread (the global region on Folia).
        this.scheduler.global(() -> {
            for (final String command : commands) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.replace("{name}", name));
            }
        });
    }
}
