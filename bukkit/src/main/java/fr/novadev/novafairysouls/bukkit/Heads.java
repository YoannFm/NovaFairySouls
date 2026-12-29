package fr.novadev.novafairysouls.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Skull;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Têtes texturées, dans le monde et dans les menus. */
final class Heads {

    private static final Pattern SKIN = Pattern.compile("https?://textures\\.minecraft\\.net/texture/([0-9a-fA-F]+)");

    private Heads() {
    }

    /**
     * Adresse du skin à partir d'une valeur base64 (minecraft-heads.com), d'une adresse textures.minecraft.net ou de son seul code.
     * Null si le texte n'est rien de tout ça.
     */
    static URL skin(String texture) {
        String text = texture.trim();
        if (text.matches("[0-9a-fA-F]{50,64}"))
            text = "http://textures.minecraft.net/texture/" + text;
        else if (!text.startsWith("http"))
            try {
                text = new String(Base64.getDecoder().decode(text), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException invalid) {
                return null;
            }
        Matcher matcher = SKIN.matcher(text);
        try {
            return matcher.find() ? URI.create("http://textures.minecraft.net/texture/" + matcher.group(1)).toURL() : null;
        } catch (MalformedURLException impossible) {
            return null;
        }
    }

    private static PlayerProfile profile(String texture) {
        URL skin = skin(texture);
        if (skin == null)
            return null;
        // UUID tiré de la texture : deux têtes identiques s'empilent et le client garde le skin en cache.
        PlayerProfile profile = Bukkit.createPlayerProfile(UUID.nameUUIDFromBytes(skin.toString().getBytes(StandardCharsets.UTF_8)), "FairySoul");
        profile.getTextures().setSkin(skin);
        return profile;
    }

    static ItemStack item(String texture) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        PlayerProfile profile = profile(texture);
        if (profile != null && item.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwnerProfile(profile);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Pose la tête, ou change seulement la texture si une tête est déjà là (son orientation est gardée). */
    static void place(Location location, String texture) {
        Block block = location.getBlock();
        if (block.getType() != Material.PLAYER_HEAD && block.getType() != Material.PLAYER_WALL_HEAD)
            block.setType(Material.PLAYER_HEAD, false);
        PlayerProfile profile = profile(texture);
        if (profile != null && block.getState() instanceof Skull skull) {
            skull.setOwnerProfile(profile);
            skull.update(true, false);
        }
    }

    static String key(Block block) {
        return block.getWorld().getName() + "," + block.getX() + "," + block.getY() + "," + block.getZ();
    }

    /** Lieu d'un texte "monde,x,y,z", ou null si le monde n'est pas chargé ou si le texte est invalide. */
    static Location location(String key) {
        String[] parts = key.split(",");
        World world = parts.length == 4 ? Bukkit.getWorld(parts[0]) : null;
        try {
            return world == null ? null : new Location(world, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException invalid) {
            return null;
        }
    }
}
