package fr.novadev.novafairysouls.challenges;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Params;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Jeux en solitaire. */
final class Games {

    private Games() {
    }

    /** Retrouver les paires. */
    static final class Memory extends Grid {
        private final List<Integer> cards = new ArrayList<>();
        private final boolean[] found;
        private final long showMillis;
        private final int mistakes;
        private int first = -1;
        private int second = -1;
        private long hideAt;
        private int left;
        private int wrong;

        Memory(Params params, Random random) {
            this(clamp(params.number("pairs", 6), 2, 27), params, random);
        }

        private Memory(int pairs, Params params, Random random) {
            super((2 * pairs + cols(pairs) - 1) / cols(pairs), cols(pairs));
            for (int i = 0; i < pairs * 2; i++)
                cards.add(i / 2);
            Collections.shuffle(cards, random);
            found = new boolean[pairs * 2];
            left = pairs;
            showMillis = params.number("show-millis", 1000);
            mistakes = params.number("mistakes-allowed", 0);
        }

        private static int cols(int pairs) {
            return pairs <= 4 ? 4 : pairs <= 12 ? 6 : 9;
        }

        @Override
        Cell at(int index) {
            if (index >= cards.size())
                return null;
            return new Cell(found[index] || index == first || index == second ? "memory:" + cards.get(index) : "hidden");
        }

        @Override
        public void tick(long now) {
            if (second >= 0 && now >= hideAt)
                hide();
        }

        private void hide() {
            first = second = -1;
            redraw();
        }

        @Override
        void press(int index, long now) {
            if (second >= 0)
                hide();
            if (index >= cards.size() || found[index] || index == first)
                return;
            if (first < 0) {
                first = index;
                return;
            }
            if (cards.get(first).equals(cards.get(index))) {
                found[first] = found[index] = true;
                first = -1;
                if (--left == 0)
                    win();
                return;
            }
            second = index;
            hideAt = now + showMillis;
            if (++wrong > mistakes && mistakes > 0)
                lose();
        }
    }

    /** Reproduire une séquence de couleurs qui s'allonge. */
    static final class Simon extends Grid {
        private final List<Integer> sequence = new ArrayList<>();
        private final Random random;
        private final int length;
        private final long speed;
        private long showAt;
        private int lit = -1;
        private int position = -1;

        Simon(Params params, Random random) {
            super(1, clamp(params.number("colors", 4), 2, 9));
            this.random = random;
            this.length = Math.max(1, params.number("length", 5));
            this.speed = Math.max(200, params.number("speed-millis", 700));
            int start = clamp(params.number("start", 2), 1, length);
            for (int i = 0; i < start; i++)
                sequence.add(random.nextInt(cols));
        }

        @Override
        public void start(long now) {
            showAt = now + 1000;
            position = -1;
            say("simon.watch", "length", sequence.size());
        }

        @Override
        public void tick(long now) {
            if (position >= 0)
                return;
            long step = now < showAt ? -1 : (now - showAt) * 2 / speed;
            int show = step >= 0 && step % 2 == 0 && step / 2 < sequence.size() ? sequence.get((int) (step / 2)) : -1;
            if (show != lit) {
                lit = show;
                redraw();
            }
            if (step >= sequence.size() * 2L) {
                position = 0;
                say("simon.repeat");
            }
        }

        @Override
        Cell at(int index) {
            return new Cell(index == lit ? "lit" : "color:" + index);
        }

        @Override
        void press(int index, long now) {
            if (position < 0)
                return;
            if (sequence.get(position) != index) {
                lose();
            } else if (++position == sequence.size()) {
                if (sequence.size() >= length) {
                    win();
                } else {
                    sequence.add(random.nextInt(cols));
                    start(now);
                }
            }
        }
    }

    /** Cibles : en « reflex » chacune apparaît puis disparaît ; en « speed » il faut toutes les toucher avant la fin du temps. */
    static final class Targets extends Grid {
        private final Random random;
        private final boolean speed;
        private final int count;
        private final int misses;
        private final long delay;
        private final long window;
        private int target = -1;
        private int hits;
        private int missed;
        private long showAt;
        private long hideAt;

