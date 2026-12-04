package com.github.groundbreakingmc.gigachat.common.module;

import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.mylib.config.exception.ConfigException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Starts, reloads and stops the modules, and switches them on or off as {@code config.yml} says.
 *
 * <p>All or nothing: when any module fails to load, no module changes, and the error is logged
 * with the file and path to fix. On startup the plugin then turns itself off.
 */
public final class ModuleManager {

    private final Logger logger;
    private final List<GigaModule> modules;
    /** Read without the lock: placeholders ask from any thread whether a module runs. */
    private final Set<GigaModule> running;

    /**
     * Creates a manager. Nothing starts until {@link #reload}.
     *
     * @param logger  where load errors go
     * @param modules every module, in the order they start
     */
    public ModuleManager(@NotNull Logger logger, @NotNull List<GigaModule> modules) {
        this.logger = logger;
        this.modules = List.copyOf(modules);
        this.running = ConcurrentHashMap.newKeySet();
    }

    /**
     * Loads every module that {@code config.yml} switches on. Only if all of them load does
     * anything change: modules start, switch to the new settings, or stop as {@code config.yml}
     * says. If any fails, everything keeps running as it was.
     *
     * @param configs the loaded shared files
     * @return the ids of the modules that failed to load; empty on success
     */
    public synchronized @NotNull List<String> reload(@NotNull SharedConfigs configs) {
        final Map<GigaModule, Runnable> loaded = new LinkedHashMap<>();
        final List<String> failed = new ArrayList<>();
        for (final GigaModule module : this.modules) {
            if (!this.wanted(module, configs)) continue;
            try {
                loaded.put(module, module.load(configs));
            } catch (RuntimeException e) {
                this.log(module.id(), e);
                failed.add(module.id());
            }
        }
        if (!failed.isEmpty()) return failed;

        for (final GigaModule module : this.modules) {
            final Runnable apply = loaded.get(module);
            try {
                if (apply != null) {
                    apply.run();
                    this.running.add(module);
                } else if (this.running.remove(module)) {
                    module.disable();
                }
            } catch (RuntimeException e) {
                // Loading succeeded, so this is a server-side failure such as a command map change.
                this.logger.log(Level.SEVERE, "Could not apply '" + module.id() + "'", e);
                failed.add(module.id());
                // Whatever the module registered before it failed is taken down with it.
                this.running.remove(module);
                try {
                    module.disable();
                } catch (RuntimeException disableError) {
                    this.logger.log(Level.SEVERE, "Could not disable '" + module.id() + "' after it failed", disableError);
                }
            }
        }
        return failed;
    }

    private boolean wanted(GigaModule module, SharedConfigs configs) {
        return !module.canBeDisabled() || configs.config().boolOr("modules." + module.id(), true);
    }

    /**
     * Returns the running modules that {@code config.yml} can switch off, for the statistics.
     *
     * @return the ids of the modules, in start order
     */
    public @NotNull List<String> runningIds() {
        return this.modules.stream().filter(this.running::contains).filter(GigaModule::canBeDisabled)
                .map(GigaModule::id).toList();
    }

    /**
     * Finds a module by its id.
     *
     * @param id the id, such as {@code chat}
     * @return the module, or {@code null} if none has this id
     */
    public @Nullable GigaModule byId(@NotNull String id) {
        for (final GigaModule module : this.modules) {
            if (module.id().equals(id)) return module;
        }
        return null;
    }

    /**
     * Tells whether a module runs. Safe from any thread.
     *
     * @param module the module
     * @return {@code true} once it started and until it stops
     */
    public boolean isRunning(@NotNull GigaModule module) {
        return this.running.contains(module);
    }

    /**
     * Stops every running module, in reverse start order.
     */
    public synchronized void disableAll() {
        for (final GigaModule module : this.modules.reversed()) {
            if (!this.running.remove(module)) continue;
            try {
                module.disable();
            } catch (RuntimeException e) {
                this.logger.log(Level.SEVERE, "Could not stop module '" + module.id() + "'", e);
            }
        }
    }

    private void log(String id, RuntimeException e) {
        if (e instanceof ConfigException) {
            this.logger.severe("Could not load '" + id + "': " + e.getMessage());
        } else {
            this.logger.log(Level.SEVERE, "Could not load '" + id + "'", e);
        }
    }
}
