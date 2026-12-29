package fr.novadev.novafairysouls.core;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.FairySoulsAPI;
import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.challenges.Challenges;
import fr.novadev.novafairysouls.storage.PlayerData;
import fr.novadev.novafairysouls.storage.PlayerData.Change;
import fr.novadev.novafairysouls.storage.PlayerData.Change.Kind;
import fr.novadev.novafairysouls.storage.PlayerData.Claim;
import fr.novadev.novafairysouls.storage.Storage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/** Règles du plugin : parties, limites, conditions, récompenses et statistiques. */
public final class Engine implements FairySoulsAPI {

    private interface Io {
        void run() throws Exception;
    }

    public final Challenges challenges = new Challenges(() -> config().questions);
    private final Platform platform;
    private final Storage storage;
    private final LongSupplier clock;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final Map<String, PlayerData> data = new ConcurrentHashMap<>();
    /** Récompenses marquées données mais pas encore remises : { propriétaire, soul }. */
    private final Set<List<String>> delivering = ConcurrentHashMap.newKeySet();
    private volatile Config config;
    private volatile Thread ioThread;
    private final ExecutorService io = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "NovaFairySouls-stockage");
        ioThread = thread;
        return thread;
    });

    public Engine(Platform platform, Storage storage, Config config, LongSupplier clock) {
        this.platform = platform;
        this.storage = storage;
        this.config = config;
        this.clock = clock;
    }

    public Config config() {
        return config;
    }

    public void config(Config loaded) {
        config = loaded;
    }

    private void io(String action, Io task) {
        Runnable safe = () -> {
            try {
                task.run();
            } catch (Exception error) {
                platform.error("Stockage : " + action, error);
            }
        };
        if (Thread.currentThread() == ioThread)
            safe.run();
        else
            io.execute(safe);
    }

    // ---------------------------------------------------------------- données

    /** Charge les données, puis donne les récompenses restées en attente. {@code player} peut être null (autre profil). */
    public void load(UUID player, String owner, String name) {
        io("chargement de " + owner, () -> {
            storage.name(owner, name);
            PlayerData loaded = storage.load(owner);
            data.put(owner, loaded);
            for (Map.Entry<String, Claim> claim : loaded.claims.entrySet())
                if (claim.getValue().state == Claim.GIVING && !delivering.contains(java.util.Arrays.asList(owner, claim.getKey())))
                    crashed(owner, name, claim.getKey(), claim);
            if (player == null)
                return;
            platform.run(player, () -> {
                for (Map.Entry<String, Claim> claim : loaded.claims.entrySet())
                    if (claim.getValue().state == Claim.PENDING)
                        deliver(player, owner, claim.getKey(), claim.getValue());
            }, () -> data.remove(owner));
        });
    }

    /** Le serveur a planté pendant la remise : impossible de savoir ce que le joueur a gardé, c'est un réglage qui décide. */
    private void crashed(String owner, String name, String soul, Map.Entry<String, Claim> claim) throws Exception {
        if (config.main.text("rewards-after-crash", "HOLD").equalsIgnoreCase("GIVE")) {
            if (storage.state(owner, soul, Claim.GIVING, Claim.PENDING))
                claim.setValue(claim.getValue().state(Claim.PENDING));
        } else {
            platform.alert("Le serveur s'est arrêté pendant la remise des récompenses de « " + soul + " » à " + name
                    + ". S'il ne les a pas reçues : /fairysouls redeliver <joueur> " + soul);
        }
    }

    /** Passe par le fil de stockage : un déchargement ne peut pas doubler le chargement qui le précède. */
    public void unload(String owner) {
        io("déchargement de " + owner, () -> data.remove(owner));
    }

    private PlayerData dataOf(UUID player) {
        String owner = platform.owner(player);
        return owner == null ? null : data.get(owner);
    }

    private void record(String owner, List<Change> changes, HistoryEntry entry) {
        PlayerData loaded = data.get(owner);
        if (loaded != null)
            loaded.apply(changes, entry);
        io("enregistrement de " + owner, () -> storage.record(owner, changes, entry));
    }

    // ---------------------------------------------------------------- parties

    public Session session(UUID player) {
        return sessions.get(player);
    }

    /** Clic sur une Fairy Soul : lance le défi, rouvre celui en cours, ou explique pourquoi c'est impossible. */
    public void start(UUID player, Soul soul) {
        start(player, soul, false);
    }

    /** @param trial essai d'un administrateur, sans condition ni limite de tentatives ; rien n'est enregistré ni donné */
    public void start(UUID player, Soul soul, boolean trial) {
        Session current = sessions.get(player);
        if (current != null) {
            if (current.soul.id.equals(soul.id))
                platform.render(current);
            else
                say(player, "busy", "soul", current.soul.name());
            return;
        }
        String owner = platform.owner(player);
        PlayerData own = owner == null ? null : data.get(owner);
        if (own == null) {
            say(player, "loading");
            return;
        }
        Config now = config;
        Params limits = now.limits(soul);
        if (!trial && refused(player, soul, own, now, limits))
            return;
        List<Params> stages = soul.params().list("challenges");
        // Tous les défis d'un coup : le joueur ne doit pas découvrir au troisième qu'il manque un réglage.
        for (Params stage : stages)
            try {
                challenges.create(stage.text("type", "?"), now.challenge(soul, stage), new Random());
            } catch (IllegalArgumentException incomplete) {
                platform.alert("Fairy Soul « " + soul.id + " » mal réglée : " + incomplete.getMessage() + ". Pour corriger : /fs edit " + soul.id);
                say(player, "not-ready");
                return;
            }
        Session session = new Session(player, owner, soul, limits, limit(now, soul, limits, stages), stages, clock.getAsLong(), trial);
        sessions.put(player, session);
        say(player, "started", "soul", soul.name(), "seconds", session.limit / 1000);
        platform.event(player, "START", soul.id, "");
        if (session.stages.isEmpty())
            finish(session, "SUCCESS");
        else
            nextStage(session);
    }

    /** Vrai, avec un message, si le joueur ne peut pas jouer maintenant. */
    private boolean refused(UUID player, Soul soul, PlayerData own, Config now, Params limits) {
        if (!soul.enabled()) {
            say(player, "disabled");
            return true;
        }
        boolean collected = own.claims.containsKey(soul.id);
        if (collected && !limits.flag("replay-after-success", false)) {
            say(player, "already", "soul", soul.name());
            return true;
        }
        Params missing = missing(player, own, now.category(soul).list("conditions"));
        if (missing == null)
            missing = missing(player, own, soul.params().list("conditions"));
        if (missing != null) {
            say(player, "locked", "reason", missing.text("message", "@condition." + missing.text("type", "?")),
                    "value", missing.text("value", ""), "name", missing.text("name", ""));
            return true;
        }
        int maximum = limits.number("max-attempts", 0);
        if (!collected && maximum > 0 && own.value("attempts:" + soul.id) >= maximum) {
            say(player, "no-attempts", "max", maximum);
            return true;
        }
        if (!collected && !limits.flag("retry-after-fail", true) && own.value("fails:" + soul.id) > 0) {
            say(player, "no-retry");
            return true;
        }
        long wait = own.value("last:" + soul.id) + limits.number("cooldown-seconds", 0) * 1000L - clock.getAsLong();
        if (own.value("last:" + soul.id) > 0 && wait > 0) {
            say(player, "cooldown", "seconds", (wait + 999) / 1000);
            return true;
        }
        return false;
    }

    /** Temps fixé par la soul, sinon somme du temps prévu pour chacun de ses défis. En millisecondes, 0 = illimité. */
    private static long limit(Config config, Soul soul, Params limits, List<Params> stages) {
        long general = Math.max(0, limits.number("time-seconds", 0)) * 1000L;
        if (soul.params().get("limits.time-seconds") != null || general == 0)
            return general;
        long sum = 0;
        for (Params stage : stages)
            sum += Math.max(1, config.challenge(soul, stage).number("time-seconds", (int) (general / 1000))) * 1000L;
        return sum;
    }

    private void nextStage(Session session) {
        session.stage++;
        long now = clock.getAsLong();
        session.stageStart = now;
        guard(session, () -> {
            Params params = config.challenge(session.soul, session.stages.get(session.stage));
            session.challenge = challenges.create(session.type(), params, new Random());
            say(session.player, "stage", "stage", session.stage + 1, "stages", session.stages.size(), "type", "@types." + session.type());
            session.challenge.start(now);
        });
    }

    /** Transmet une action du joueur (clic, réponse...) à son défi. */
    public void act(UUID player, Consumer<Challenge> action) {
        Session session = sessions.get(player);
        if (session != null)
            guard(session, () -> action.accept(session.challenge));
    }

    public void click(UUID player, int slot) {
        act(player, challenge -> challenge.click(slot, clock.getAsLong()));
    }

    /** À appeler dix fois par seconde pour chaque partie. */
    public void tick(Session session) {
        if (sessions.get(session.player) != session)
            return;
        long now = clock.getAsLong();
        long left = session.limit == 0 ? -1 : session.start + session.limit - now;
        if (session.limit > 0 && left <= 0) {
            finish(session, "TIMEOUT");
            return;
        }
        platform.time(session, left);
        guard(session, () -> session.challenge.tick(now));
    }

    /** Exécute du code de défi, puis applique son résultat. Un défi en erreur est annulé sans compter. */
    private void guard(Session session, Runnable action) {
        try {
            action.run();
            for (Challenge.Text text : session.challenge.takeNotices())
                platform.feedback(session.player, text);
            if (session.challenge.state() == Challenge.State.RUNNING) {
                if (session.challenge.takeChanged())
                    platform.render(session);
                return;
            }
        } catch (RuntimeException error) {
            platform.error("Défi de la Fairy Soul « " + session.soul.id + " »", error);
            if (sessions.remove(session.player, session))
                platform.close(session);
            say(session.player, "error");
            return;
        }
        boolean won = session.challenge.state() == Challenge.State.WON;
        String game = "game:" + session.type() + ":";
        List<Change> changes = new ArrayList<>();
        changes.add(new Change(Kind.ADD, game + (won ? "wins" : "losses"), 1));
        if (won)
            changes.add(new Change(Kind.MIN, game + "best", Math.max(1, clock.getAsLong() - session.stageStart)));
        if (!session.trial)
            record(session.owner, changes, null);
        session.scores += session.challenge.score();
        if (!won)
            finish(session, "FAIL");
        else if (session.stage + 1 < session.stages.size())
            nextStage(session);
        else
            finish(session, "SUCCESS");
    }

    public void abandon(UUID player) {
        Session session = sessions.get(player);
        if (session == null)
            say(player, "no-session");
        else
            finish(session, "ABANDON");
    }

    /** Déconnexion ou changement de profil : jamais de récompense. */
    public void disconnect(UUID player) {
        Session session = sessions.get(player);
        if (session != null)
            finish(session, "DISCONNECT");
    }

    private void finish(Session session, String result) {
        if (!sessions.remove(session.player, session))
            return;
        platform.close(session);
        boolean success = result.equals("SUCCESS");
        if (session.trial) {
            if (!result.equals("DISCONNECT"))
                say(session.player, "trial", "result", "@results." + result, "time", seconds(clock.getAsLong() - session.start));
            return;
        }
        // FAIL : compte et donne les récompenses d'échec. COUNT : compte seulement. IGNORE : comme si rien ne s'était passé.
        String policy = success || result.equals("FAIL") ? "FAIL"
                : session.limits.text("on-" + result.toLowerCase(java.util.Locale.ROOT), "FAIL").toUpperCase(java.util.Locale.ROOT);
        Soul soul = session.soul;
        long now = clock.getAsLong();
        long millis = Math.max(1, now - session.start);
        int score = session.stages.isEmpty() ? 100 : session.scores / session.stages.size();
        PlayerData own = data.get(session.owner);
        long attempts = (own == null ? 0 : own.value("attempts:" + soul.id)) + 1;
        if (!policy.equals("IGNORE")) {
            List<Change> changes = new ArrayList<>();
            changes.add(new Change(Kind.ADD, "attempts", 1));
            changes.add(new Change(Kind.ADD, "attempts:" + soul.id, 1));
            changes.add(new Change(Kind.SET, "last:" + soul.id, now));
            changes.add(new Change(Kind.ADD, success ? "wins" : "losses", 1));
            changes.add(new Change(Kind.ADD, (success ? "wins:" : "fails:") + soul.id, 1));
            if (success) {
                changes.add(new Change(Kind.ADD, "time", millis));
                changes.add(new Change(Kind.MIN, "best", millis));
                changes.add(new Change(Kind.MIN, "best:" + soul.id, millis));
            }
            record(session.owner, changes, new HistoryEntry(soul.id, result, millis, score, now));
        }
        if (result.equals("DISCONNECT"))
            return;
        Object[] args = args(soul, attempts, millis, score);
        say(session.player, result.toLowerCase(java.util.Locale.ROOT), args);
        platform.event(session.player, success ? "SUCCESS" : "FAIL", soul.id, result);
        if (!success) {
            int maximum = session.limits.number("fail-rewards", 1);
            boolean allowed = maximum <= 0 || own != null && own.value("failrewards:" + soul.id) < maximum;
            if (policy.equals("FAIL") && allowed && give(session.player, session.owner, soul, "fail", attempts, millis, score))
                record(session.owner, Collections.singletonList(new Change(Kind.ADD, "failrewards:" + soul.id, 1)), null);
        } else if (own != null && own.claims.containsKey(soul.id)) {
            give(session.player, session.owner, soul, "replay", attempts, millis, score);
        } else {
            claim(session.player, session.owner, soul, new Claim(now, attempts, millis, score, Claim.PENDING));
        }
    }

    // ---------------------------------------------------------------- récompenses

    private void claim(UUID player, String owner, Soul soul, Claim claim) {
        io("récupération de " + soul.id + " par " + owner, () -> {
            boolean first;
            try {
                first = storage.claim(owner, soul.id, claim);
            } catch (Exception error) {
                platform.run(player, () -> say(player, "error"), () -> { });
                throw error;
            }
            if (!first)
                return;
            PlayerData own = data.get(owner);
            if (own != null) {
                own.claims.put(soul.id, claim);
                own.apply(Collections.singletonList(new Change(Kind.ADD, "collected", 1)), null);
            }
            platform.run(player, () -> {
                Stats stats = getOwnerStats(owner);
                if (stats != null)
                    say(player, "collected", "soul", soul.name(), "collected", stats.collected, "total", stats.total);
                platform.event(player, "COLLECT", soul.id, "");
            }, () -> { });
            if (claim.state == Claim.PENDING)
                deliver(player, owner, soul.id, claim);
        });
    }

    /**
     * Marque « en cours » dans le stockage, donne, sauvegarde le joueur, puis marque « donné ». Si le joueur est parti ou a
     * changé de profil entre-temps, la marque est retirée et les récompenses sont données à son retour.
     */
    private void deliver(UUID player, String owner, String soulId, Claim claim) {
        Soul soul = config.souls.get(soulId);
        if (soul == null)
            return;
        List<String> key = java.util.Arrays.asList(owner, soulId);
        io("récompenses de " + soulId + " pour " + owner, () -> {
            if (!storage.state(owner, soulId, Claim.PENDING, Claim.GIVING))
                return;
            delivering.add(key);
            Runnable undo = () -> io("report des récompenses de " + soulId, () -> {
                if (delivering.remove(key))
                    storage.state(owner, soulId, Claim.GIVING, Claim.PENDING);
            });
            platform.run(player, () -> {
                if (!owner.equals(platform.owner(player))) {
                    undo.run();
                } else {
                    give(player, owner, soul, "success", claim.attempts, claim.millis, claim.score);
                    platform.save(player);
                    io("récompenses données de " + soulId, () -> {
                        try {
                            storage.state(owner, soulId, Claim.GIVING, Claim.DONE);
                        } finally {
                            delivering.remove(key);
                        }
                    });
                }
            }, undo);
        });
    }

    /** Vrai si au moins une récompense correspondait. */
    private boolean give(UUID player, String owner, Soul soul, String when, long attempts, long millis, int score) {
        Object[] args = args(soul, attempts, millis, score);
        List<Params> rewards = new ArrayList<>(soul.params().list("rewards"));
        rewards.addAll(config.main.list("global-rewards"));
        boolean any = false;
        for (Params reward : rewards) {
            List<String> levels = reward.texts("difficulties");
            if (!reward.text("when", "success").equalsIgnoreCase(when)
                    || attempts > reward.number("max-attempts", Integer.MAX_VALUE)
                    || millis > reward.decimal("max-seconds", Integer.MAX_VALUE) * 1000
                    || score < reward.number("min-score", 0)
                    || !levels.isEmpty() && !levels.contains(soul.difficulty()))
                continue;
            any = true;
            try {
                if (reward.text("type", "").equalsIgnoreCase("statistic"))
                    record(owner, Collections.singletonList(new Change(Kind.ADD, "stat:" + reward.text("name", "points"), reward.number("value", 1))), null);
                else if (reward.text("type", "").equalsIgnoreCase("event"))
                    platform.event(player, "CUSTOM", soul.id, reward.text("value", ""));
                else
                    platform.reward(player, reward, args);
            } catch (Exception error) {
                platform.error("Récompense " + reward.raw() + " de « " + soul.id + " » non donnée à " + player, error);
            }
        }
        return any;
    }

    private static Object[] args(Soul soul, long attempts, long millis, int score) {
        return new Object[]{"soul", soul.name(), "id", soul.id, "attempts", attempts, "time", seconds(millis), "score", score,
                "difficulty", soul.difficulty()};
    }

    public static String seconds(long millis) {
        return String.format(java.util.Locale.ROOT, "%.1f", millis / 1000.0);
    }

    // ---------------------------------------------------------------- conditions

    /** Première condition non remplie, ou null. */
    private Params missing(UUID player, PlayerData own, List<Params> conditions) {
        for (Params condition : conditions)
            if (!test(player, own, condition))
                return condition;
        return null;
    }

    private boolean test(UUID player, PlayerData own, Params condition) {
        String name = condition.text("name", "");
        long value = condition.number("value", 1);
        switch (condition.text("type", "").toLowerCase(java.util.Locale.ROOT)) {
            case "soul":
                return own.claims.containsKey(name);
            case "count":
                return stats(own, soul -> true).collected >= value;
            case "category":
                Stats stats = stats(own, soul -> soul.category().equals(name));
                return condition.get("value") == null ? stats.remaining() == 0 : stats.collected >= value;
            case "stat":
                return own.value("stat:" + name) >= value;
            case "wins":
                return own.value("wins") >= value;
            case "challenge":
                return own.value("game:" + name + ":wins") >= value;
            case "all":
                return missing(player, own, condition.list("conditions")) == null;
            case "any":
                for (Params choice : condition.list("conditions"))
                    if (test(player, own, choice))
                        return true;
                return false;
            case "not":
                return missing(player, own, condition.list("conditions")) != null;
            default:
                return platform.condition(player, condition);
        }
    }

    // ---------------------------------------------------------------- administration

    /** Attribue une soul. Rappel (hors du thread principal) : faux si elle était déjà récupérée. */
    public void adminGive(UUID player, String owner, Soul soul, boolean rewards, Consumer<Boolean> done) {
        io("attribution de " + soul.id, () -> {
            boolean had = storage.load(owner).claims.containsKey(soul.id);
            if (!had)
                claim(player, owner, soul, new Claim(clock.getAsLong(), 1, 0, 100, rewards ? Claim.PENDING : Claim.DONE));
            done.accept(!had);
        });
    }

    /** Redonne les récompenses restées bloquées par un plantage. Rappel (hors du thread principal) : faux s'il n'y en avait pas. */
    public void adminRedeliver(UUID player, String owner, String soul, Consumer<Boolean> done) {
        io("nouvelle remise de " + soul, () -> {
            boolean blocked = !delivering.contains(java.util.Arrays.asList(owner, soul)) && storage.state(owner, soul, Claim.GIVING, Claim.PENDING);
            if (blocked)
                deliver(player, owner, soul, storage.load(owner).claims.get(soul));
            done.accept(blocked);
        });
    }

    /** @param soul identifiant, ou null pour tout effacer */
    public void adminReset(String owner, String soul, Runnable done) {
        io("remise à zéro de " + owner, () -> {
            storage.reset(owner, soul);
            if (data.containsKey(owner))
                data.put(owner, storage.load(owner));
            done.run();
        });
    }

    /** Données d'un joueur, même hors ligne. Rappel hors du thread principal. */
    public void adminStats(String owner, Consumer<Stats> done) {
        io("lecture de " + owner, () -> done.accept(stats(storage.load(owner), soul -> true)));
    }

    /** Termine les parties, attend les écritures et ferme le stockage. */
    public void shutdown() {
        for (Session session : sessions.values())
            finish(session, "DISCONNECT");
        io.shutdown();
        try {
            if (!io.awaitTermination(15, TimeUnit.SECONDS))
                platform.error("Le stockage n'a pas fini d'écrire après 15 secondes", null);
            for (List<String> key : delivering)
                storage.state(key.get(0), key.get(1), Claim.GIVING, Claim.PENDING);
            storage.close();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception error) {
            platform.error("Fermeture du stockage", error);
        }
    }

    private void say(UUID player, String key, Object... args) {
        platform.feedback(player, new Challenge.Text(key, args));
    }

    // ---------------------------------------------------------------- API

    private Stats stats(PlayerData own, Predicate<Soul> filter) {
        int total = 0;
        int collected = 0;
        for (Soul soul : config.souls.values()) {
            if (!soul.enabled() || !filter.test(soul))
                continue;
            total++;
            if (own.claims.containsKey(soul.id))
                collected++;
        }
        return new Stats(collected, total, own.value("wins"), own.value("attempts"), own.value("losses"), own.value("best"), own.value("time"));
    }

    @Override
    public Stats getStats(UUID player) {
        String owner = platform.owner(player);
        return owner == null ? null : getOwnerStats(owner);
    }

    @Override
    public Stats getOwnerStats(String owner) {
        PlayerData own = data.get(owner);
        return own == null ? null : stats(own, soul -> true);
    }

    @Override
    public Stats getCategoryStats(UUID player, String category) {
        PlayerData own = dataOf(player);
        return own == null ? null : stats(own, soul -> soul.category().equals(category));
    }

    /** Valeur brute d'un joueur connecté ("game:maze:wins", "stat:points"...), 0 par défaut. */
    public long value(UUID player, String name) {
        PlayerData own = dataOf(player);
        return own == null ? 0 : own.value(name);
    }

    @Override
    public Set<String> getCollected(UUID player) {
        PlayerData own = dataOf(player);
        return own == null ? Collections.<String>emptySet() : new TreeSet<>(own.claims.keySet());
    }

    @Override
    public Set<String> getSouls() {
        return new TreeSet<>(config.souls.keySet());
    }

    @Override
    public List<HistoryEntry> getHistory(UUID player) {
        PlayerData own = dataOf(player);
        return own == null ? Collections.<HistoryEntry>emptyList() : Collections.unmodifiableList(own.history);
    }

    @Override
    public void getTop(String value, int limit, Consumer<List<Rank>> callback) {
        boolean ascending = value.equals("best") || value.startsWith("best:") || value.endsWith(":best");
        io("classement " + value, () -> callback.accept(storage.top(value, ascending, limit)));
    }

    @Override
    public void addStat(UUID player, String name, long amount) {
        String owner = platform.owner(player);
        if (owner != null)
            record(owner, Collections.singletonList(new Change(Kind.ADD, "stat:" + name, amount)), null);
    }

    @Override
    public void registerChallenge(String type, Challenge.Factory factory) {
        challenges.register(type, factory);
    }
}
