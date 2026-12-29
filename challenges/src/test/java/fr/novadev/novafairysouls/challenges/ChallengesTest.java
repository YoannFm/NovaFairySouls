package fr.novadev.novafairysouls.challenges;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Challenge.State;
import fr.novadev.novafairysouls.api.Params;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ChallengesTest {

    private static Params params(Object... pairs) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2)
            map.put((String) pairs[i], pairs[i + 1]);
        return new Params(map, null);
    }

    /** Joueur au hasard contre l'IA : nombre de victoires du joueur sur 60 parties. */
    private static int randomWins(String type, Object... settings) {
        Challenges challenges = new Challenges(() -> Params.EMPTY);
        int wins = 0;
        for (int seed = 0; seed < 60; seed++) {
            Random random = new Random(seed);
            Challenge game = challenges.create(type, params(settings), random);
            game.start(0);
            for (int i = 0; i < 5000 && game.state() == State.RUNNING; i++)
                game.click(random.nextInt(game.size()), i);
            assertNotEquals(State.RUNNING, game.state());
            if (game.state() == State.WON)
                wins++;
        }
        return wins;
    }

    @Test
    void aiGetsStronger() {
        assertEquals(0, randomWins("tictactoe", "mistakes", 0, "draw", "lose") - 0);
        assertTrue(randomWins("tictactoe", "mistakes", 100, "draw", "lose") > 15);
        int weak = randomWins("connect4", "mistakes", 100, "depth", 1);
        int strong = randomWins("connect4", "mistakes", 0, "depth", 4);
        assertTrue(weak > 20 && strong == 0, weak + " / " + strong);
        assertTrue(randomWins("rps", "skill", 0) > 10);
    }

    @Test
    void rpsPunishesHabitsAndEasyLoses() {
        for (int skill : new int[]{100, -100}) {
            Duels.RockPaperScissors game = new Duels.RockPaperScissors(params("skill", skill, "rounds", 20), new Random(1));
            for (int i = 0; i < 500 && game.state() == State.RUNNING; i++)
                game.click(3, i);
            assertEquals(skill > 0 ? State.LOST : State.WON, game.state());
        }
    }

    @Test
    void memoryIsSolvable() {
        Games.Memory game = new Games.Memory(params("pairs", 12, "mistakes-allowed", 1), new Random(3));
        Map<String, Integer> seen = new HashMap<>();
        // Triche : lit les cartes en retournant chaque paire deviné par essai sur une copie identique.
        Games.Memory copy = new Games.Memory(params("pairs", 12), new Random(3));
        for (int slot = 0; slot < copy.size(); slot++) {
            if (copy.cell(slot) == null)
                continue;
            copy.click(slot, 0);
            String symbol = copy.cell(slot).symbol;
            if (seen.containsKey(symbol)) {
                game.click(seen.get(symbol), 0);
                game.click(slot, 0);
            }
            seen.put(symbol, slot);
        }
        assertEquals(State.WON, game.state());
    }

    @Test
    void simonIsPlayable() {
        Games.Simon game = new Games.Simon(params("length", 4, "start", 1), new Random(5));
        game.start(0);
        long now = 0;
        java.util.List<Integer> shown = new java.util.ArrayList<>();
        int previous = -1;
        for (int i = 0; i < 1000 && game.state() == State.RUNNING; i++, now += 50) {
            game.tick(now);
            int lit = -1;
            for (int slot = 0; slot < 9; slot++)
                if (game.cell(slot) != null && game.cell(slot).symbol.equals("lit"))
                    lit = slot;
            if (lit >= 0 && lit != previous)
                shown.add(lit);
            previous = lit;
            for (Challenge.Text text : game.takeNotices())
                if (text.key.equals("simon.repeat")) {
                    for (int slot : shown)
                        game.click(slot, now);
                    shown.clear();
                }
        }
        assertEquals(State.WON, game.state());
    }

    @Test
    void targets() {
        for (boolean speed : new boolean[]{true, false}) {
            Games.Targets game = new Games.Targets(speed, params(), new Random(2));
            game.start(0);
            for (long now = 0; now < 60000 && game.state() == State.RUNNING; now += 100) {
                game.tick(now);
                for (int slot = 0; slot < game.size(); slot++)
                    if (game.state() == State.RUNNING && game.cell(slot).symbol.equals("target")) {
                        game.click(slot, now);
                        break;
                    }
            }
            assertEquals(State.WON, game.state());
            Games.Targets idle = new Games.Targets(speed, params(), new Random(2));
            idle.start(0);
            for (long now = 0; now < 60000; now += 100)
                if (idle.state() == State.RUNNING)
                    idle.tick(now);
            assertEquals(State.LOST, idle.state());
        }
    }

    @Test
    void everyMazeHasAnExit() {
        for (int seed = 0; seed < 50; seed++) {
            Games.Maze maze = new Games.Maze(params("width", 21, "height", 15), new Random(seed));
            Deque<int[]> todo = new ArrayDeque<>();
            Set<Integer> seen = new HashSet<>();
            todo.add(new int[]{1, 1});
            while (!todo.isEmpty()) {
                int[] at = todo.poll();
                if (maze.isOpen(at[0], at[1]) && seen.add(at[1] * 21 + at[0]))
                    for (int[] d : new int[][]{{0, 1}, {1, 0}, {0, -1}, {-1, 0}})
                        todo.add(new int[]{at[0] + d[0], at[1] + d[1]});
            }
            assertTrue(seen.contains(13 * 21 + 19));
        }
    }

    @Test
    void sudokuSolvedByBacktracking() {
        for (int size : new int[]{4, 6}) {
            Games.Sudoku game = new Games.Sudoku(params("size", size, "holes", size == 4 ? 5 : 6), new Random(size));
            int[] holes = java.util.stream.IntStream.range(0, size * size).filter(i -> game.at(i).symbol.equals("sudoku-empty")).toArray();
            assertTrue(fill(game, holes, 0, size));
        }
    }

    @Test
    void bigSudokuScrollsAndPlacesTheChosenDigit() {
        Games.Sudoku game = new Games.Sudoku(params("size", 9, "holes", 1), new Random(4));
        int hole = -1;
        for (int view = 0; view < 3 && hole < 0; view++) {
            for (int i = 0; i < 45; i++)
                if (game.at(i).symbol.equals("sudoku-empty"))
                    hole = i;
            if (hole < 0)
                game.press(53, 0);
        }
        for (int digit = 1; digit <= 9 && game.state() == State.RUNNING; digit++) {
            game.press(hole, 0);
            game.press(50, 0);
        }
        assertEquals(State.WON, game.state());
    }

    @Test
    void onlyRealGameTypesAreAccepted() {
        Challenges challenges = new Challenges(() -> Params.EMPTY);
        java.util.Map<String, Object> soul = new java.util.HashMap<>();
        soul.put("challenges", Arrays.asList(java.util.Collections.singletonMap("type", "sudoku"), java.util.Collections.singletonMap("type", "memory")));
        assertEquals(java.util.Collections.emptyList(), challenges.unknown(soul));
        soul.put("challenges", Arrays.asList(java.util.Collections.singletonMap("type", "Sudoku"), java.util.Collections.singletonMap("size", 4), "memory"));
        assertEquals(Arrays.asList("Sudoku", "null", "memory"), challenges.unknown(soul));
        soul.put("challenges", "sudoku");
        assertEquals(Arrays.asList("sudoku"), challenges.unknown(soul));
        soul.remove("challenges");
        java.util.Map<String, Object> won = new java.util.HashMap<>();
        won.put("type", "challenge");
        won.put("name", "sudokuu");
        soul.put("conditions", Arrays.asList(java.util.Collections.singletonMap("conditions", Arrays.asList(won))));
        assertEquals(Arrays.asList("sudokuu"), challenges.unknown(soul));
    }

    @Test
    void blocksInOrder() {
        Challenges challenges = new Challenges(() -> Params.EMPTY);
        Params settings = params("blocks", Arrays.asList("w,1,2,3", "w,4,5,6"));
        Challenge game = challenges.create("blocks", settings, new Random());
        assertFalse(game.block("w,9,9,9"));
        assertTrue(game.block("w,1,2,3") && game.block("w,4,5,6"));
        assertEquals(State.WON, game.state());
        Challenge wrong = challenges.create("blocks", settings, new Random());
        wrong.block("w,4,5,6");
        assertEquals(State.LOST, wrong.state());
    }

    private static boolean fill(Games.Sudoku game, int[] holes, int at, int size) {
        if (at == holes.length)
            return game.state() == State.WON;
        for (int i = 0; i <= size; i++) {
            if (game.state() == State.WON || fill(game, holes, at + 1, size))
                return true;
            game.press(holes[at], 0);
        }
        return false;
    }

    @Test
    void puzzleAndLightsStartUnsolved() {
        for (int seed = 0; seed < 30; seed++) {
            assertEquals(State.RUNNING, new Games.Puzzle(params("size", 2, "shuffle", 2), new Random(seed)).state());
            Games.LightsOut lights = new Games.LightsOut(params("size", 3, "presses", 1), new Random(seed));
            for (int i = 0; i < 9 && lights.state() == State.RUNNING; i++) {
                lights.press(i, 0);
                if (lights.state() == State.RUNNING)
                    lights.press(i, 0);
            }
            assertEquals(State.WON, lights.state());
        }
    }

    @Test
    void quizAcceptsAccentsNumbersAndHints() {
        assertEquals(Quiz.normalize(" ÉPÉE  en fer"), Quiz.normalize("epee en FER"));
        assertEquals(Quiz.normalize("3,50"), Quiz.normalize("3.5"));
        Map<String, Object> question = new HashMap<>();
        question.put("text", "?");
        question.put("answer", 42);
        question.put("hints", Arrays.asList("un", "deux"));
        List<Object> questions = Arrays.asList(question, question);
        Quiz quiz = new Quiz(Quiz.pick(params("questions", questions), Params.EMPTY, "", new Random()), params("questions", questions, "required", 1, "tries", 2), new Random());
        quiz.start(0);
        quiz.answer("indice");
        quiz.answer("7");
        quiz.answer("8");
        assertEquals(State.RUNNING, quiz.state());
        quiz.answer("42");
        assertEquals(State.WON, quiz.state());
        assertEquals(50, quiz.score());
    }

    @Test
    void ownQuestionsIgnoreThePresetCount() {
        Map<String, Object> question = new HashMap<>();
        question.put("text", "?");
        question.put("answer", "a");
        Params challenge = params("questions", Arrays.asList(question, question, question)).withParent(params("count", 1, "required", 1));
        Challenge game = new Challenges(() -> Params.EMPTY).create("riddle", challenge, new Random());
        game.start(0);
        game.answer("a");
        game.answer("a");
        assertEquals(State.RUNNING, game.state());
        game.answer("a");
        assertEquals(State.WON, game.state());
    }

    @Test
    void exercisesAreCorrect() {
        Random random = new Random(9);
        for (int i = 0; i < 500; i++) {
            String[] mixed = Challenges.exercise("equation", params(), random);
            String[] parts = mixed[0].replace(", x = ?", "").split("x \\+ | = ");
            assertEquals(Integer.parseInt(parts[2]), Integer.parseInt(parts[0]) * Integer.parseInt(mixed[1]) + Integer.parseInt(parts[1]));
            for (String operation : new String[]{"add", "sub", "mul", "div", "mixed", "sequence"})
                Long.parseLong(Challenges.exercise(operation, params(), random)[1]);
        }
    }
}
