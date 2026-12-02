package com.github.groundbreakingmc.gigachat.chatgame;

import com.github.groundbreakingmc.gigachat.common.schedule.AnnouncementTimes;
import com.github.groundbreakingmc.gigachat.GigaChat;
import com.github.groundbreakingmc.gigachat.common.config.Durations;
import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.gigachat.common.config.SharedConfigs;
import com.github.groundbreakingmc.gigachat.common.config.Sounds;
import com.github.groundbreakingmc.gigachat.common.config.Texts;
import com.github.groundbreakingmc.gigachat.common.config.YamlFiles;
import com.github.groundbreakingmc.gigachat.common.module.GigaModule;
import com.github.groundbreakingmc.gikymessage.ResolverFactory;
import com.github.groundbreakingmc.gikymessage.Text;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.scheduler.PluginScheduler;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * A question in chat every few minutes, from the list in chatgame.yml. The first correct answer
 * wins and gets one of the configured rewards.
 *
 * <p>Answers are read from chat messages that were sent, after GigaChat's checks; a message a
 * filter stopped does not count.
 */
public final class ChatGameModule implements GigaModule, Listener {

    private static final String FILE = "chatgame.yml";
    private static final double VERSION = 1.0;
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private final Plugin plugin;
    private final PluginScheduler scheduler;
    private final AnnouncementTimes times;
    private final AtomicReference<Round> round = new AtomicReference<>();
    private volatile Settings settings;
    /** The last question asked, so the next one differs; only the timer thread uses it. */
    private int lastQuestion = -1;
    private @Nullable PluginScheduler.Task timer;
    /** The round that waits for announcements to be far enough away. */
    private @Nullable PluginScheduler.Task waiting;
    private boolean listening;

    /**
     * Creates the module. It does nothing until {@link #load} is applied.
     *
     * @param plugin the plugin that owns the module's listeners, commands and files, and holds the shared services
     */
    public ChatGameModule(@NotNull GigaChat plugin) {
        this.plugin = plugin;
        this.scheduler = plugin.scheduler();
        this.times = plugin.announcementTimes();
    }

    @Override
    public @NotNull String id() {
        return "chatgame";
    }

    @Override
    public @NotNull Runnable load(@NotNull SharedConfigs configs) {
        final Settings loaded = Settings.load(configs);
        return () -> {
            this.settings = loaded;
            this.round.set(null);
            this.lastQuestion = -1;
            this.stopTimer();
            this.startTimer(loaded.intervalMillis());
            if (!this.listening) {
                Bukkit.getPluginManager().registerEvents(this, this.plugin);
                this.listening = true;
            }
        };
    }

    @Override
    public void disable() {
        this.stopTimer();
        this.round.set(null);
        HandlerList.unregisterAll(this);
        this.listening = false;
    }

    private synchronized void startTimer(long intervalMillis) {
        this.timer = this.scheduler.asyncTimer(task -> this.roundDue(), intervalMillis, intervalMillis,
                TimeUnit.MILLISECONDS);
    }

    private synchronized void stopTimer() {
        if (this.timer != null) this.timer.cancel();
        if (this.waiting != null) this.waiting.cancel();
        this.timer = null;
        this.waiting = null;
    }

    /**
     * Brings an answer to the form answers are compared in: lower case, single spaces, е for ё.
     *
     * @param answer what was written
     * @return the answer to compare
     */
    static @NotNull String normalize(@NotNull String answer) {
        return SPACES.matcher(answer.trim().toLowerCase(Locale.ROOT).replace('ё', 'е')).replaceAll(" ");
    }

    /**
     * Starts a round now, or once announcements are far enough away. After waiting it checks
     * again: a broadcast may have come in the meantime. At most one round waits.
     */
    private synchronized void roundDue() {
        // The module was turned off while this call was on its way.
        if (this.timer == null) return;
        if (this.waiting != null) this.waiting.cancel();
        this.waiting = null;
        final long wait = this.times.waitFor(System.currentTimeMillis(), this.settings.announcementGap());
        if (wait > 0) {
            this.waiting = this.scheduler.asyncLater(this::roundDue, wait, TimeUnit.MILLISECONDS);
        } else {
            this.startRoundLogged();
        }
    }

    private void startRoundLogged() {
        // Whether a timer survives an exception is up to the server, so none may escape.
        try {
            this.startRound();
        } catch (RuntimeException e) {
            this.plugin.getLogger().log(Level.SEVERE, "Could not start a chat game", e);
        }
    }

    private void startRound() {
        final Settings settings = this.settings;
        final List<Question> questions = settings.questions();
        if (Bukkit.getOnlinePlayers().size() < settings.minPlayers() || questions.isEmpty()) return;

        final int index = nextIndex(questions.size(), this.lastQuestion);
        this.lastQuestion = index;
        final Round round = new Round(questions.get(index), "");
        this.round.set(round);
        this.scheduler.asyncLater(() -> {
            // Only this round expires; a newer one or a won one is left alone.
            if (this.round.compareAndSet(round, null)) {
                this.announce(settings.expired().render(round), settings.expiredSound());
            }
        }, settings.timeLimitMillis(), TimeUnit.MILLISECONDS);
        this.announce(settings.asked().render(round), settings.questionSound());
    }

    /** A random index other than the last one, when there is a choice. */
    private static int nextIndex(int size, int last) {
        if (size == 1) return 0;
        if (last < 0) return ThreadLocalRandom.current().nextInt(size);
        final int index = ThreadLocalRandom.current().nextInt(size - 1);
        return index >= last ? index + 1 : index;
    }

