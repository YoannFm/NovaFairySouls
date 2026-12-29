package fr.novadev.novafairysouls.bukkit;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Params;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.ChatColor;
import org.bukkit.Particle;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.function.Supplier;
import java.util.logging.Logger;

/** Textes et effets de messages.yml. */
final class Messages {

    private final Supplier<Params> messages;
    private final Supplier<Params> main;
    private final Logger logger;

    Messages(Supplier<Params> messages, Supplier<Params> main, Logger logger) {
        this.messages = messages;
        this.main = main;
        this.logger = logger;
    }

    /** Couleurs {@code &a} et {@code &#RRGGBB}. */
    static String color(String text) {
        StringBuilder out = new StringBuilder();
        java.util.regex.Matcher hex = java.util.regex.Pattern.compile("&#([0-9a-fA-F]{6})").matcher(text);
        while (hex.find())
            hex.appendReplacement(out, "&x&" + String.join("&", hex.group(1).split("")));
        return ChatColor.translateAlternateColorCodes('&', hex.appendTail(out).toString());
    }

    /** Remplace {nom} par sa valeur. Une valeur « @clé » est elle-même traduite. */
    private String fill(String text, Object... args) {
        for (int i = 0; i + 1 < args.length; i += 2) {
            String value = String.valueOf(args[i + 1]);
            text = text.replace("{" + args[i] + "}", value.startsWith("@") ? raw(value.substring(1), args) : value);
        }
        return text;
    }

    private String raw(String key, Object... args) {
        String text = messages.get().text(key, key);
        for (int i = 0; i + 1 < args.length; i += 2)
            if (!String.valueOf(args[i + 1]).startsWith("@"))
                text = text.replace("{" + args[i] + "}", String.valueOf(args[i + 1]));
        return text;
    }

    String text(String key, Object... args) {
        return color(fill(messages.get().text(key, key), args));
    }

    java.util.List<String> lines(String key, Object... args) {
        return messages.get().texts(key).stream().map(line -> color(fill(line, args))).toList();
    }

    void send(CommandSender to, String key, Object... args) {
        String text = text(key, args);
        if (!text.isEmpty())
            to.sendMessage(text("prefix") + text);
    }

    private boolean enabled(String effect) {
        return main.get().flag("effects." + effect, true);
    }

    /** Une clé peut être un simple message, ou une section chat / title / subtitle / actionbar / sound / particle. */
    void feedback(Player player, Challenge.Text text) {
        Object found = messages.get().get(text.key);
        if (!(found instanceof java.util.Map)) {
            if (enabled("chat"))
                send(player, text.key, text.args);
            return;
        }
        Params section = messages.get().section(text.key);
        String chat = section.text("chat", "");
        if (enabled("chat") && !chat.isEmpty())
            player.sendMessage(text("prefix") + color(fill(chat, text.args)));
        String title = color(fill(section.text("title", ""), text.args));
        String subtitle = color(fill(section.text("subtitle", ""), text.args));
        if (enabled("title") && !(title.isEmpty() && subtitle.isEmpty()))
            player.sendTitle(title, subtitle, 5, 40, 10);
        String bar = section.text("actionbar", "");
        if (enabled("actionbar") && !bar.isEmpty())
            player.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(TextComponent.fromLegacyText(color(fill(bar, text.args)))));
        sound(player, section.text("sound", ""));
        String[] particle = section.text("particle", "").split(";");
        if (enabled("particle") && !particle[0].isEmpty())
            try {
                player.spawnParticle(Particle.valueOf(particle[0].trim().toUpperCase(java.util.Locale.ROOT)), player.getLocation().add(0, 1, 0),
                        particle.length > 1 ? Integer.parseInt(particle[1].trim()) : 20, 0.5, 0.5, 0.5);
            } catch (IllegalArgumentException invalid) {
                logger.warning("messages.yml, " + text.key + ".particle : particule inconnue ou qui demande des options, " + particle[0]);
            }
    }

    /** "entity.player.levelup;volume;hauteur". Le nom de texte marche sur toutes les versions, pas l'énumération Sound. */
    private void sound(Player player, String sound) {
        String[] parts = sound.split(";");
        if (!enabled("sound") || parts[0].isEmpty())
            return;
        try {
            player.playSound(player.getLocation(), parts[0].trim(), parts.length > 1 ? Float.parseFloat(parts[1]) : 1, parts.length > 2 ? Float.parseFloat(parts[2]) : 1);
        } catch (IllegalArgumentException invalid) {
            logger.warning("messages.yml : son invalide, " + sound);
        }
    }
}
