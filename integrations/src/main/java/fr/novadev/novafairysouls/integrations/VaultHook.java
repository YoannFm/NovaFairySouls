package fr.novadev.novafairysouls.integrations;

import fr.novadev.novafairysouls.bukkit.FairySouls;
import fr.novadev.novafairysouls.bukkit.Integration;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.permission.Permission;
import org.bukkit.Bukkit;

/** Récompenses « money » et « permission ». Le service est cherché à chaque fois : l'économie peut démarrer après nous. */
public final class VaultHook implements Integration {

    @Override
    public String plugin() {
        return "Vault";
    }

    @Override
    public void enable(FairySouls plugin) {
        plugin.money((player, amount) -> {
            Economy economy = Bukkit.getServicesManager().load(Economy.class);
            if (economy == null || !economy.depositPlayer(player, amount).transactionSuccess())
                throw new IllegalStateException("dépôt de " + amount + " refusé par l'économie");
        });
        plugin.permission((player, node) -> {
            Permission permission = Bukkit.getServicesManager().load(Permission.class);
            if (permission == null || !permission.playerAdd(null, player, node))
                throw new IllegalStateException("permission " + node + " refusée");
        });
    }
}