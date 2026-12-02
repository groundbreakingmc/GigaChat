package com.github.groundbreakingmc.gigachat.common.stats;

import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.module.ModuleManager;
import com.github.groundbreakingmc.gigachat.common.network.NetworkService;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.AdvancedPie;
import org.bstats.charts.SimplePie;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The charts of GigaChat's bStats page about how servers are set up. They hold nothing about
 * players or messages. bStats shows a chart only if one with the same id was created on the page.
 */
public final class SetupCharts {

    private SetupCharts() {
    }

    /**
     * Adds the charts. Call it once storage has connected, so the database type is a known one.
     *
     * @param metrics the plugin's bStats connection
     * @param configs the files the plugin started with
     * @param modules the modules
     * @param network the network
     */
    public static void add(@NotNull Metrics metrics, @NotNull SharedConfigs configs, @NotNull ModuleManager modules,
                           @NotNull NetworkService network) {
        // The database and the network change only with a restart, unlike the modules.
        final String storage = configs.config().strOr("storage.type", "sqlite").toLowerCase(Locale.ROOT);
        metrics.addCustomChart(new AdvancedPie("modules", () -> running(modules)));
        metrics.addCustomChart(new SimplePie("storage", () -> storage));
        metrics.addCustomChart(new SimplePie("network", () -> yesOrNo(network.enabled())));
        metrics.addCustomChart(new SimplePie("packetevents",
                () -> yesOrNo(Bukkit.getPluginManager().isPluginEnabled("packetevents"))));
    }

    private static Map<String, Integer> running(ModuleManager modules) {
        final Map<String, Integer> counts = new HashMap<>();
        for (final String id : modules.runningIds()) counts.put(id, 1);
        return counts;
    }

    private static String yesOrNo(boolean value) {
        return value ? "Yes" : "No";
    }
}
