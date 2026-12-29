package fr.novadev.novafairysouls.storage;

import fr.novadev.novafairysouls.api.FairySoulsAPI.HistoryEntry;
import fr.novadev.novafairysouls.api.FairySoulsAPI.Rank;
import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.storage.PlayerData.Change;
import fr.novadev.novafairysouls.storage.PlayerData.Claim;

import java.io.File;
import java.util.List;

/** Données des joueurs. Toutes les méthodes sont appelées depuis un seul thread, jamais celui du serveur. */
public interface Storage extends AutoCloseable {

    /** @param settings section « storage » de config.yml */
    static Storage open(Params settings, File folder) throws Exception {
        String type = settings.text("type", "SQLITE").toUpperCase(java.util.Locale.ROOT);
        switch (type) {
            case "YAML":
                return new YamlStorage(new File(folder, "data"));
            case "SQLITE":
                return new SqlStorage("org.sqlite.JDBC", "jdbc:sqlite:" + new File(folder, "data.db").getAbsolutePath(), null, null);
            case "MYSQL":
            case "MARIADB":
                String url = "://" + settings.text("host", "localhost") + ":" + settings.number("port", 3306) + "/"
                        + settings.text("database", "novafairysouls") + "?" + settings.text("options", "useSSL=false&characterEncoding=utf8");
                return new SqlStorage(type.equals("MYSQL") ? "com.mysql.cj.jdbc.Driver" : "org.mariadb.jdbc.Driver",
                        "jdbc:" + type.toLowerCase(java.util.Locale.ROOT) + url,
                        settings.text("username", "root"), settings.text("password", ""));
            default:
                throw new IllegalArgumentException("storage.type inconnu : " + type);
        }
    }

    PlayerData load(String owner) throws Exception;

    /** Nom affiché dans les classements. */
    void name(String owner, String name) throws Exception;

    /** Enregistre la récupération et compte "collected". Faux si elle l'était déjà : c'est ce qui empêche les doublons. */
    boolean claim(String owner, String soul, Claim claim) throws Exception;

    /** Fait passer les récompenses d'un état à un autre. Faux si elles n'étaient pas dans l'état {@code from}. */
    boolean state(String owner, String soul, int from, int to) throws Exception;

    void record(String owner, List<Change> changes, HistoryEntry entry) throws Exception;

    /** Efface tout, ou une seule Fairy Soul si {@code soul} n'est pas null. */
    void reset(String owner, String soul) throws Exception;

    List<Rank> top(String value, boolean ascending, int limit) throws Exception;

    /** Valeurs propres à une soul, effacées avec elle. */
    static String[] soulValues(String soul) {
        return new String[]{"attempts:" + soul, "wins:" + soul, "last:" + soul, "best:" + soul, "fails:" + soul, "failrewards:" + soul};
    }
}