        Targets(boolean speed, Params params, Random random) {
            super(clamp(params.number("rows", 3), 1, 6), 9);
            this.random = random;
            this.speed = speed;
            this.count = Math.max(1, params.number("targets", speed ? 20 : 8));
            this.misses = params.number("misses-allowed", 2);
            this.delay = Math.max(1, params.number("delay-millis", 1500));
            this.window = params.number("window-millis", 1200);
            this.hideAt = speed ? params.number("seconds", 20) * 1000L : 0;
        }

        @Override
        public void start(long now) {
            if (speed) {
                hideAt += now;
                move();
            } else {
                next(now);
            }
        }

        private void move() {
            int old = target;
            do
                target = random.nextInt(rows * cols);
            while (target == old);
        }

        private void next(long now) {
            target = -1;
            showAt = now + 500 + random.nextInt((int) delay);
            redraw();
        }

        @Override
        public void tick(long now) {
            if (speed) {
                if (now >= hideAt)
                    lose();
            } else if (target < 0 && now >= showAt) {
                move();
                hideAt = now + window;
                redraw();
            } else if (target >= 0 && now >= hideAt) {
                miss(now);
            }
        }

        private void miss(long now) {
            if (++missed > misses)
                lose();
            else if (!speed)
                next(now);
        }

        @Override
        Cell at(int index) {
            return new Cell(index == target ? "target" : "empty");
        }

        @Override
        void press(int index, long now) {
            if (index != target)
                miss(now);
            else if (++hits >= count)
                win();
            else if (speed)
                move();
            else
                next(now);
        }

        @Override
        public int score() {
            return Math.min(100, hits * 100 / count);
        }
    }

    /** Taquin : remettre les nombres dans l'ordre. */
    static final class Puzzle extends Grid {
        private final int[] tiles;
        private final int limit;
        private int blank;
        private int moves;

        Puzzle(Params params, Random random) {
            super(clamp(params.number("size", 3), 2, 6), clamp(params.number("size", 3), 2, 6));
            limit = params.number("max-moves", 0);
            tiles = new int[rows * cols];
            for (int i = 0; i < tiles.length; i++)
                tiles[i] = (i + 1) % tiles.length;
            blank = tiles.length - 1;
            int shuffle = Math.max(1, params.number("shuffle", 40));
            for (int i = 0; i < shuffle || sorted(); ) {
                if (slide(random.nextInt(tiles.length)))
                    i++;
            }
        }

        private boolean slide(int index) {
            if (Math.abs(index / cols - blank / cols) + Math.abs(index % cols - blank % cols) != 1)
                return false;
            tiles[blank] = tiles[index];
            tiles[index] = 0;
            blank = index;
            return true;
        }

        private boolean sorted() {
            for (int i = 0; i < tiles.length; i++)
                if (tiles[i] != (i + 1) % tiles.length)
                    return false;
            return true;
        }

        @Override
        Cell at(int index) {
            return tiles[index] == 0 ? null : new Cell("tile", tiles[index], "&f" + tiles[index]);
        }

        @Override
        void press(int index, long now) {
            if (!slide(index))
                return;
            moves++;
            if (sorted())
                win();
            else if (limit > 0 && moves >= limit)
                lose();
        }
    }

    /** Éteindre toutes les lampes : un clic inverse la case et ses voisines. */
    static final class LightsOut extends Grid {
        private final boolean[] on;

        LightsOut(Params params, Random random) {
            super(clamp(params.number("size", 3), 2, 6), clamp(params.number("size", 3), 2, 6));
            on = new boolean[rows * cols];
            int presses = clamp(params.number("presses", 4), 1, on.length);
            while (off()) {
                List<Integer> cells = new ArrayList<>();
                for (int i = 0; i < on.length; i++)
                    cells.add(i);
                Collections.shuffle(cells, random);
                for (int cell : cells.subList(0, presses))
                    toggle(cell);
            }
        }

        private void toggle(int index) {
            for (int i = 0; i < on.length; i++)
                if (Math.abs(i / cols - index / cols) + Math.abs(i % cols - index % cols) <= 1)
                    on[i] = !on[i];
        }

        private boolean off() {
            for (boolean lamp : on)
                if (lamp)
                    return false;
            return true;
        }

        @Override
        Cell at(int index) {
            return new Cell(on[index] ? "lamp-on" : "lamp-off");
        }

        @Override
        void press(int index, long now) {
            toggle(index);
            if (off())
                win();
        }
    }

