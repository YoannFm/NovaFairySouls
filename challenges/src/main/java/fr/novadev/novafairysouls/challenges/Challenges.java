package fr.novadev.novafairysouls.challenges;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Params;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Supplier;

/** Registre des types de défis. Un nouveau mini-jeu = une classe et une ligne ici, ou un appel à l'API. */
public final class Challenges {

    private final Map<String, Challenge.Factory> types = new ConcurrentSkipListMap<>();

    /** @param bank questions.yml : une liste de questions par thème */
    public Challenges(Supplier<Params> bank) {
        register("tictactoe", Duels.TicTacToe::new);
        register("connect4", Duels.ConnectFour::new);
        register("rps", Duels.RockPaperScissors::new);
        register("memory", Games.Memory::new);
        register("simon", Games.Simon::new);
        register("reflex", (params, random) -> new Games.Targets(false, params, random));
        register("speed", (params, random) -> new Games.Targets(true, params, random));
        register("puzzle", Games.Puzzle::new);
        register("lights", Games.LightsOut::new);
        register("sudoku", Games.Sudoku::new);
        register("maze", Games.Maze::new);
        register("guess", Games.GuessNumber::new);
        register("blocks", (params, random) -> new Games.Blocks(params));
        register("quiz", (params, random) -> new Quiz(Quiz.pick(params, bank.get(), "", random), params, random));
        register("riddle", (params, random) -> new Quiz(Quiz.pick(params, bank.get(), "riddles", random), params, random));
        register("math", (params, random) -> math(params, params.texts("operations"), random));
        register("sequence", (params, random) -> math(params, Collections.singletonList("sequence"), random));
    }

    public void register(String type, Challenge.Factory factory) {
        types.put(type.toLowerCase(Locale.ROOT), factory);
    }

    public Set<String> types() {
        return types.keySet();
    }

    /**
     * Modes de jeu inexistants cités dans des réglages : défis, et conditions « mini-jeu réussi », même imbriquées.
     * Comparaison stricte : avec une majuscule, les réglages de difficulté ne seraient pas trouvés.
     */
    public List<String> unknown(Object node) {
        List<String> out = new ArrayList<>();
        if (node instanceof List)
            for (Object item : (List<?>) node)
                out.addAll(unknown(item));
        if (!(node instanceof Map))
            return out;
        Map<?, ?> map = (Map<?, ?>) node;
        if ("challenge".equals(map.get("type")) && map.get("name") != null && !types.containsKey(String.valueOf(map.get("name"))))
            out.add(String.valueOf(map.get("name")));
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Object value = entry.getValue();
            if (!"challenges".equals(entry.getKey()) || value == null) {
                out.addAll(unknown(value));
                continue;
            }
            for (Object stage : value instanceof List ? (List<?>) value : Collections.singletonList(value)) {
                String type = String.valueOf(stage instanceof Map ? ((Map<?, ?>) stage).get("type") : stage);
                if (!(stage instanceof Map) || !types.containsKey(type))
                    out.add(type);
            }
        }
        return out;
    }

    public Challenge create(String type, Params params, Random random) {
        Challenge.Factory factory = types.get(type.toLowerCase(Locale.ROOT));
        if (factory == null)
            throw new IllegalArgumentException("type de défi inconnu : " + type);
        return factory.create(params, random);
    }

    private static Challenge math(Params params, List<String> operations, Random random) {
        if (!params.list("questions").isEmpty())
            return new Quiz(Quiz.pick(params, Params.EMPTY, "", random), params, random);
        List<Quiz.Question> questions = new ArrayList<>();
        for (int i = Math.max(1, params.number("count", 3)); i > 0; i--) {
            String[] exercise = exercise(operations.isEmpty() ? "add" : operations.get(random.nextInt(operations.size())), params, random);
            questions.add(new Quiz.Question(exercise[0], Collections.singletonList(exercise[1]),
                    Collections.<String>emptyList(), Collections.<String>emptyList()));
        }
        return new Quiz(questions, params, random);
    }

    /** { énoncé, résultat }, toujours entier. */
    static String[] exercise(String operation, Params params, Random random) {
        int min = params.number("min", 1);
        int max = Math.max(min, params.number("max", 20));
        // Les facteurs restent petits, sinon le calcul mental devient impossible.
        int factor = Math.max(2, params.number("max-factor", 10));
        long a = min + random.nextInt(max - min + 1);
        long b = min + random.nextInt(max - min + 1);
        long c = 2 + random.nextInt(factor - 1);
        long d = 2 + random.nextInt(factor - 1);
        switch (operation.toLowerCase(Locale.ROOT)) {
            case "add":
                return result(a + " + " + b, a + b);
            case "sub":
                return result(Math.max(a, b) + " - " + Math.min(a, b), Math.abs(a - b));
            case "mul":
                return result(c + " × " + d, c * d);
            case "div":
                return result(c * d + " ÷ " + c, d);
            case "mixed":
                return random.nextBoolean() ? result(a + " + " + c + " × " + d, a + c * d) : result("(" + a + " + " + b + ") × " + c, (a + b) * c);
            case "equation":
                return new String[]{c + "x + " + a + " = " + (c * d + a) + ", x = ?", String.valueOf(d)};
            case "sequence":
                return sequence(a, c, random);
            default:
                throw new IllegalArgumentException("opération inconnue : " + operation);
        }
    }

    private static String[] result(String text, long value) {
        return new String[]{text + " = ?", String.valueOf(value)};
    }

    private static String[] sequence(long first, long step, Random random) {
        int kind = random.nextInt(4);
        long previous = first;
        long value = kind == 0 ? first + step : first;
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            long next = kind == 0 ? value + previous            // chaque terme est la somme des deux précédents
                    : kind == 1 ? value + step                  // arithmétique
                    : kind == 2 ? value * (2 + step % 2)        // géométrique
                    : value + step * (i + 1);                   // écart qui grandit
            text.append(value).append(", ");
            previous = value;
            value = next;
        }
        return new String[]{text + "?", String.valueOf(value)};
    }
}
