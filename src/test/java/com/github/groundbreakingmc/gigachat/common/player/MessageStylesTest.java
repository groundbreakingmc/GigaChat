package com.github.groundbreakingmc.gigachat.common.player;

import com.github.groundbreakingmc.gigachat.Stubs;
import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MessageStylesTest {

    private static final MessageStyles.GroupStyle ADMIN = new MessageStyles.GroupStyle("group.admin",
            new Look("red", "bold", "$#000000"));
    private static final MessageStyles.GroupStyle VIP = new MessageStyles.GroupStyle("group.vip",
            new Look("gold", null, null));

    private final PlayerDataStore players = new PlayerDataStore(Logger.getLogger("test"), new NoStorage());
    private final MessageStyles styles = new MessageStyles(this.players);

    @TempDir
    Path folder;

    @Test
    void takesEachUnsetPartFromTheFirstGroup() {
        this.styles.groups(List.of(ADMIN, VIP));
        final Player admin = Stubs.player("Admin", "group.admin", "group.vip");
        assertEquals("red bold $#000000", this.styles.of(admin));
        this.styles.set(admin, new Look("#ff5555-#5555ff", null, null));
        assertEquals("#ff5555-#5555ff bold $#000000", this.styles.of(admin));

        final Player vip = Stubs.player("Vip", "group.vip");
        this.styles.set(vip, new Look(null, "italic", null));
        assertEquals("gold italic", this.styles.of(vip));
        assertEquals("italic", this.styles.of(vip, List.of()));
        assertEquals("red italic $#000000", this.styles.of(vip, List.of(new MessageStyles.GroupStyle("group.vip",
                ADMIN.look()))));
        assertEquals("", this.styles.of(Stubs.player("Nobody")));
    }

    @Test
    void cachesTheJoinedLookUntilAPartChanges() {
        this.styles.groups(List.of(ADMIN));
        final Player player = Stubs.player("Alex", "group.admin");
        this.styles.set(player, new Look("gold", null, null));
        final String first = this.styles.of(player);
        assertEquals("gold bold $#000000", first);
        assertSame(first, this.styles.of(player));

        this.styles.set(player, this.styles.own(player).with(StylePart.SHADOW, "$#111111:80"));
        assertEquals("gold bold $#111111:80", this.styles.of(player));
        assertEquals(new Look("gold", null, "$#111111:80"), this.styles.own(player));

        this.styles.set(player, Look.NONE);
        assertSame(ADMIN.style(), this.styles.of(player));
    }

    @Test
    void reloadedGroupsReplaceTheCachedLook() {
        this.styles.groups(List.of(ADMIN));
        final Player player = Stubs.player("Alex", "group.admin");
        this.styles.set(player, new Look("gold", null, null));
        final String before = this.styles.of(player);
        this.styles.groups(List.of(new MessageStyles.GroupStyle("group.admin", new Look(null, "italic", null))));
        final String after = this.styles.of(player);
        assertNotSame(before, after);
        assertEquals("gold italic", after);
    }

    @Test
    void showsPartsThatStorageAddsLater() {
        final Player player = Stubs.player("Alex");
        this.players.get(player).set(PlayerSetting.MESSAGE_COLOR, "gold");
        assertEquals("gold", this.styles.of(player));
        this.players.get(player).merge(new StoredPlayer(Set.of(), Set.of(), Set.of(),
                Map.of(PlayerSetting.MESSAGE_DECORATIONS, "bold"), Set.of()));
        assertEquals("gold bold", this.styles.of(player));
    }

    @Test
    void loadsGroupStylesWithAnyOfTheParts() throws IOException {
        final Path file = this.folder.resolve("colors.yml");
        Files.writeString(file, """
                group-styles:
                  - permission: group.admin
                    color: '&C'
                    style: 'bold &o'
                    shadow: '$000000:80'
                  - permission: group.vip
                    color: 'gold-yellow'
                """);
        final var groups = Objects.requireNonNull(MessageStyles.loadGroups(YamlFiles.load(file.toFile()), "colors.yml",
                "group-styles"));
        assertEquals(new Look("red", "bold italic", "$#000000:80"), groups.get(0).look());
        assertEquals("red bold italic $#000000:80", groups.get(0).style());
        assertEquals(new Look("#ffaa00-#ffff55", null, null), groups.get(1).look());
    }

    @Test
    void refusesGroupStylesThatCannotBeUsed() throws IOException {
        for (final String entry : List.of("color: 'bold'", "style: 'gold'", "shadow: '#000000'", "color: ''")) {
            final Path file = this.folder.resolve("colors.yml");
            Files.writeString(file, "group-styles:\n  - permission: group.vip\n    " + entry + "\n");
            assertThrows(ConfigException.class, () -> MessageStyles.loadGroups(YamlFiles.load(file.toFile()),
                    "colors.yml", "group-styles"), entry);
        }
    }

    /** Storage that holds nothing: data is created empty and changes are dropped. */
    private static final class NoStorage implements PlayerStorage {

        @Override
        public @NotNull CompletableFuture<StoredPlayer> load(@NotNull UUID playerId) {
            return CompletableFuture.completedFuture(StoredPlayer.EMPTY);
        }

        @Override
        public void close() {
        }

        @Override
        public void ignoreChanged(@NotNull UUID owner, @NotNull IgnoreScope scope, @NotNull UUID target, boolean ignored) {
        }

        @Override
        public void flagChanged(@NotNull UUID owner, @NotNull PlayerFlag flag, boolean enabled) {
        }

        @Override
        public void settingChanged(@NotNull UUID owner, @NotNull PlayerSetting setting, @Nullable String value) {
        }

        @Override
        public void spyChanged(@NotNull UUID owner, @NotNull String channel, boolean spying) {
        }
    }
}
