package fr.novadev.novafairysouls.challenges;

import fr.novadev.novafairysouls.api.Challenge;

/** Défi joué dans une grille centrée d'au plus 6 lignes et 9 colonnes. */
abstract class Grid extends Challenge {

    final int rows;
    final int cols;

    Grid(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
    }

    /** Case de la grille : ligne * cols + colonne. */
    abstract Cell at(int index);

    abstract void press(int index, long now);

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private int index(int slot) {
        int col = slot % 9 - (9 - cols) / 2;
        return slot < 0 || slot >= size() || col < 0 || col >= cols ? -1 : slot / 9 * cols + col;
    }

    @Override
    public final int size() {
        return rows * 9;
    }

    @Override
    public final Cell cell(int slot) {
        int index = index(slot);
        return index < 0 ? null : at(index);
    }

    @Override
    public final void click(int slot, long now) {
        int index = index(slot);
        if (index >= 0 && state() == State.RUNNING) {
            press(index, now);
            redraw();
        }
    }
}
