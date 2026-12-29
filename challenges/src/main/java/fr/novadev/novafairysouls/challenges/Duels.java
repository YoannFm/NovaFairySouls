package fr.novadev.novafairysouls.challenges;

import fr.novadev.novafairysouls.api.Params;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Jeux contre l'IA. « mistakes » est le pourcentage de coups joués au hasard, « depth » le nombre de coups anticipés. */
final class Duels {

    static final int PLAYER = 1;
    static final int AI = 2;

    private Duels() {
    }

    /** Plateau commun au morpion et au puissance 4 : tours, égalité et erreurs volontaires de l'IA. */
    abstract static class Board extends Grid {
        final int[] board;
        final Random random;
        private final int mistakes;
        private final boolean aiFirst;
        private final String draw;

        Board(int rows, int cols, Params params, Random random) {
            super(rows, cols);
            this.board = new int[rows * cols];
            this.random = random;
            this.mistakes = params.number("mistakes", 30);
            this.aiFirst = params.text("first", "player").equalsIgnoreCase("ai");
            this.draw = params.text("draw", "replay");
        }

        /** Case réellement jouée quand on choisit cette case, ou -1. */
        abstract int target(int index);

        abstract boolean wins(int last);

        abstract int best();

        abstract List<Integer> moves();

        @Override
        public void start(long now) {
            if (aiFirst)
                playAi();
        }

        @Override
        void press(int index, long now) {
            int cell = target(index);
            if (cell >= 0 && !play(cell, PLAYER))
                playAi();
        }

        private void playAi() {
            List<Integer> moves = moves();
            play(random.nextInt(100) < mistakes ? moves.get(random.nextInt(moves.size())) : best(), AI);
        }

        /** Vrai si la partie, ou la manche, est finie. */
        private boolean play(int cell, int who) {
            board[cell] = who;
            if (wins(cell)) {
                if (who == PLAYER)
                    win();
                else
                    lose();
                return true;
            }
            if (!moves().isEmpty())
                return false;
            if (draw.equalsIgnoreCase("win"))
                win();
            else if (draw.equalsIgnoreCase("lose"))
                lose();
            else {
                java.util.Arrays.fill(board, 0);
                say("duel.draw");
                start(0);
            }
            return true;
        }

        @Override
        Cell at(int index) {
            return new Cell(board[index] == 0 ? "empty" : board[index] == PLAYER ? "player" : "ai");
        }
    }

    static final class TicTacToe extends Board {
        private static final int[][] LINES = {{0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, {0, 4, 8}, {2, 4, 6}};

        TicTacToe(Params params, Random random) {
            super(3, 3, params, random);
        }

        @Override
        int target(int index) {
            return board[index] == 0 ? index : -1;
        }

        @Override
        boolean wins(int last) {
            for (int[] line : LINES)
                if (board[last] == board[line[0]] && board[last] == board[line[1]] && board[last] == board[line[2]])
                    return true;
            return false;
        }

        @Override
        List<Integer> moves() {
            List<Integer> out = new ArrayList<>();
            for (int i = 0; i < 9; i++)
                if (board[i] == 0)
                    out.add(i);
            return out;
        }

        @Override
        int best() {
            return search(AI)[1];
        }

        /** { note, coup } : les victoires rapides valent plus. */
        private int[] search(int who) {
            List<Integer> moves = moves();
            int[] best = {moves.isEmpty() ? 0 : -100, -1};
            for (int move : moves) {
                board[move] = who;
                int score = wins(move) ? moves.size() : -search(3 - who)[0];
                board[move] = 0;
                if (score > best[0])
                    best = new int[]{score, move};
            }
            return best;
        }
    }

    static final class ConnectFour extends Board {
        private static final int[] ORDER = {3, 2, 4, 1, 5, 0, 6};
        private static final int[][] DIRECTIONS = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};
        private static final int WIN = 100000;
        private final int depth;

        ConnectFour(Params params, Random random) {
            super(6, 7, params, random);
            // shortcut: 7 coups au plus, le calcul se fait sur le thread du joueur ; passer en asynchrone au-delà.
            this.depth = clamp(params.number("depth", 3), 1, 7);
        }