    /** Sudoku 4x4, 6x6 ou 9x9. En 9x9, la grille défile sur 5 lignes et la 6e sert à choisir le chiffre à poser. */
    static final class Sudoku extends Grid {
        private static final int VIEW = 5;
        private final int n;
        private final int boxRows;
        private final int boxCols;
        private final int[] values;
        private final boolean[] fixed;
        private int scroll;
        private int digit = 1;

        Sudoku(Params params, Random random) {
            this(params.number("size", 4) >= 9 ? 9 : params.number("size", 4) >= 6 ? 6 : 4, params, random);
        }

        private Sudoku(int n, Params params, Random random) {
            super(Math.min(6, n), n);
            this.n = n;
            boxRows = n == 9 ? 3 : 2;
            boxCols = n / boxRows;
            values = new int[n * n];
            fixed = new boolean[values.length];
            List<Integer> digits = new ArrayList<>();
            List<Integer> cells = new ArrayList<>();
            for (int i = 1; i <= n; i++)
                digits.add(i);
            Collections.shuffle(digits, random);
            List<Integer> rowOrder = order(n, boxRows, random);
            List<Integer> colOrder = order(n, boxCols, random);
            for (int i = 0; i < values.length; i++) {
                int r = rowOrder.get(i / cols);
                int c = colOrder.get(i % cols);
                values[i] = digits.get((boxCols * (r % boxRows) + r / boxRows + c) % cols);
                fixed[i] = true;
                cells.add(i);
            }
            Collections.shuffle(cells, random);
            for (int cell : cells.subList(0, clamp(params.number("holes", 6), 1, values.length))) {
                values[cell] = 0;
                fixed[cell] = false;
            }
        }

        /** Mélange les groupes, puis l'intérieur de chaque groupe : la grille reste valide. */
        private static List<Integer> order(int size, int group, Random random) {
            List<Integer> groups = new ArrayList<>();
            for (int i = 0; i < size / group; i++)
                groups.add(i);
            Collections.shuffle(groups, random);
            List<Integer> out = new ArrayList<>();
            for (int g : groups) {
                List<Integer> inside = new ArrayList<>();
                for (int i = 0; i < group; i++)
                    inside.add(g * group + i);
                Collections.shuffle(inside, random);
                out.addAll(inside);
            }
            return out;
        }

        private boolean solved() {
            for (int a = 0; a < values.length; a++) {
                if (values[a] == 0)
                    return false;
                for (int b = a + 1; b < values.length; b++) {
                    boolean box = a / cols / boxRows == b / cols / boxRows && a % cols / boxCols == b % cols / boxCols;
                    if (values[a] == values[b] && (a / cols == b / cols || a % cols == b % cols || box))
                        return false;
                }
            }
            return true;
        }

        @Override
        Cell at(int index) {
            if (n == 9 && index >= VIEW * n)
                return control(index - VIEW * n);
            index += scroll * n;
            if (values[index] == 0)
                return new Cell("sudoku-empty");
            int box = index / cols / boxRows * (cols / boxCols) + index % cols / boxCols;
            return new Cell((fixed[index] ? "sudoku-fixed:" : "sudoku-player:") + box, values[index], "&f" + values[index]);
        }

        private Cell control(int slot) {
            return slot == 0 ? new Cell(scroll > 0 ? "scroll-up" : "border")
                    : slot == 3 ? new Cell("digit-less")
                    : slot == 4 ? new Cell("digit", digit, "&e" + digit)
                    : slot == 5 ? new Cell("digit-more")
                    : new Cell(slot == 8 && scroll < n - VIEW ? "scroll-down" : "border");
        }

        @Override
        void press(int index, long now) {
            if (n == 9 && index >= VIEW * n) {
                int slot = index - VIEW * n;
                scroll = clamp(scroll + (slot == 8 ? 2 : slot == 0 ? -2 : 0), 0, n - VIEW);
                digit = (digit - 1 + (slot == 5 ? 1 : slot == 3 ? n - 1 : 0)) % n + 1;
                return;
            }
            index += scroll * n;
            if (fixed[index])
                return;
            values[index] = n < 9 ? (values[index] + 1) % (n + 1) : values[index] == digit ? 0 : digit;
            if (solved())
                win();
        }
    }

    /** Labyrinthe plus grand que l'écran : la vue suit le joueur, qui clique sur une case en ligne droite. */
    static final class Maze extends Grid {
        private final int width;
        private final int height;
        private final boolean[] open;
        private final int limit;
        private int x = 1;
        private int y = 1;
        private int moves;

