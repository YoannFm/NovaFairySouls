package fr.novadev.novafairysouls.storage;

import fr.novadev.novafairysouls.api.FairySoulsAPI.HistoryEntry;
import fr.novadev.novafairysouls.api.FairySoulsAPI.Rank;
import fr.novadev.novafairysouls.storage.PlayerData.Change;
import fr.novadev.novafairysouls.storage.PlayerData.Claim;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** SQLite, MySQL et MariaDB, avec les mêmes requêtes. shortcut: une seule connexion, prendre un pool si les écritures s'accumulent. */
final class SqlStorage implements Storage {

    private interface Work<T> {
        T run() throws SQLException;
    }

    private final String url;
    private final String user;
    private final String password;
    private Connection connection;

    SqlStorage(String driver, String url, String user, String password) throws Exception {
        Class.forName(driver);
        this.url = url;
        this.user = user;
        this.password = password;
        connect();
        update("CREATE TABLE IF NOT EXISTS nfs_owners (owner VARCHAR(36) PRIMARY KEY, name VARCHAR(64) NOT NULL)");
        update("CREATE TABLE IF NOT EXISTS nfs_claims (owner VARCHAR(36), soul VARCHAR(64), at BIGINT, attempts BIGINT, millis BIGINT,"
                + " score INT, delivered INT, PRIMARY KEY (owner, soul))");
        update("CREATE TABLE IF NOT EXISTS nfs_values (owner VARCHAR(36), name VARCHAR(128), amount BIGINT NOT NULL, PRIMARY KEY (owner, name))");
        update("CREATE TABLE IF NOT EXISTS nfs_history (owner VARCHAR(36), soul VARCHAR(64), result VARCHAR(16), millis BIGINT, score INT, at BIGINT)");
        index("nfs_values_top", "nfs_values (name, amount)");
        index("nfs_history_owner", "nfs_history (owner, at)");
    }

    /** MySQL ne connaît pas CREATE INDEX IF NOT EXISTS. */
    private void index(String name, String on) {
        try {
            update("CREATE INDEX " + name + " ON " + on);
        } catch (SQLException exists) {
            // Déjà créé au premier démarrage.
        }
    }

    private void connect() throws SQLException {
        connection = user == null ? DriverManager.getConnection(url) : DriverManager.getConnection(url, user, password);
    }

