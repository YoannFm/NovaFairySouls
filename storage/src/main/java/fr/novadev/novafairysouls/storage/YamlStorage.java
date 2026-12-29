package fr.novadev.novafairysouls.storage;

import fr.novadev.novafairysouls.api.FairySoulsAPI.HistoryEntry;
import fr.novadev.novafairysouls.api.FairySoulsAPI.Rank;
import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.storage.PlayerData.Change;
import fr.novadev.novafairysouls.storage.PlayerData.Claim;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Un fichier par propriétaire, tous gardés en mémoire pour les classements. Pour un petit serveur seul. */
final class YamlStorage implements Storage {

    private static final class Entry {
        String name = "?";
        PlayerData data = new PlayerData();
    }

    private final File folder;
    private final Map<String, Entry> entries = new HashMap<>();

    YamlStorage(File folder) throws IOException {
        this.folder = folder;
        Files.createDirectories(folder.toPath());
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        for (File file : files == null ? new File[0] : files)
            entries.put(file.getName().substring(0, file.getName().length() - 4), read(file));
    }

    private static Entry read(File file) throws IOException {
        Map<String, Object> map;
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            map = Params.copy(new Yaml().<Map<String, Object>>load(reader));
        } catch (RuntimeException invalid) {
            // Ne surtout pas repartir de zéro : le fichier serait écrasé et les récompenses redonnées.
            throw new IOException("fichier de données illisible : " + file, invalid);
        }
        Params root = new Params(map == null ? Collections.<String, Object>emptyMap() : map, null);
        Entry entry = new Entry();
        entry.name = root.text("name", "?");
        // Pas de Params ici : les noms peuvent contenir des points.
        for (Map.Entry<String, Object> value : root.section("values").raw().entrySet())
            entry.data.values.put(value.getKey(), ((Number) value.getValue()).longValue());
        for (Map.Entry<String, Object> value : root.section("claims").raw().entrySet()) {
            List<?> c = (List<?>) value.getValue();
            entry.data.claims.put(value.getKey(), new Claim(number(c, 0), number(c, 1), number(c, 2), (int) number(c, 3), (int) number(c, 4)));
        }
        Object history = root.get("history");
        for (Object line : history instanceof List ? (List<?>) history : Collections.emptyList()) {
            List<?> h = (List<?>) line;
            entry.data.history.add(new HistoryEntry(String.valueOf(h.get(0)), String.valueOf(h.get(1)), number(h, 2), (int) number(h, 3), number(h, 4)));
        }
        return entry;
    }

    private static long number(List<?> list, int index) {
        return ((Number) list.get(index)).longValue();
    }

    private Entry entry(String owner) {
        return entries.computeIfAbsent(owner, key -> new Entry());
    }

    /** Écrit à côté puis remplace : un arrêt brutal ne laisse jamais un fichier à moitié écrit. */
    private void save(String owner) throws IOException {
        Entry entry = entry(owner);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("name", entry.name);
        root.put("values", new LinkedHashMap<>(entry.data.values));
        Map<String, Object> claims = new LinkedHashMap<>();
        for (Map.Entry<String, Claim> claim : entry.data.claims.entrySet()) {
            Claim c = claim.getValue();
            claims.put(claim.getKey(), row(c.at, c.attempts, c.millis, c.score, c.state));
        }
        root.put("claims", claims);
        List<Object> history = new ArrayList<>();
        for (HistoryEntry h : entry.data.history)
            history.add(row(h.soul, h.result, h.millis, h.score, h.at));
        root.put("history", history);
        Path target = new File(folder, owner + ".yml").toPath();
        Path temporary = new File(folder, owner + ".tmp").toPath();
        Files.write(temporary, new Yaml().dump(root).getBytes(StandardCharsets.UTF_8));
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private static List<Object> row(Object... values) {
        List<Object> out = new ArrayList<>();
        Collections.addAll(out, values);
        return out;
    }

    @Override
    public PlayerData load(String owner) {
        PlayerData source = entries.containsKey(owner) ? entries.get(owner).data : new PlayerData();
        PlayerData copy = new PlayerData();
        copy.values.putAll(source.values);
        copy.claims.putAll(source.claims);
        copy.history.addAll(source.history);
        return copy;
    }

    @Override
    public void name(String owner, String name) throws IOException {
        if (name.equals(entry(owner).name))
            return;
        entry(owner).name = name;
        save(owner);
    }

    @Override
    public boolean claim(String owner, String soul, Claim claim) throws IOException {
        PlayerData data = entry(owner).data;
        if (data.claims.putIfAbsent(soul, claim) != null)
            return false;
        Change collected = new Change(Change.Kind.ADD, "collected", 1);
        data.apply(Collections.singletonList(collected), null);
        try {
            save(owner);
        } catch (IOException error) {
            data.claims.remove(soul);
            data.apply(Collections.singletonList(new Change(Change.Kind.ADD, "collected", -1)), null);
            throw error;
        }
        return true;
    }

    @Override
    public boolean state(String owner, String soul, int from, int to) throws IOException {
        Map<String, Claim> claims = entry(owner).data.claims;
        Claim claim = claims.get(soul);
        if (claim == null || claim.state != from)
            return false;
        claims.put(soul, claim.state(to));
        try {
            save(owner);
        } catch (IOException error) {
            claims.put(soul, claim);
            throw error;
        }
        return true;
    }

    @Override
    public void record(String owner, List<Change> changes, HistoryEntry history) throws IOException {
        entry(owner).data.apply(changes, history);
        save(owner);
    }

    @Override
    public void reset(String owner, String soul) throws IOException {
        PlayerData data = entry(owner).data;
        if (soul == null) {
            entry(owner).data = new PlayerData();
        } else {
            if (data.claims.remove(soul) != null)
                data.apply(Collections.singletonList(new Change(Change.Kind.ADD, "collected", -1)), null);
            for (String name : Storage.soulValues(soul))
                data.values.remove(name);
            data.history.removeIf(line -> line.soul.equals(soul));
        }
        save(owner);
    }

    @Override
    public List<Rank> top(String value, boolean ascending, int limit) {
        List<Rank> out = new ArrayList<>();
        for (Entry entry : entries.values())
            if (entry.data.value(value) > 0)
                out.add(new Rank(entry.name, entry.data.value(value)));
        out.sort((a, b) -> ascending ? Long.compare(a.value, b.value) : Long.compare(b.value, a.value));
        return new ArrayList<>(out.subList(0, Math.min(limit, out.size())));
    }

    @Override
    public void close() {
        // Chaque modification est déjà écrite.
    }
}
