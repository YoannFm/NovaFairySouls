package fr.novadev.novafairysouls.bukkit;

/** Lien avec un autre plugin, déclaré dans META-INF/services. Activé seulement si ce plugin est présent. */
public interface Integration {

    /** Nom du plugin visé. */
    String plugin();

    void enable(FairySouls plugin);
}
