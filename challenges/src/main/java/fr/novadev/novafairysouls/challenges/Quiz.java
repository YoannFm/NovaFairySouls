package fr.novadev.novafairysouls.challenges;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Params;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Suite de questions : connaissances, calculs et énigmes. Réponse dans le chat, ou au clic si la question a des choix. */
final class Quiz extends Challenge {

    static final class Question {
        final String text;
        final List<String> answers;
        final List<String> choices;
        final List<String> hints;

        Question(String text, List<String> answers, List<String> choices, List<String> hints) {
            this.text = text;
            this.answers = answers;
            this.choices = choices;
            this.hints = hints;
        }

        static Question of(Params params) {
            List<String> answers = params.texts("answers");
            answers.addAll(params.texts("answer"));
            if (answers.isEmpty())
                throw new IllegalArgumentException("question sans réponse : " + params.text("text", "?"));
            return new Question(params.text("text", "?"), answers, params.texts("choices"), params.texts("hints"));
        }

        boolean accepts(String text) {
            for (String answer : answers)
                if (normalize(answer).equals(normalize(text)))
                    return true;
            return false;
        }
    }

    private final List<Question> questions;
    private final Random random;
    private final int required;
    private final int tries;
    private final String hintWord;
    private List<String> choices = Collections.emptyList();
    private int index;
    private int good;
    private int wrong;
    private int hint;

    Quiz(List<Question> questions, Params params, Random random) {
        if (questions.isEmpty())
            throw new IllegalArgumentException("aucune question disponible");
        this.questions = questions;
        this.random = random;
        // Avec ses propres questions, le défi les pose toutes : count et required du niveau ne valent que pour la banque.
        Object own = params.raw().get("required");
        int wanted = params.list("questions").isEmpty() || own != null ? params.number("required", questions.size()) : questions.size();
        this.required = Grid.clamp(wanted, 1, questions.size());
        this.tries = Math.max(1, params.number("tries", 1));
        this.hintWord = params.text("hint-word", "indice");
    }

    /** Questions écrites dans le défi, sinon tirées de la banque selon les thèmes et le niveau. */
    static List<Question> pick(Params params, Params bank, String defaultTheme, Random random) {
        List<Params> found = params.list("questions");
        boolean own = !found.isEmpty();
        if (!own) {
            List<String> themes = params.texts("themes");
            if (themes.isEmpty() && !defaultTheme.isEmpty())
                themes.add(defaultTheme);
            if (themes.isEmpty())
                themes.addAll(params.texts("default-themes"));
            List<Params> all = new ArrayList<>();
            for (String theme : themes)
                all.addAll(bank.list(theme));
            List<String> levels = params.texts("question-levels");
            for (Params question : all)
                if (levels.isEmpty() || levels.contains(question.text("level", "normal")))
                    found.add(question);
            if (found.isEmpty())
                found = all;
        }
        if (params.flag("random", !own))
            Collections.shuffle(found, random);
        int count = own && params.raw().get("count") == null ? found.size() : params.number("count", 3);
        List<Question> out = new ArrayList<>();
        for (Params question : found.subList(0, Grid.clamp(count, 0, found.size())))
            out.add(Question.of(question));
        return out;
    }

    static String normalize(String text) {
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
        String number = plain.replace(',', '.').replace(" ", "");
        return number.matches("-?\\d+(\\.\\d+)?") ? new java.math.BigDecimal(number).stripTrailingZeros().toPlainString() : plain;
    }

    @Override
    public void start(long now) {
        ask();
    }

    private void ask() {
        Question question = questions.get(index);
        wrong = 0;
        hint = 0;
        choices = new ArrayList<>(question.choices);
        Collections.shuffle(choices, random);
        say("quiz.question", "number", index + 1, "total", questions.size(), "text", question.text);
        if (!question.hints.isEmpty())
            say("quiz.hint-available", "word", hintWord);
        redraw();
    }

    @Override
    public int size() {
        return choices.isEmpty() ? 0 : 18;
    }

    @Override
    public boolean chat() {
        return choices.isEmpty();
    }

    @Override
    public Cell cell(int slot) {
        if (slot == 4)
            return new Cell("question", 1, "&e" + questions.get(index).text);
        int choice = slot - 9;
        return choice >= 0 && choice < choices.size() ? new Cell("choice:" + choice, 1, "&f" + choices.get(choice)) : null;
    }

    @Override
    public void click(int slot, long now) {
        int choice = slot - 9;
        if (state() == State.RUNNING && choice >= 0 && choice < choices.size())
            answer(choices.get(choice));
    }

    @Override
    public void answer(String text) {
        Question question = questions.get(index);
        if (question.accepts(text)) {
            good++;
            say("quiz.good");
            next();
        } else if (!question.hints.isEmpty() && normalize(text).equals(normalize(hintWord))) {
            if (!showHint(question))
                say("quiz.no-hint");
        } else if (++wrong < tries) {
            say("quiz.wrong", "left", tries - wrong);
            showHint(question);
        } else {
            say("quiz.failed");
            next();
        }
    }

    private boolean showHint(Question question) {
        if (hint >= question.hints.size())
            return false;
        say("quiz.hint", "text", question.hints.get(hint++));
        return true;
    }

    private void next() {
        index++;
        int left = questions.size() - index;
        if (good + left < required) {
            index--;
            lose();
        } else if (left == 0) {
            index--;
            win();
        } else {
            ask();
        }
    }

    @Override
    public int score() {
        return good * 100 / questions.size();
    }
}