    private PreparedStatement prepare(String sql, Object... args) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        for (int i = 0; i < args.length; i++)
            statement.setObject(i + 1, args[i]);
        return statement;
    }

    private int update(String sql, Object... args) throws SQLException {
        try (PreparedStatement statement = prepare(sql, args)) {
            return statement.executeUpdate();
        }
    }

    /** Tout ou rien. Rouvre la connexion si le serveur SQL l'a fermée. */
    private <T> T transaction(Work<T> work) throws SQLException {
        if (!connection.isValid(3)) {
            close();
            connect();
        }
        connection.setAutoCommit(false);
        try {
            T result = work.run();
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException error) {
            connection.rollback();
            throw error;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    @Override
    public PlayerData load(String owner) throws SQLException {
        return transaction(() -> {
            PlayerData data = new PlayerData();
            try (PreparedStatement s = prepare("SELECT name, amount FROM nfs_values WHERE owner = ?", owner); ResultSet r = s.executeQuery()) {
                while (r.next())
                    data.values.put(r.getString(1), r.getLong(2));
            }
            try (PreparedStatement s = prepare("SELECT soul, at, attempts, millis, score, delivered FROM nfs_claims WHERE owner = ?", owner);
                 ResultSet r = s.executeQuery()) {
                while (r.next())
                    data.claims.put(r.getString(1), new Claim(r.getLong(2), r.getLong(3), r.getLong(4), r.getInt(5), r.getInt(6)));
            }
            List<HistoryEntry> history = new ArrayList<>();
            try (PreparedStatement s = prepare("SELECT soul, result, millis, score, at FROM nfs_history WHERE owner = ? ORDER BY at DESC LIMIT "
                    + PlayerData.HISTORY, owner); ResultSet r = s.executeQuery()) {
                while (r.next())
                    history.add(new HistoryEntry(r.getString(1), r.getString(2), r.getLong(3), r.getInt(4), r.getLong(5)));
            }
            data.history.addAll(history);
            return data;
        });
    }

    @Override
    public void name(String owner, String name) throws SQLException {
        transaction(() -> {
            if (update("UPDATE nfs_owners SET name = ? WHERE owner = ?", name, owner) == 0 && !exists("nfs_owners", owner, null))
                update("INSERT INTO nfs_owners (owner, name) VALUES (?, ?)", owner, name);
            return null;
        });
    }

    private boolean exists(String table, String owner, String soul) throws SQLException {
        try (PreparedStatement s = soul == null ? prepare("SELECT 1 FROM " + table + " WHERE owner = ?", owner)
                : prepare("SELECT 1 FROM " + table + " WHERE owner = ? AND soul = ?", owner, soul); ResultSet r = s.executeQuery()) {
            return r.next();
        }
    }

    @Override
    public boolean claim(String owner, String soul, Claim claim) throws SQLException {
        try {
            return transaction(() -> {
                if (exists("nfs_claims", owner, soul))
                    return false;
                update("INSERT INTO nfs_claims (owner, soul, at, attempts, millis, score, delivered) VALUES (?, ?, ?, ?, ?, ?, ?)",
                        owner, soul, claim.at, claim.attempts, claim.millis, claim.score, claim.state);
                change(owner, new Change(Change.Kind.ADD, "collected", 1));
                return true;
            });
        } catch (SQLException error) {
            // La clé primaire a tranché : un autre serveur vient d'enregistrer la même récupération.
            if (transaction(() -> exists("nfs_claims", owner, soul)))
                return false;
            throw error;
        }
    }

    @Override
    public boolean state(String owner, String soul, int from, int to) throws SQLException {
        return transaction(() -> update("UPDATE nfs_claims SET delivered = ? WHERE owner = ? AND soul = ? AND delivered = ?",
                to, owner, soul, from) == 1);
    }

    private void change(String owner, Change change) throws SQLException {
        String set = change.kind == Change.Kind.ADD ? "amount + ?" : change.kind == Change.Kind.SET ? "?" : null;
        Long old = null;
        try (PreparedStatement s = prepare("SELECT amount FROM nfs_values WHERE owner = ? AND name = ?", owner, change.name); ResultSet r = s.executeQuery()) {
            if (r.next())
                old = r.getLong(1);
        }
        if (old == null)
            update("INSERT INTO nfs_values (owner, name, amount) VALUES (?, ?, ?)", owner, change.name, change.value);
        else
            update("UPDATE nfs_values SET amount = " + (set == null ? "?" : set) + " WHERE owner = ? AND name = ?",
                    set == null ? change.apply(old) : change.value, owner, change.name);
    }

    @Override
    public void record(String owner, List<Change> changes, HistoryEntry entry) throws SQLException {
        transaction(() -> {
            for (Change change : changes)
                change(owner, change);
            if (entry != null)
                update("INSERT INTO nfs_history (owner, soul, result, millis, score, at) VALUES (?, ?, ?, ?, ?, ?)",
                        owner, entry.soul, entry.result, entry.millis, entry.score, entry.at);
            return null;
        });
    }

    @Override
    public void reset(String owner, String soul) throws SQLException {
        transaction(() -> {
            if (soul == null) {
                for (String table : new String[]{"nfs_claims", "nfs_values", "nfs_history"})
                    update("DELETE FROM " + table + " WHERE owner = ?", owner);
                return null;
            }
            if (update("DELETE FROM nfs_claims WHERE owner = ? AND soul = ?", owner, soul) > 0)
                change(owner, new Change(Change.Kind.ADD, "collected", -1));
            for (String name : Storage.soulValues(soul))
                update("DELETE FROM nfs_values WHERE owner = ? AND name = ?", owner, name);
            update("DELETE FROM nfs_history WHERE owner = ? AND soul = ?", owner, soul);
            return null;
        });
    }

    @Override
    public List<Rank> top(String value, boolean ascending, int limit) throws SQLException {
        return transaction(() -> {
            List<Rank> out = new ArrayList<>();
            try (PreparedStatement s = prepare("SELECT o.name, v.amount FROM nfs_values v JOIN nfs_owners o ON o.owner = v.owner"
                    + " WHERE v.name = ? AND v.amount > 0 ORDER BY v.amount " + (ascending ? "ASC" : "DESC") + " LIMIT " + limit, value);
                 ResultSet r = s.executeQuery()) {
                while (r.next())
                    out.add(new Rank(r.getString(1), r.getLong(2)));
            }
            return Collections.unmodifiableList(out);
        });
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