        Maze(Params params, Random random) {
            super(5, 9);
            width = clamp(params.number("width", 11), 5, 99) | 1;
            height = clamp(params.number("height", 11), 5, 99) | 1;
            limit = params.number("max-moves", 0);
            open = new boolean[width * height];
            List<Integer> path = new ArrayList<>();
            path.add(width + 1);
            open[width + 1] = true;
            while (!path.isEmpty()) {
                int cell = path.get(path.size() - 1);
                List<int[]> next = new ArrayList<>();
                for (int[] d : new int[][]{{0, 1}, {1, 0}, {0, -1}, {-1, 0}})
                    if (inside(cell % width + 2 * d[0], cell / width + 2 * d[1]) && !open[cell + 2 * d[0] + 2 * d[1] * width])
                        next.add(d);
                if (next.isEmpty()) {
                    path.remove(path.size() - 1);
                    continue;
                }
                int[] d = next.get(random.nextInt(next.size()));
                int step = d[0] + d[1] * width;
                open[cell + step] = open[cell + 2 * step] = true;
                path.add(cell + 2 * step);
            }
        }

        private boolean inside(int cx, int cy) {
            return cx > 0 && cy > 0 && cx < width - 1 && cy < height - 1;
        }

        boolean isOpen(int cx, int cy) {
            return inside(cx, cy) && open[cy * width + cx];
        }

        @Override
        Cell at(int index) {
            int cx = x + index % cols - 4;
            int cy = y + index / cols - 2;
            if (cx == x && cy == y)
                return new Cell("maze-player");
            if (cx == width - 2 && cy == height - 2)
                return new Cell("maze-exit");
            return new Cell(isOpen(cx, cy) ? "maze-path" : "maze-wall");
        }

        @Override
        void press(int index, long now) {
            int dx = index % cols - 4;
            int dy = index / cols - 2;
            if ((dx == 0) == (dy == 0))
                return;
            for (int i = Math.max(Math.abs(dx), Math.abs(dy)); i > 0 && isOpen(x + Integer.signum(dx), y + Integer.signum(dy)); i--) {
                x += Integer.signum(dx);
                y += Integer.signum(dy);
            }
            moves++;
            if (x == width - 2 && y == height - 2)
                win();
            else if (limit > 0 && moves >= limit)
                lose();
        }
    }

    /** Deviner un nombre dans le chat. */
    static final class GuessNumber extends Challenge {
        private final int min;
        private final int max;
        private final int secret;
        private int left;

        GuessNumber(Params params, Random random) {
            min = params.number("min", 1);
            max = Math.max(min, params.number("max", 100));
            secret = min + random.nextInt(max - min + 1);
            left = Math.max(1, params.number("guesses", 8));
        }

        @Override
        public boolean chat() {
            return true;
        }

        @Override
        public void start(long now) {
            say("guess.start", "min", min, "max", max, "left", left);
        }

        @Override
        public void answer(String text) {
            int guess;
            try {
                guess = Integer.parseInt(text.trim());
            } catch (NumberFormatException invalid) {
                say("guess.invalid", "min", min, "max", max);
                return;
            }
            if (guess == secret) {
                win();
            } else if (--left <= 0) {
                say("guess.lost", "answer", secret);
                lose();
            } else {
                say(guess < secret ? "guess.more" : "guess.less", "left", left);
            }
        }
    }

    /** Défi dans le monde : cliquer sur des blocs, dans l'ordre ou non. */
    static final class Blocks extends Challenge {
        private final List<String> blocks;
        private final boolean ordered;
        private final int total;

        Blocks(Params params) {
            blocks = new ArrayList<>();
            for (String block : params.texts("blocks"))
                blocks.add(block.replace(" ", ""));
            ordered = params.flag("ordered", true);
            total = blocks.size();
            if (total == 0)
                throw new IllegalArgumentException("chasse aux blocs sans aucun bloc choisi");
        }

        @Override
        public void start(long now) {
            say("blocks.start", "total", total);
        }

        @Override
        public boolean block(String position) {
            if (!blocks.contains(position))
                return false;
            if (ordered && !blocks.get(0).equals(position)) {
                lose();
                return true;
            }
            blocks.remove(position);
            say("blocks.found", "found", total - blocks.size(), "total", total);
            if (blocks.isEmpty())
                win();
            return true;
        }
    }
}
