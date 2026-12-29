package fr.novadev.novafairysouls;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.challenges.Challenges;
import fr.novadev.novafairysouls.core.Config;
import fr.novadev.novafairysouls.core.Soul;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Les fichiers livrés doivent fonctionner tels quels. */
class BundledConfigTest {

    @TempDir
    File folder;

    @Test
    void everyChallengeStartsAtEveryLevel() throws Exception {
        Config config = new Config(folder, name -> getClass().getResourceAsStream("/" + name));
        Challenges challenges = new Challenges(() -> config.questions);
        for (String level : List.of("very-easy", "easy", "normal", "hard", "expert")) {
            Soul soul = new Soul("t", Map.of("difficulty", level));
            assertTrue(config.limits(soul).number("time-seconds", 0) >= 60);
            assertEquals("COUNT", config.limits(soul).text("on-abandon", ""));
            for (String type : challenges.types()) {
                assertNotNull(config.messages.get("types." + type), type);
                if (type.equals("blocks"))
                    continue;
                assertFalse(config.difficulties.section(level + "." + type).raw().isEmpty(), level + "." + type);
                Challenge game = challenges.create(type, config.challenge(soul, new Params(Map.of("type", type), null)), new Random(1));
                game.start(0);
                for (Challenge.Text text : game.takeNotices())
                    assertNotNull(config.messages.get(text.key), text.key);
                for (int slot = 0; slot < game.size(); slot++)
                    if (game.cell(slot) != null)
                        assertNotNull(config.main.get("symbols." + game.cell(slot).symbol.split(":")[0]), game.cell(slot).symbol);
            }
        }
    }

    @Test
    void choicesContainAnAnswerAndExampleIsValid() throws Exception {
        Config config = new Config(folder, name -> getClass().getResourceAsStream("/" + name));
        for (String theme : config.questions.raw().keySet())
            for (Params question : config.questions.list(theme))
                if (!question.texts("choices").isEmpty())
                    assertTrue(question.texts("choices").stream().anyMatch(question.texts("answers")::contains), question.text("text", ""));
        Soul example = config.souls.get("exemple");
        assertFalse(example.enabled());
        assertEquals(9, example.params().list("rewards").size());
        assertEquals("diamond_sword[enchantments={sharpness:5}]", example.params().list("rewards").get(3).text("value", ""));
        for (Params challenge : example.params().list("challenges"))
            new Challenges(() -> config.questions).create(challenge.text("type", ""), config.challenge(example, challenge), new Random(1));
        Map<String, Object> raw = new LinkedHashMap<>(example.raw());
        config.save(new Soul("copie", raw));
        assertEquals(raw, new Config(folder, name -> getClass().getResourceAsStream("/" + name)).souls.get("copie").raw());
    }
}