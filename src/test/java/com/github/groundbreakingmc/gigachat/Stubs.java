package com.github.groundbreakingmc.gigachat;

import com.github.groundbreakingmc.gigachat.common.text.Integrations;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.config.SerializerRegistry;
import com.github.groundbreakingmc.mylib.config.source.bukkit.BukkitYamlSource;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Stand-ins for server objects, so the logic can be tested without a server. Only the methods
 * the tested code calls answer; every other method returns a zero value.
 */
public final class Stubs {

    private Stubs() {
    }

    /** A player with a name and the given permissions. */
    public static Player player(String name, String... permissions) {
        final UUID id = UUID.nameUUIDFromBytes(name.getBytes());
        final Set<String> granted = Set.of(permissions);
        return (Player) Proxy.newProxyInstance(Stubs.class.getClassLoader(), new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "getUniqueId" -> id;
                    case "isOnline" -> true;
                    case "hasPermission" -> args[0] instanceof String permission && granted.contains(permission);
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "Player[" + name + "]";
                    default -> zero(method.getReturnType());
                });
    }

    /**
     * A plugin whose folder is the given one, whose jar resources come from the main resources and
     * whose server has no other plugins.
     */
    public static Plugin plugin(File dataFolder) {
        final Logger logger = Logger.getLogger("GigaChat-test");
        final Server server = bareServer();
        return (Plugin) Proxy.newProxyInstance(Stubs.class.getClassLoader(), new Class<?>[]{Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getDataFolder" -> dataFolder;
                    case "getServer" -> server;
                    case "getResource" -> Stubs.class.getClassLoader().getResourceAsStream((String) args[0]);
                    case "getLogger" -> logger;
                    case "getName" -> "GigaChat";
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "Plugin[GigaChat]";
                    default -> zero(method.getReturnType());
                });
    }

    /** A config with the given YAML. */
    public static Config config(String yaml) {
        try {
            return new Config(BukkitYamlSource.load(new StringReader(yaml)), new SerializerRegistry());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Integrations without Vault, LuckPerms or PlaceholderAPI, as on a bare server. */
    public static Integrations noIntegrations() {
        final Server server = bareServer();
        return Integrations.detect(stub(Plugin.class, method -> method.equals("getServer") ? server : null));
    }

    /** A server whose plugin manager knows no plugins. */
    private static Server bareServer() {
        final PluginManager plugins = stub(PluginManager.class, method -> null);
        return stub(Server.class, method -> method.equals("getPluginManager") ? plugins : null);
    }

    /** An object whose methods return what {@code answer} gives for their name, or a zero value. */
    private static <T> T stub(Class<T> type, Function<String, Object> answer) {
        return type.cast(Proxy.newProxyInstance(Stubs.class.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> {
                    final Object value = answer.apply(method.getName());
                    return value != null ? value : zero(method.getReturnType());
                }));
    }

    private static Object zero(Class<?> type) {
        if (!type.isPrimitive() || type == void.class) return null;
        if (type == boolean.class) return false;
        if (type == char.class) return '\0';
        if (type == long.class) return 0L;
        if (type == float.class) return 0f;
        if (type == double.class) return 0d;
        return 0;
    }
}
