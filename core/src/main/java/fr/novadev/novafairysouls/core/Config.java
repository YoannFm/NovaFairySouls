package fr.novadev.novafairysouls.core;

import fr.novadev.novafairysouls.api.Params;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Function;

/** Tous les fichiers de réglages. Un rechargement crée un nouvel objet : si un fichier est invalide, l'ancien reste en place. */
public final class Config {

    public static final String ID = "[a-z0-9_-]{1,64}";

    public final Params main;
    public final Params messages;
    public final Params difficulties;
    public final Params categories;
    public final Params questions;
    /** Fairy Souls par identifiant, dans l'ordre alphabétique. */
    public final Map<String, Soul> souls = new ConcurrentSkipListMap<>();
    private final File folder;

    /** @param bundled fichiers fournis dans le jar, null si absent */
    public Config(File folder, Function<String, InputStream> bundled) throws IOException {
        this.folder = folder;
        File soulFolder = new File(folder, "souls");
        if (!soulFolder.exists())
            install("souls/exemple.yml", bundled);
        main = load("config.yml", bundled, true);
        messages = load("messages.yml", bundled, true);
        difficulties = load("difficulties.yml", bundled, true);
        categories = load("categories.yml", bundled, false);
        questions = load("questions.yml", bundled, false);
        File[] files = soulFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        for (File file : files == null ? new File[0] : files) {
            String id = file.getName().substring(0, file.getName().length() - 4);
            if (!id.matches(ID))
                throw new IOException("nom de fichier invalide (minuscules, chiffres, - et _) : " + file);
            souls.put(id, new Soul(id, read(file)));
        }
    }

    private void install(String name, Function<String, InputStream> bundled) throws IOException {
        File file = new File(folder, name);
        if (file.exists())
            return;
        Files.createDirectories(file.getParentFile().toPath());
        try (InputStream in = bundled.apply(name)) {
            Files.copy(in, file.toPath());
        }
    }

    /** @param complete une clé absente du fichier prend la valeur fournie dans le jar */
    private Params load(String name, Function<String, InputStream> bundled, boolean complete) throws IOException {
        install(name, bundled);
        Params defaults = null;
        if (complete)
            try (Reader reader = new InputStreamReader(bundled.apply(name), StandardCharsets.UTF_8)) {
                defaults = new Params(parse(reader), null);
            }
        return new Params(read(new File(folder, name)), defaults);
    }

    private static Map<String, Object> read(File file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            return parse(reader);
        } catch (RuntimeException invalid) {
            throw new IOException(file.getName() + " : " + invalid.getMessage(), invalid);
        }
    }

    private static Map<String, Object> parse(Reader reader) {
        Object loaded = new Yaml().load(reader);
        return loaded == null ? new LinkedHashMap<String, Object>() : Params.copy(new Yaml().<Map<String, Object>>load(new Yaml().dump(loaded)));
    }

    public void save(Soul soul) throws IOException {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setAllowUnicode(true);
        File file = new File(folder, "souls/" + soul.id + ".yml");
        File temporary = new File(folder, "souls/" + soul.id + ".tmp");
        // Copie : sans elle, YAML écrirait des ancres (&id001) pour les listes partagées.
        Files.write(temporary.toPath(), new Yaml(options).dump(Params.copy(soul.raw())).getBytes(StandardCharsets.UTF_8));
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        souls.put(soul.id, soul);
    }

    public void delete(Soul soul) throws IOException {
        Files.deleteIfExists(new File(folder, "souls/" + soul.id + ".yml").toPath());
        souls.remove(soul.id);
    }

    /** Limites d'une soul : les siennes, puis celles de sa difficulté, puis celles de config.yml. */
    public Params limits(Soul soul) {
        return soul.params().section("limits").withParent(difficulties.section(soul.difficulty() + ".limits")).withParent(main.section("limits"));
    }

    /** Réglages d'un défi : les siens, puis ceux de sa difficulté, puis ceux de config.yml. */
    public Params challenge(Soul soul, Params challenge) {
        String type = challenge.text("type", "?");
        String level = challenge.text("difficulty", soul.difficulty());
        return challenge.withParent(difficulties.section(level + "." + type)).withParent(main.section("challenges." + type));
    }

    public Params category(Soul soul) {
        return categories.section(soul.category());
    }

    /** Nombre de souls actives par catégorie. */
    public Map<String, Integer> categoryTotals() {
        Map<String, Integer> out = new TreeMap<>();
        for (Soul soul : souls.values())
            if (soul.enabled())
                out.merge(soul.category(), 1, Integer::sum);
        return Collections.unmodifiableMap(out);
    }
}
