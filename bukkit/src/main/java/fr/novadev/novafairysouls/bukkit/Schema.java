package fr.novadev.novafairysouls.bukkit;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Réglages proposés par les écrans de configuration, sous la forme "clé:sorte:options".
 * b oui/non, n nombre (min:max:pas), c un choix, m plusieurs choix, t texte, l liste de textes, i objet, x matériau, p blocs du monde.
 * Les noms affichés sont dans messages.yml, section « fields ».
 */
final class Schema {

    static final String SOUL = "name:t enabled:b category:c:categories difficulty:c:levels";
    static final String LIMITS = "time-seconds:n:0:86400:10 max-attempts:n:0:1000:1 cooldown-seconds:n:0:2592000:5 retry-after-fail:b "
            + "replay-after-success:b on-timeout:c:FAIL|COUNT|IGNORE on-abandon:c:FAIL|COUNT|IGNORE on-disconnect:c:COUNT|IGNORE fail-rewards:n:0:1000:1 close-abandons:b";
    static final String LEVEL_TIME = " time-seconds:n:0:86400:10";
    static final String CATEGORY = "name:t material:x";
    static final String QUESTION = "text:t answers:l choices:l hints:l level:c:levels";
    static final String SETTINGS = "progress:c:PROFILE|ACCOUNT rewards-after-crash:c:HOLD|GIVE effects.chat:b effects.title:b effects.actionbar:b effects.sound:b "
            + "effects.particle:b effects.bossbar:b abandon-word:t cancel-word:t default-texture:t menu.missing-material:x top-size:n:1:50:1 history-size:n:1:50:1 novaprofil.lore:l";

    private static final String QUIZ = "themes:m:themes question-levels:m:levels count:n:1:50:1 required:n:1:50:1 tries:n:1:50:1 random:b hint-word:t";
    private static final String MATH = "min:n:0:100000:1 max:n:1:100000:5 max-factor:n:2:1000:1 count:n:1:50:1 required:n:1:50:1 tries:n:1:50:1";
    static final Map<String, String> CHALLENGES = map(
            "tictactoe", "mistakes:n:0:100:5 draw:c:replay|win|lose first:c:player|ai",
            "connect4", "mistakes:n:0:100:5 depth:n:1:7:1 draw:c:replay|win|lose first:c:player|ai",
            "rps", "skill:n:-100:100:10 rounds:n:1:20:1",
            "memory", "pairs:n:2:27:1 mistakes-allowed:n:0:500:1 show-millis:n:200:10000:100",
            "simon", "colors:n:2:9:1 start:n:1:50:1 length:n:1:50:1 speed-millis:n:200:3000:50",
            "reflex", "targets:n:1:200:1 misses-allowed:n:0:200:1 delay-millis:n:100:10000:100 window-millis:n:200:10000:50 rows:n:1:6:1",
            "speed", "targets:n:1:500:1 seconds:n:1:600:1 misses-allowed:n:0:200:1 rows:n:1:6:1",
            "puzzle", "size:n:2:6:1 shuffle:n:1:1000:5 max-moves:n:0:10000:5",
            "lights", "size:n:2:6:1 presses:n:1:36:1",
            "sudoku", "size:c:4|6|9 holes:n:1:81:1",
            "maze", "width:n:5:99:2 height:n:5:99:2 max-moves:n:0:10000:5",
            "guess", "min:n:-100000:100000:1 max:n:-100000:100000:10 guesses:n:1:100:1",
            "blocks", "blocks:p ordered:b",
            "quiz", QUIZ,
            "riddle", QUIZ,
            "math", "operations:m:add|sub|mul|div|mixed|equation|sequence " + MATH,
            "sequence", MATH);
    private static final Map<String, String> CONDITIONS = map(
            "soul", "name:c:souls",
            "count", "value:n:1:10000:1",
            "category", "name:c:categories value:n:1:10000:1",
            "wins", "value:n:1:100000:1",
            "challenge", "name:c:types value:n:1:100000:1",
            "level", "value:n:1:100000:1",
            "permission", "name:t",
            "world", "name:m:worlds",
            "statistic", "name:t target:t value:n:1:1000000000:10",
            "stat", "name:t value:n:1:1000000000:1",
            "all", "", "any", "", "not", "");
    private static final Map<String, String> REWARDS = map(
            "command", "value:l",
            "item", "value:i amount:n:1:2304:1 name:t lore:l",
            "money", "value:n:0:1000000000:100",
            "xp", "value:n:0:1000000:10 levels:b",
            "permission", "value:t",
            "message", "value:l",
            "statistic", "name:t value:n:-1000000:1000000:1",
            "event", "value:t");

    private Schema() {
    }

    static Map<String, String> of(String kind) {
        return switch (kind) {
            case "challenges" -> CHALLENGES;
            case "conditions" -> CONDITIONS;
            case "rewards" -> REWARDS;
            default -> Map.of();
        };
    }

    /** Réglages communs à tous les éléments d'une liste. */
    static String common(String kind) {
        return switch (kind) {
            case "challenges" -> " difficulty:c:levels" + LEVEL_TIME;
            case "conditions" -> " message:t";
            case "rewards" -> " when:c:success|fail|replay max-attempts:n:0:1000:1 max-seconds:n:0:86400:5 min-score:n:0:100:5 difficulties:m:levels";
            default -> "";
        };
    }

    private static Map<String, String> map(String... pairs) {
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2)
            out.put(pairs[i], pairs[i + 1]);
        return out;
    }
}