    /** Tells everyone, the console included. */
    private void announce(Component message, @Nullable Sound sound) {
        Bukkit.getServer().sendMessage(message);
        if (sound == null) return;
        for (final Player player : Bukkit.getOnlinePlayers()) player.playSound(sound);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onChat(AsyncChatEvent event) {
        final Round round = this.round.get();
        if (round == null) return;
        final String answer = normalize(PlainTextComponentSerializer.plainText().serialize(event.message()));
        if (!round.question().answers().contains(answer)) return;
        // The first correct answer takes the round; a simultaneous second one finds it gone.
        if (!this.round.compareAndSet(round, null)) return;

        final String name = event.getPlayer().getName();
        final Settings settings = this.settings;
        this.announce(settings.won().render(round.withWinner(name)), settings.wonSound());
        final Reward reward = settings.reward();
        if (reward == null) return;
        this.scheduler.global(() -> {
            for (final String command : reward.commands()) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.replace("{name}", name));
            }
        });
    }

    /**
     * A question of chatgame.yml.
     *
     * @param text    the question as players see it
     * @param shown   the answer shown as {@code {answer}}, as written in the file
     * @param answers every answer that wins, {@link #normalize normalized}
     */
    record Question(Component text, String shown, Set<String> answers) {
    }

    /**
     * One round: the render context of the game messages.
     *
     * @param question what was asked
     * @param winner   who won, empty until someone does
     */
    record Round(Question question, String winner) {

        Round withWinner(String winner) {
            return new Round(this.question, winner);
        }

        static final ResolverFactory<Round> PLACEHOLDERS = key -> switch (key) {
            case "question" -> (round, value) -> value.component(round.question().text());
            case "answer" -> (round, value) -> value.text(round.question().shown());
            case "name" -> (round, value) -> value.text(round.winner());
            default -> null;
        };
    }

    /**
     * Rewards given together.
     *
     * @param weight   how likely they are compared with the other rewards
     * @param commands console commands, with {@code {name}} for the winner
     */
    record Reward(int weight, List<String> commands) {
    }

    private record Settings(long intervalMillis, long timeLimitMillis, long announcementGap, int minPlayers,
                            List<Question> questions, List<Reward> rewards, int totalWeight,
                            @Nullable Sound questionSound, @Nullable Sound wonSound, @Nullable Sound expiredSound,
                            Text<Round> asked, Text<Round> won, Text<Round> expired) {

        /** One reward chosen by weight, or {@code null} when there are none. */
        @Nullable Reward reward() {
            if (this.rewards.isEmpty()) return null;
            int roll = ThreadLocalRandom.current().nextInt(this.totalWeight);
            for (final Reward reward : this.rewards) {
                roll -= reward.weight();
                if (roll < 0) return reward;
            }
            return this.rewards.getLast();
        }

        static Settings load(SharedConfigs configs) {
            final Config config = configs.files().get(FILE, VERSION);
            final long interval = Durations.millis(config, FILE, "interval", "10m");
            final long timeLimit = Durations.millis(config, FILE, "time-limit", "1m");
            if (interval <= 0) throw new ConfigException(FILE, "interval", "must be longer than 0");
            if (timeLimit <= 0 || timeLimit >= interval) {
                throw new ConfigException(FILE, "time-limit", "must be longer than 0 and shorter than interval");
            }

            final List<Reward> rewards = rewards(config);
            final Texts texts = configs.messageTexts();
            return new Settings(interval, timeLimit, Durations.millis(config, FILE, "announcement-gap", "30s"),
                    config.intOr("min-players", 2),
                    questions(config), rewards, rewards.stream().mapToInt(Reward::weight).sum(),
                    Sounds.parse(FILE, "sounds.question", config.strOr("sounds.question", null)),
                    Sounds.parse(FILE, "sounds.won", config.strOr("sounds.won", null)),
                    Sounds.parse(FILE, "sounds.expired", config.strOr("sounds.expired", null)),
                    texts.text("chatgame.question", Round.PLACEHOLDERS),
                    texts.text("chatgame.won", Round.PLACEHOLDERS),
                    texts.text("chatgame.expired", Round.PLACEHOLDERS));
        }

        private static List<Question> questions(Config config) {
            final List<Config> entries = config.sectionListOr("questions", List.of());
            final List<Question> questions = new ArrayList<>(entries.size());
            for (int i = 0; i < entries.size(); i++) {
                final Config entry = entries.get(i);
                final String path = "questions[" + i + "]";
                final List<String> written = entry.strListOr("answers", List.of()).stream()
                        .filter(answer -> !answer.isBlank()).toList();
                if (written.isEmpty()) throw new ConfigException(FILE, path + ".answers", "must list at least one answer");
                final Component text = new Texts(FILE + ", " + path, entry).component("question");
                questions.add(new Question(text, written.getFirst().trim(),
                        Set.copyOf(written.stream().map(ChatGameModule::normalize).toList())));
            }
            return List.copyOf(questions);
        }

        private static List<Reward> rewards(Config config) {
            final List<Config> entries = config.sectionListOr("rewards", List.of());
            final List<Reward> rewards = new ArrayList<>(entries.size());
            for (int i = 0; i < entries.size(); i++) {
                final int weight = entries.get(i).intOr("weight", 1);
                if (weight <= 0) throw new ConfigException(FILE, "rewards[" + i + "].weight", "must be positive");
                rewards.add(new Reward(weight, entries.get(i).strListOr("commands", List.of())));
            }
            return List.copyOf(rewards);
        }
    }
}
