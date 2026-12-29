package fr.novadev.novafairysouls.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Réglages lus par chemin ("limits.time-seconds"). Une clé absente est cherchée dans le parent (préréglage, défaut...). */
public final class Params {

    public static final Params EMPTY = new Params(Collections.<String, Object>emptyMap(), null);

    private final Map<String, Object> map;
    private final Params parent;

    public Params(Map<String, Object> map, Params parent) {
        this.map = map;
        this.parent = parent;
    }

    /** Copie modifiable d'un objet YAML : clés en texte, listes et maps recopiées. */
    @SuppressWarnings("unchecked")
    public static <T> T copy(T value) {
        if (value instanceof Map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet())
                out.put(String.valueOf(entry.getKey()), copy(entry.getValue()));
            return (T) out;
        }
        if (value instanceof List) {
            List<Object> out = new ArrayList<>();
            for (Object item : (List<?>) value)
                out.add(copy(item));
            return (T) out;
        }
        return value;
    }

    /** Contenu propre à ce niveau, sans le parent. */
    public Map<String, Object> raw() {
        return map;
    }

    public Object get(String path) {
        Object value = map;
        for (String key : path.split("\\."))
            value = value instanceof Map ? ((Map<?, ?>) value).get(key) : null;
        return value != null || parent == null ? value : parent.get(path);
    }

    public String text(String path, String otherwise) {
        Object value = get(path);
        return value == null ? otherwise : String.valueOf(value);
    }

    public int number(String path, int otherwise) {
        return (int) decimal(path, otherwise);
    }

    public double decimal(String path, double otherwise) {
        Object value = get(path);
        if (value instanceof Number)
            return ((Number) value).doubleValue();
        try {
            return value == null ? otherwise : Double.parseDouble(value.toString().trim());
        } catch (NumberFormatException invalid) {
            return otherwise;
        }
    }

    public boolean flag(String path, boolean otherwise) {
        Object value = get(path);
        return value == null ? otherwise : Boolean.parseBoolean(value.toString());
    }

    /** Liste de textes ; une valeur seule devient une liste d'un élément. */
    public List<String> texts(String path) {
        Object value = get(path);
        List<String> out = new ArrayList<>();
        if (value instanceof List)
            for (Object item : (List<?>) value)
                out.add(String.valueOf(item));
        else if (value != null)
            out.add(value.toString());
        return out;
    }

    /** Sous-section, avec le même repli sur le parent. */
    public Params section(String path) {
        Object value = map;
        for (String key : path.split("\\."))
            value = value instanceof Map ? ((Map<?, ?>) value).get(key) : null;
        Params above = parent == null ? null : parent.section(path);
        return new Params(value instanceof Map ? asMap(value) : Collections.<String, Object>emptyMap(), above);
    }

    public List<Params> list(String path) {
        List<Params> out = new ArrayList<>();
        Object value = get(path);
        if (value instanceof List)
            for (Object item : (List<?>) value)
                if (item instanceof Map)
                    out.add(new Params(asMap(item), null));
        return out;
    }

    /** Ajoute un dernier recours, après les parents existants. */
    public Params withParent(Params above) {
        return new Params(map, parent == null ? above : parent.withParent(above));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return (Map<String, Object>) value;
    }
}
