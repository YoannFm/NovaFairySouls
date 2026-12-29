package fr.novadev.novafairysouls.core;

import fr.novadev.novafairysouls.api.Params;

import java.util.Map;

/** Une Fairy Soul : son fichier souls/&lt;id&gt;.yml, lu à la demande. */
public final class Soul {

    public final String id;
    private final Map<String, Object> raw;
    private final Params params;

    public Soul(String id, Map<String, Object> raw) {
        this.id = id;
        this.raw = raw;
        this.params = new Params(raw, null);
    }

    /** Contenu modifiable, à enregistrer avec {@link Config#save}. */
    public Map<String, Object> raw() {
        return raw;
    }

    public Params params() {
        return params;
    }

    public String name() {
        return params.text("name", id);
    }

    public String category() {
        return params.text("category", "default");
    }

    public String difficulty() {
        return params.text("difficulty", "normal");
    }

    public boolean enabled() {
        return params.flag("enabled", true);
    }

    /** "monde,x,y,z", ou vide si elle n'est pas placée. */
    public String location() {
        return params.text("location", "").replace(" ", "");
    }

    public String texture() {
        return params.text("texture", "");
    }
}
