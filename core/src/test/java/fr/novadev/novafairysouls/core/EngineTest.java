package fr.novadev.novafairysouls.core;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.storage.Storage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class EngineTest {

    private static final String SOUL = "difficulty: hard\n"
            + "challenges: [{type: quiz, questions: [{text: a, answer: b}]}]\n"
            + "limits: {time-seconds: 10, max-attempts: 3, cooldown-seconds: 5, on-timeout: COUNT, on-disconnect: IGNORE, fail-rewards: 2}\n"
            + "rewards:\n"
            + "  - {type: command, value: ok}\n"
            + "  - {type: command, value: vite, max-seconds: 2}\n"
            + "  - {type: command, value: facile, difficulties: [easy]}\n"
            + "  - {type: command, value: rate, when: fail}\n";

    @TempDir
    File folder;
    private final UUID player = UUID.randomUUID();
    private final List<String> events = new CopyOnWriteArrayList<>();
    private final List<String> rewards = new CopyOnWriteArrayList<>();
    private volatile String owner = "o";
    private volatile boolean online = true;
    private long now = 1000000;
    private Engine engine;

    private final Platform platform = new Platform() {
        public String owner(UUID id) { return owner; }
        public void run(UUID id, Runnable task, Runnable offline) { (online ? task : offline).run(); }
        public boolean condition(UUID id, Params condition) { return condition.text("type", "").equals("yes"); }
        public void render(Session session) { }
        public void time(Session session, long left) { }
        public void close(Session session) { }
        public void feedback(UUID id, Challenge.Text text) { events.add(text.key); }
        public void reward(UUID id, Params reward, Object[] args) { rewards.add(reward.text("value", "")); }
        public void event(UUID id, String type, String soul, String value) { }
        public void save(UUID id) { events.add("save"); }
        public void alert(String message) { events.add("alert"); }
        public void error(String message, Throwable error) { throw new AssertionError(message, error); }
    };

    @BeforeEach
    void open() throws Exception {
        File souls = new File(folder, "souls");
        Files.createDirectories(souls.toPath());
        write("a", SOUL);
        write("b", "conditions: [{type: any, conditions: [{type: soul, name: a}, {type: no}]}]\n");
        engine = engine();
    }

    private void write(String id, String text) throws Exception {
        Files.write(new File(folder, "souls/" + id + ".yml").toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private Engine engine() throws Exception {
        Config config = new Config(folder, name -> new ByteArrayInputStream(new byte[0]));
        Storage storage = Storage.open(new Params(Collections.<String, Object>singletonMap("type", "YAML"), null), folder);
        Engine created = new Engine(platform, storage, config, () -> now);
        created.load(player, owner, "Joueur");
        settle(created);
        return created;
    }

    @AfterEach
    void close() {
        engine.shutdown();
    }

    private static void settle(Engine engine) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        engine.getTop("wins", 1, ranks -> latch.countDown());
        assertTrue(latch.await(5, TimeUnit.SECONDS));
    }

    private void play(String answer) throws Exception {
        engine.start(player, engine.config().souls.get("a"));
        engine.act(player, challenge -> challenge.answer(answer));
        settle(engine);
    }

    @Test
    void successGivesMatchingRewardsOnce() throws Exception {
        play("b");
        assertEquals(java.util.Arrays.asList("ok", "vite"), rewards);
        play("b");
        assertTrue(events.contains("already"));
        assertEquals(2, rewards.size());
        assertEquals(1, engine.getStats(player).collected);
        assertEquals(50, engine.getStats(player).percentage());
        engine.start(player, engine.config().souls.get("b"));
        settle(engine);
        assertEquals(100, engine.getStats(player).percentage());
    }

    @Test
    void lockedUntilConditionIsMet() {
        engine.start(player, engine.config().souls.get("b"));
        assertEquals("locked", events.get(events.size() - 1));
    }

    @Test
    void failuresCooldownAndMaximum() throws Exception {
        for (int i = 0; i < 3; i++) {
            play("x");
            play("x");
            assertEquals(i < 2 ? "cooldown" : "no-attempts", events.get(events.size() - 1));
            now += 6000;
        }
        assertEquals(java.util.Arrays.asList("rate", "rate"), rewards);
        play("b");
        assertEquals("no-attempts", events.get(events.size() - 1));
    }

    @Test
    void timeoutAndDisconnectFollowTheirPolicy() throws Exception {
        engine.start(player, engine.config().souls.get("a"));
        engine.disconnect(player);
        assertEquals(0, engine.getStats(player).attempts);
        engine.start(player, engine.config().souls.get("a"));
        now += 11000;
        engine.tick(engine.session(player));
        assertNull(engine.session(player));
        assertEquals(1, engine.getStats(player).attempts);
        assertTrue(rewards.isEmpty());
    }

    @Test
    void rewardsWaitForAnAbsentPlayer() throws Exception {
        engine.start(player, engine.config().souls.get("a"));
        online = false;
        engine.act(player, challenge -> challenge.answer("b"));
        settle(engine);
        assertTrue(rewards.isEmpty());
        engine.shutdown();
        online = true;
        engine = engine();
        settle(engine);
        assertEquals(java.util.Arrays.asList("ok", "vite"), rewards);
        engine.load(player, owner, "Joueur");
        settle(engine);
        assertEquals(2, rewards.size());
    }

    @Test
    void crashDuringDeliveryIsNeverSilent() throws Exception {
        play("b");
        assertTrue(events.contains("save"));
        engine.shutdown();
        try (Storage storage = Storage.open(new Params(Collections.<String, Object>singletonMap("type", "YAML"), null), folder)) {
            assertTrue(storage.state("o", "a", 1, 2));
        }
        rewards.clear();
        engine = engine();
        settle(engine);
        assertTrue(events.contains("alert") && rewards.isEmpty());
        List<Boolean> done = new CopyOnWriteArrayList<>();
        engine.adminRedeliver(player, owner, "a", done::add);
        engine.adminRedeliver(player, owner, "a", done::add);
        settle(engine);
        assertEquals(java.util.Arrays.asList(true, false), done);
        assertEquals(java.util.Arrays.asList("ok", "vite"), rewards);
    }

    @Test
    void incompleteChallengeNeverStarts() throws Exception {
        java.util.Map<String, Object> raw = new java.util.HashMap<>(engine.config().souls.get("a").raw());
        raw.put("challenges", java.util.Arrays.asList(Collections.singletonMap("type", "memory"), Collections.singletonMap("type", "blocks")));
        engine.start(player, new Soul("a", raw));
        settle(engine);
        assertTrue(events.contains("alert") && events.contains("not-ready"));
        assertNull(engine.session(player));
        assertEquals(0, engine.getStats(player).attempts);
    }

    @Test
    void trialLeavesNoTrace() throws Exception {
        engine.start(player, engine.config().souls.get("a"), true);
        engine.act(player, challenge -> challenge.answer("b"));
        settle(engine);
        assertTrue(events.contains("trial") && rewards.isEmpty());
        assertEquals(0, engine.getStats(player).attempts);
        assertEquals(0, engine.getStats(player).collected);
    }

    @Test
    void profilesAreSeparate() throws Exception {
        play("b");
        engine.disconnect(player);
        owner = "autre";
        engine.load(player, owner, "Joueur");
        settle(engine);
        assertEquals(0, engine.getStats(player).collected);
        assertEquals(1, engine.getOwnerStats("o").collected);
        List<Boolean> given = new ArrayList<>();
        engine.adminGive(player, owner, engine.config().souls.get("a"), false, given::add);
        engine.adminGive(player, owner, engine.config().souls.get("a"), true, given::add);
        settle(engine);
        assertEquals(java.util.Arrays.asList(true, false), given);
        assertEquals(2, rewards.size());
        engine.adminReset(owner, null, () -> { });
        settle(engine);
        assertEquals(0, engine.getStats(player).collected);
    }
}