        @Override
        int target(int index) {
            for (int cell = 35 + index % 7; cell >= 0; cell -= 7)
                if (board[cell] == 0)
                    return cell;
            return -1;
        }

        @Override
        List<Integer> moves() {
            List<Integer> out = new ArrayList<>();
            for (int col : ORDER)
                if (target(col) >= 0)
                    out.add(target(col));
            return out;
        }

        @Override
        boolean wins(int last) {
            for (int[] d : DIRECTIONS)
                if (1 + run(last, d[0], d[1]) + run(last, -d[0], -d[1]) >= 4)
                    return true;
            return false;
        }

        private int run(int from, int dr, int dc) {
            int count = 0;
            for (int r = from / 7 + dr, c = from % 7 + dc; r >= 0 && r < 6 && c >= 0 && c < 7 && board[r * 7 + c] == board[from]; r += dr, c += dc)
                count++;
            return count;
        }

        @Override
        int best() {
            int best = -1;
            int bestScore = Integer.MIN_VALUE;
            for (int move : moves()) {
                int score = value(move, AI, depth, -WIN * 2, WIN * 2);
                if (score > bestScore) {
                    bestScore = score;
                    best = move;
                }
            }
            return best;
        }

        /** Valeur du coup pour celui qui le joue. */
        private int value(int move, int who, int left, int alpha, int beta) {
            board[move] = who;
            int score = wins(move) ? WIN + left : left <= 1 ? evaluate(who) : -search(3 - who, left - 1, -beta, -alpha);
            board[move] = 0;
            return score;
        }

        private int search(int who, int left, int alpha, int beta) {
            int best = Integer.MIN_VALUE + 1;
            for (int col : ORDER) {
                int move = target(col);
                if (move < 0)
                    continue;
                best = Math.max(best, value(move, who, left, alpha, beta));
                alpha = Math.max(alpha, best);
                if (alpha >= beta)
                    break;
            }
            return best == Integer.MIN_VALUE + 1 ? 0 : best;
        }

        private int evaluate(int who) {
            int score = 0;
            for (int cell = 0; cell < 42; cell++)
                for (int[] d : DIRECTIONS) {
                    int endRow = cell / 7 + 3 * d[0];
                    int endCol = cell % 7 + 3 * d[1];
                    if (endRow > 5 || endCol > 6 || endCol < 0)
                        continue;
                    int mine = 0;
                    int theirs = 0;
                    for (int i = 0; i < 4; i++) {
                        int value = board[cell + i * (d[0] * 7 + d[1])];
                        if (value == who)
                            mine++;
                        else if (value != 0)
                            theirs++;
                    }
                    if (theirs == 0)
                        score += mine * mine * mine;
                    else if (mine == 0)
                        score -= theirs * theirs * theirs;
                }
            return score;
        }
    }

    /** L'IA devine le prochain coup d'après les habitudes du joueur. « skill » : 100 = toujours contrer, -100 = toujours perdre. */
    static final class RockPaperScissors extends Grid {
        private static final String[] NAMES = {"rock", "paper", "scissors"};
        private final int[][] habits = new int[4][3];
        private final Random random;
        private final int skill;
        private final int target;
        private int last = 3;
        private int player;
        private int ai;

        RockPaperScissors(Params params, Random random) {
            super(1, 3);
            this.random = random;
            this.skill = params.number("skill", 0);
            this.target = Math.max(1, params.number("rounds", 3));
        }

        @Override
        Cell at(int index) {
            return new Cell(NAMES[index]);
        }

        @Override
        void press(int move, long now) {
            int answer = random.nextInt(3);
            if (random.nextInt(100) < Math.abs(skill)) {
                int guess = random.nextInt(3);
                for (int i = 0; i < 3; i++)
                    if (habits[last][i] > habits[last][guess])
                        guess = i;
                answer = (guess + (skill > 0 ? 1 : 2)) % 3;
            }
            habits[last][move]++;
            last = move;
            if (move == (answer + 1) % 3)
                player++;
            else if (answer == (move + 1) % 3)
                ai++;
            say("rps.round", "ai", "@cells." + NAMES[answer], "player", player, "opponent", ai, "target", target);
            if (player >= target)
                win();
            else if (ai >= target)
                lose();
        }
    }
}
