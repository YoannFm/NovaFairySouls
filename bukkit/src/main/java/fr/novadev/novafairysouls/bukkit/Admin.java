package fr.novadev.novafairysouls.bukkit;

import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.core.Config;
import fr.novadev.novafairysouls.core.Engine;
import fr.novadev.novafairysouls.core.Soul;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Configuration complète en jeu. Les écrans sont construits à partir de {@link Schema} : un réglage de plus = un mot de plus là-bas.
 * Chaque clic enregistre tout de suite dans le fichier concerné.
 */
final class Admin {

    private static final int PAGE = 45;

    /** Fichier modifiable. */
    private interface Doc {
        /** Contenu actuel, ou null s'il n'existe plus. */
        Map<String, Object> root();

        void save(Map<String, Object> root, List<String> changed) throws IOException;
    }

    private record Button(ItemStack icon, Consumer<ClickType> action) {
    }

    private final FairySouls plugin;
    private final Messages messages;

    Admin(FairySouls plugin) {
        this.plugin = plugin;
        this.messages = plugin.messages();
    }

    private Config config() {
        return plugin.engine().config();
    }

    private Doc soulDoc(String id) {
        return new Doc() {
            @Override
            public Map<String, Object> root() {
                Soul soul = config().souls.get(id);
                return soul == null ? null : soul.raw();
            }

            @Override
            public void save(Map<String, Object> root, List<String> changed) throws IOException {
                plugin.save(new Soul(id, root));
            }
        };
    }

    private Doc fileDoc(String name) {
        return new Doc() {
            @Override
            public Map<String, Object> root() {
                return switch (name) {
                    case "config.yml" -> config().main.raw();
                    case "messages.yml" -> config().messages.raw();
                    case "difficulties.yml" -> config().difficulties.raw();
                    case "categories.yml" -> config().categories.raw();
                    default -> config().questions.raw();
                };
            }

            @Override
            public void save(Map<String, Object> root, List<String> changed) throws IOException {
                plugin.saveFile(name, root, changed);
            }
        };
    }

    // ---------------------------------------------------------------- écrans

    void hub(Player player) {
        List<Button> out = new ArrayList<>();
        out.add(button(Material.AMETHYST_SHARD, "souls", click -> souls(player, 0)));
        out.add(button(Material.LIME_DYE, "create", click -> prompt(player, "editor.type-id", "", id -> create(player, id, heldTexture(player)), () -> hub(player))));
        out.add(button(Material.COMPARATOR, "settings", click -> settings(player)));
        out.add(button(Material.CLOCK, "limits", click -> form(player, fileDoc("config.yml"), List.of("limits"), Schema.LIMITS,
                config().main.section("limits"), "limits", () -> hub(player), List.of())));
        out.add(button(Material.EXPERIENCE_BOTTLE, "levels", click -> levels(player)));
        out.add(button(Material.CHEST, "categories", click -> categories(player)));
        out.add(button(Material.WRITABLE_BOOK, "questions", click -> themes(player)));
        out.add(button(Material.GOLD_INGOT, "global-rewards", click -> elements(player, fileDoc("config.yml"), List.of("global-rewards"), "rewards", null, 0, () -> hub(player))));
        out.add(button(Material.OAK_SIGN, "texts", click -> tree(player, fileDoc("messages.yml"), List.of(), 0, () -> hub(player))));
        out.add(button(Material.PAINTING, "symbols", click -> tree(player, fileDoc("config.yml"), List.of("symbols"), 0, () -> hub(player))));
        out.add(button(Material.REDSTONE, "reload", click -> attempt(player, () -> {
            plugin.reload();
            messages.send(player, "reloaded", "count", config().souls.size());
            hub(player);
        })));
        screen(player, text("hub"), out, 0, page -> hub(player), null);
    }

    void souls(Player player, int page) {
        List<Button> out = new ArrayList<>();
        for (Soul soul : config().souls.values())
            out.add(new Button(Menu.name(Heads.item(soul.texture()), messages.text("menu.admin-name", "soul", soul.name(), "id", soul.id),
                    messages.lines("menu.admin-lore", "category", soul.category(), "difficulty", soul.difficulty(), "location", soul.location(),
                            "enabled", yesNo(soul.enabled()))), click -> soul(player, soul.id)));
        screen(player, messages.text("menu.admin-title"), out, page, next -> souls(player, next), () -> hub(player));
    }

    void soul(Player player, String id) {
        Soul soul = config().souls.get(id);
        if (soul == null) {
            souls(player, 0);
            return;
        }
        Doc doc = soulDoc(id);
        Runnable here = () -> soul(player, id);
        List<Button> extra = new ArrayList<>();
        extra.add(new Button(Menu.name(Heads.item(soul.texture()), text("texture"), messages.lines("editor.texture-lore")), click -> {
            String held = heldTexture(player);
            if (click.isLeftClick() && !held.isEmpty())
                update(player, doc, List.of("texture"), held, here);
            else
                prompt(player, "editor.type-texture", "", value -> {
                    if (Heads.skin(value) == null)
                        messages.send(player, "texture-invalid");
                    else
                        update(player, doc, List.of("texture"), value, () -> { });
                    soul(player, id);
                }, here);
        }));
        extra.add(button(Material.COMPASS, "location", click -> {
            String location = freeBlock(player, soul);
            if (location == null)
                player.closeInventory();
            else
                move(player, soul, location, here);
        }, soul.location()));
        extra.add(button(Material.TARGET, "challenges", click -> elements(player, doc, List.of("challenges"), "challenges", id, 0, here), count(soul, "challenges")));
        extra.add(button(Material.CLOCK, "limits", click -> form(player, doc, List.of("limits"), Schema.LIMITS, config().limits(new Soul(id, Map.of("difficulty", soul.difficulty()))),
                "limits", here, List.of())));
        extra.add(button(Material.IRON_BARS, "conditions", click -> elements(player, doc, List.of("conditions"), "conditions", id, 0, here), count(soul, "conditions")));
        extra.add(button(Material.GOLD_INGOT, "rewards", click -> elements(player, doc, List.of("rewards"), "rewards", id, 0, here), count(soul, "rewards")));
        extra.add(button(Material.ENDER_EYE, "try", click -> {
            player.closeInventory();
            plugin.platform().show(player.getUniqueId());
            plugin.engine().start(player.getUniqueId(), config().souls.get(id), true);
        }));
        extra.add(button(Material.BOOKSHELF, "copy", click -> prompt(player, "editor.type-id", "", name -> copy(player, soul, name), here)));
        extra.add(button(Material.COMMAND_BLOCK, "advanced", click -> tree(player, doc, List.of(), 0, here)));
        extra.add(button(Material.TNT, "delete", click -> {
            if (click == ClickType.SHIFT_RIGHT)
                attempt(player, () -> {
                    plugin.delete(soul);
                    messages.send(player, "deleted", "id", id);
                    souls(player, 0);
                });
        }));
        form(player, doc, List.of(), Schema.SOUL, Params.EMPTY, id, () -> souls(player, 0), extra);
    }

    private static int count(Soul soul, String key) {
        return soul.params().list(key).size();
    }

    private void settings(Player player) {
        form(player, fileDoc("config.yml"), List.of(), Schema.SETTINGS, config().main, "settings", () -> hub(player),
                List.of(button(Material.COMMAND_BLOCK, "advanced", click -> tree(player, fileDoc("config.yml"), List.of(), 0, () -> settings(player)))));
    }

    private void levels(Player player) {
        Doc doc = fileDoc("difficulties.yml");
        List<Button> out = new ArrayList<>();
        for (String level : doc.root().keySet())
            out.add(entry(Material.EXPERIENCE_BOTTLE, level, "", click -> {
                if (click == ClickType.SHIFT_RIGHT)
                    update(player, doc, List.of(level), null, () -> levels(player));
                else
                    level(player, level);
            }));
        out.add(button(Material.LIME_DYE, "add", click -> prompt(player, "editor.type-id", "", id ->
                addKey(player, doc, id, doc.root().getOrDefault("normal", new LinkedHashMap<>()), () -> levels(player)), () -> levels(player))));
        screen(player, text("levels"), out, 0, page -> levels(player), () -> hub(player));
    }

    private void level(Player player, String level) {
        Doc doc = fileDoc("difficulties.yml");
        Runnable here = () -> level(player, level);
        List<Button> out = new ArrayList<>();
        out.add(button(Material.CLOCK, "limits", click -> form(player, doc, List.of(level, "limits"), Schema.LIMITS,
                config().difficulties.section(level + ".limits").withParent(config().main.section("limits")), "limits", here, List.of())));
        for (String type : plugin.engine().challenges.types())
            if (Schema.CHALLENGES.containsKey(type))
                out.add(entry(Material.TARGET, messages.text("types." + type), "", click -> form(player, doc, List.of(level, type),
                        Schema.CHALLENGES.get(type) + Schema.LEVEL_TIME, config().difficulties.section(level + "." + type).withParent(config().main.section("challenges." + type)),
                        level + " " + type, here, List.of())));
        screen(player, level, out, 0, page -> level(player, level), () -> levels(player));
    }

    private void categories(Player player) {
        Doc doc = fileDoc("categories.yml");
        Runnable here = () -> categories(player);
        List<Button> out = new ArrayList<>();
        for (String id : doc.root().keySet()) {
            Params info = config().categories.section(id);
            Material material = Material.matchMaterial(info.text("material", "CHEST"));
            out.add(entry(material == null ? Material.CHEST : material, Messages.color(info.text("name", id)), id, click -> {
                if (click == ClickType.SHIFT_RIGHT)
                    update(player, doc, List.of(id), null, here);
                else
                    category(player, id);
            }));
        }
        out.add(button(Material.LIME_DYE, "add", click -> prompt(player, "editor.type-id", "", id ->
                addKey(player, doc, id, Map.of("name", "&d" + id, "material", "CHEST"), here), here)));
        screen(player, text("categories"), out, 0, page -> here.run(), () -> hub(player));
    }

    private void category(Player player, String id) {
        Doc doc = fileDoc("categories.yml");
        form(player, doc, List.of(id), Schema.CATEGORY, Params.EMPTY, id, () -> categories(player), List.of(button(Material.IRON_BARS, "conditions",
                click -> elements(player, doc, List.of(id, "conditions"), "conditions", null, 0, () -> category(player, id)))));
    }

    private void themes(Player player) {
        Doc doc = fileDoc("questions.yml");
        Runnable here = () -> themes(player);
        List<Button> out = new ArrayList<>();
        for (String theme : doc.root().keySet())
            out.add(entry(Material.BOOK, theme, config().questions.list(theme).size(), click -> {
                if (click == ClickType.SHIFT_RIGHT)
                    update(player, doc, List.of(theme), null, here);
                else
                    elements(player, doc, List.of(theme), "questions", null, 0, here);
            }));
        out.add(button(Material.LIME_DYE, "add", click -> prompt(player, "editor.type-id", "", id -> addKey(player, doc, id, new ArrayList<>(), here), here)));
        screen(player, text("questions"), out, 0, page -> here.run(), () -> hub(player));
    }

    private void addKey(Player player, Doc doc, String id, Object value, Runnable after) {
        if (!id.matches(Config.ID) || doc.root().containsKey(id))
            messages.send(player, doc.root().containsKey(id) ? "id-taken" : "id-invalid", "id", id);
        else
            update(player, doc, List.of(id), Params.copy(value), () -> { });
        after.run();
    }

    /** Liste de défis, conditions, récompenses ou questions : ajouter, ouvrir, déplacer, supprimer. */
    private void elements(Player player, Doc doc, List<String> path, String kind, String soul, int page, Runnable back) {
        Object found = doc.root() == null ? null : find(doc.root(), path);
        List<?> list = found instanceof List<?> items ? items : List.of();
        Consumer<Integer> here = next -> elements(player, doc, path, kind, soul, next, back);
        boolean questions = kind.equals("questions");
        List<Button> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            int index = i;
            Params item = new Params(list.get(i) instanceof Map<?, ?> map ? Params.copy(cast(map)) : Map.of(), null);
            Map<String, Object> summary = new LinkedHashMap<>(item.raw());
            summary.remove(questions ? "text" : "type");
            String name = questions ? "§f" + item.text("text", "?") : typeName(kind, item.text("type", "?"));
            out.add(new Button(Menu.item(icon(kind, item.text("type", "")), i + 1, name,
                    messages.lines("editor.element-lore", "value", shorten(summary.toString()))), click -> {
                if (click == ClickType.SHIFT_RIGHT) {
                    update(player, doc, child(path, index), null, () -> here.accept(page));
                } else if (click == ClickType.SHIFT_LEFT && index > 0) {
                    List<Object> moved = new ArrayList<>(list);
                    java.util.Collections.swap(moved, index, index - 1);
                    update(player, doc, path, moved, () -> here.accept(page));
                } else {
                    element(player, doc, child(path, index), kind, soul, () -> here.accept(page));
                }
            }));
        }
        Consumer<Map<String, Object>> add = value -> update(player, doc, found == null ? path : child(path, list.size()), found == null ? new ArrayList<>(List.of(value)) : value,
                () -> element(player, doc, child(path, list.size()), kind, soul, () -> here.accept(page)));
        out.add(button(Material.LIME_DYE, "add", click -> {
            if (questions)
                prompt(player, "editor.type-question", "", question -> prompt(player, "editor.type-answer", "", answer ->
                        add.accept(map("text", question, "answers", new ArrayList<>(List.of(answer))))
                        , () -> here.accept(page)), () -> here.accept(page));
            else
                pick(player, text("add"), kind.equals("challenges") ? new ArrayList<>(plugin.engine().challenges.types()) : new ArrayList<>(Schema.of(kind).keySet()),
                        type -> typeName(kind, type), type -> icon(kind, type), type -> {
                            // Sans blocs, ce défi ne peut pas se lancer : on les choisit avant de l'ajouter.
                            if (kind.equals("challenges") && type.equals("blocks"))
                                record(player, label("blocks"), blocks -> add.accept(map("type", type, "blocks", blocks)), () -> here.accept(page));
                            else
                                add.accept(map("type", type));
                        }, () -> here.accept(page), 0);
        }));
        screen(player, text(kind), out, page, here, back);
    }

    private void element(Player player, Doc doc, List<String> path, String kind, String soul, Runnable back) {
        Object found = doc.root() == null ? null : find(doc.root(), path);
        if (!(found instanceof Map<?, ?> map)) {
            back.run();
            return;
        }
        Params own = new Params(Params.copy(cast(map)), null);
        String type = own.text("type", "?");
        String schema = kind.equals("questions") ? Schema.QUESTION : Schema.of(kind).get(type);
        Runnable here = () -> element(player, doc, path, kind, soul, back);
        Button advanced = button(Material.COMMAND_BLOCK, "advanced", click -> tree(player, doc, path, 0, here));
        List<Button> extra = new ArrayList<>(List.of(advanced));
        // « all », « any » et « not » contiennent d'autres conditions ; un défi peut avoir ses propres questions.
        String nested = List.of("all", "any", "not").contains(type) && kind.equals("conditions") ? "conditions"
                : kind.equals("challenges") && List.of("quiz", "riddle", "math", "sequence").contains(type) ? "questions" : null;
        if (nested != null)
            extra.add(0, button(icon(nested, ""), nested, click -> elements(player, doc, child(path, nested), nested, soul, 0, here), own.list(nested).size()));
        Soul parent = soul == null ? null : config().souls.get(soul);
        Params inherited = kind.equals("challenges") && parent != null
                ? config().challenge(parent, new Params(own.get("difficulty") == null ? Map.of("type", type) : Map.of("type", type, "difficulty", own.get("difficulty")), null))
                : Params.EMPTY;
        form(player, doc, path, (schema == null ? "" : schema) + Schema.common(kind), inherited, kind.equals("questions") ? "?" : typeName(kind, type), back, extra);
    }

    // ---------------------------------------------------------------- formulaire

    /** @param inherited valeurs appliquées quand le réglage n'est pas défini ici */
    private void form(Player player, Doc doc, List<String> path, String schema, Params inherited, String title, Runnable back, List<Button> extra) {
        if (doc.root() == null) {
            back.run();
            return;
        }
        Runnable here = () -> form(player, doc, path, schema, reread(doc, path, inherited), title, back, extra);
        List<Button> out = new ArrayList<>();
        for (String spec : schema.trim().split("\\s+")) {
            if (spec.isEmpty())
                continue;
            String[] field = spec.split(":", 3);
            List<String> target = child(path, field[0].split("\\."));
            Object own = find(doc.root(), target);
            Object value = own != null ? own : inherited.get(field[0]);
            String state = own != null ? "own" : value != null ? "inherited" : "unset";
            List<String> lore = new ArrayList<>(messages.lines("editor.state-" + state, "value", value == null ? "" : shown(value)));
            lore.addAll(messages.lines("editor.kind-" + field[1]));
            if (own != null)
                lore.addAll(messages.lines("editor.reset-lore"));
            Material icon = switch (field[1]) {
                case "b" -> Boolean.parseBoolean(String.valueOf(value)) ? Material.LIME_DYE : Material.GRAY_DYE;
                case "n" -> Material.REPEATER;
                case "c", "m" -> Material.HOPPER;
                case "i", "x" -> Material.ITEM_FRAME;
                case "p" -> Material.GRASS_BLOCK;
                case "l" -> Material.BOOK;
                default -> Material.NAME_TAG;
            };
            out.add(new Button(Menu.item(icon, 1, "§d" + label(field[0]), lore), click -> {
                if (click == ClickType.SWAP_OFFHAND)
                    update(player, doc, target, null, here);
                else
                    edit(player, doc, target, field, value, click, here);
            }));
        }
        out.addAll(extra);
        screen(player, title.startsWith("§") ? title : label(title), out, 0, page -> here.run(), back);
    }

    /** config.yml sert à la fois de fichier modifié et de valeurs héritées : relire après un enregistrement. */
    private Params reread(Doc doc, List<String> path, Params inherited) {
        return path.isEmpty() && inherited != Params.EMPTY ? config().main : inherited;
    }

    private void edit(Player player, Doc doc, List<String> path, String[] field, Object value, ClickType click, Runnable here) {
        String key = label(field[0]);
        Consumer<Object> save = changed -> update(player, doc, path, changed, here);
        switch (field[1]) {
            case "b" -> save.accept(!Boolean.parseBoolean(String.valueOf(value)));
            case "n" -> {
                double[] range = Arrays.stream(field[2].split(":")).mapToDouble(Double::parseDouble).toArray();
                if (click == ClickType.DROP) {
                    prompt(player, "editor.type-value", key, text -> save.accept(number(Double.parseDouble(text.replace(',', '.')), range)), here);
                    return;
                }
                double now = value instanceof Number number ? number.doubleValue() : range[0];
                double step = range[2] * (click.isShiftClick() ? 10 : 1);
                save.accept(number(click.isRightClick() ? now - step : now + step, range));
            }
            case "c" -> {
                List<String> options = options(field[2]);
                if (options.size() > 4)
                    pick(player, key, options, this::choice, option -> Material.PAPER, save::accept, here, 0);
                else if (!options.isEmpty())
                    save.accept(options.get((options.indexOf(String.valueOf(value)) + 1) % options.size()));
            }
            case "m" -> many(player, doc, path, key, options(field[2]), here, 0);
            case "l" -> lines(player, doc, path, key, here);
            case "p" -> record(player, key, save, here);
            case "x" -> {
                Material held = player.getInventory().getItemInMainHand().getType();
                if (!held.isAir())
                    save.accept(held.name());
                else
                    prompt(player, "editor.type-value", key, text -> {
                        if (Material.matchMaterial(text) == null)
                            throw new IllegalArgumentException(text);
                        save.accept(Material.matchMaterial(text).name());
                    }, here);
            }
            case "i" -> {
                ItemStack held = player.getInventory().getItemInMainHand();
                if (held.getType().isAir()) {
                    prompt(player, "editor.type-value", key, text -> {
                        Bukkit.getItemFactory().createItemStack(text);
                        save.accept(text);
                    }, here);
                    return;
                }
                String item = held.getType().getKey() + (held.hasItemMeta() ? held.getItemMeta().getAsComponentString() : "");
                update(player, doc, path, item, () -> update(player, doc, child(path.subList(0, path.size() - 1), "amount"), held.getAmount(), here));
            }
            default -> prompt(player, "editor.type-value", key, save::accept, here);
        }
    }

    private static Number number(double value, double[] range) {
        return (int) Math.round(Math.max(range[0], Math.min(range[1], value)));
    }

    private List<String> options(String name) {
        return switch (name) {
            case "levels" -> new ArrayList<>(config().difficulties.raw().keySet());
            case "categories" -> new ArrayList<>(config().categories.raw().keySet());
            case "themes" -> new ArrayList<>(config().questions.raw().keySet());
            case "types" -> new ArrayList<>(plugin.engine().challenges.types());
            case "souls" -> new ArrayList<>(config().souls.keySet());
            case "worlds" -> new ArrayList<>(Bukkit.getWorlds().stream().map(world -> world.getName()).toList());
            default -> new ArrayList<>(List.of(name.split("\\|")));
        };
    }

    /** Un choix parmi plusieurs. */
    private void pick(Player player, String title, List<String> options, java.util.function.UnaryOperator<String> name,
                      java.util.function.Function<String, Material> icon, Consumer<String> chosen, Runnable back, int page) {
        List<Button> out = new ArrayList<>();
        for (String option : options)
            out.add(new Button(Menu.item(icon.apply(option), 1, name.apply(option), null), click -> chosen.accept(option)));
        screen(player, title, out, page, next -> pick(player, title, options, name, icon, chosen, back, next), back);
    }

    /** Plusieurs choix à cocher. Aucun coché = réglage retiré. */
    private void many(Player player, Doc doc, List<String> path, String title, List<String> options, Runnable back, int page) {
        List<String> chosen = new Params(map("v", find(doc.root(), path)), null).texts("v");
        List<Button> out = new ArrayList<>();
        for (String option : options)
            out.add(new Button(Menu.item(chosen.contains(option) ? Material.LIME_DYE : Material.GRAY_DYE, 1, choice(option), null), click -> {
                List<String> next = new ArrayList<>(chosen);
                if (!next.remove(option))
                    next.add(option);
                update(player, doc, path, next.isEmpty() ? null : next, () -> many(player, doc, path, title, options, back, page));
            }));
        screen(player, title, out, page, next -> many(player, doc, path, title, options, back, next), back);
    }

    /** Liste de textes, une ligne par objet. */
    private void lines(Player player, Doc doc, List<String> path, String title, Runnable back) {
        List<String> lines = new Params(map("v", find(doc.root(), path)), null).texts("v");
        Runnable here = () -> lines(player, doc, path, title, back);
        List<Button> out = new ArrayList<>();
        for (int i = 0; i <= lines.size(); i++) {
            int index = i;
            Consumer<String> write = text -> {
                List<String> next = new ArrayList<>(lines);
                if (index == next.size())
                    next.add(text);
                else
                    next.set(index, text);
                update(player, doc, path, next, here);
            };
            if (i == lines.size())
                out.add(button(Material.LIME_DYE, "add", click -> prompt(player, "editor.type-line", title, write, here)));
            else
                out.add(new Button(Menu.item(Material.PAPER, i + 1, "§f" + Messages.color(lines.get(i)), messages.lines("editor.line-lore")), click -> {
                    if (click == ClickType.SHIFT_RIGHT) {
                        List<String> next = new ArrayList<>(lines);
                        next.remove(index);
                        update(player, doc, path, next, here);
                    } else {
                        prompt(player, "editor.type-line", title, write, here);
                    }
                }));
        }
        screen(player, title, out, 0, page -> here.run(), back);
    }

    /** Le joueur clique sur les blocs du monde, puis écrit « fini ». */
    private void record(Player player, String title, Consumer<Object> save, Runnable back) {
        List<String> blocks = new ArrayList<>();
        plugin.recorders().put(player.getUniqueId(), blocks);
        prompt(player, "editor.record", title, text -> {
            plugin.recorders().remove(player.getUniqueId());
            if (blocks.isEmpty())
                back.run();
            else
                save.accept(new ArrayList<>(blocks));
        }, () -> {
            plugin.recorders().remove(player.getUniqueId());
            back.run();
        });
    }

    // ---------------------------------------------------------------- éditeur avancé

    /** Parcourt le fichier comme un dossier : tout y est modifiable, même un réglage inconnu des autres écrans. */
    private void tree(Player player, Doc doc, List<String> path, int page, Runnable back) {
        Object node = doc.root() == null ? null : find(doc.root(), path);
        if (!(node instanceof Map) && !(node instanceof List)) {
            back.run();
            return;
        }
        Runnable here = () -> tree(player, doc, path, page, back);
        List<Button> out = new ArrayList<>();
        for (String key : keys(node)) {
            List<String> target = child(path, key);
            Object value = find(doc.root(), target);
            boolean folder = value instanceof Map || value instanceof List;
            out.add(new Button(Menu.item(folder ? Material.CHEST : value instanceof Boolean ? Material.LEVER : Material.PAPER, 1, "§d" + key,
                    messages.lines(folder ? "editor.folder-lore" : "editor.value-lore", "value", shorten(String.valueOf(value)))), click -> {
                if (click == ClickType.SHIFT_RIGHT)
                    update(player, doc, target, null, here);
                else if (key.equals("type") && path.size() > 1 && path.get(path.size() - 2).equals("challenges"))
                    pick(player, text("challenges"), options("types"), this::choice, type -> icon("challenges", type),
                            type -> update(player, doc, target, type, here), here, 0);
                else if (folder)
                    tree(player, doc, target, 0, here);
                else if (value instanceof Boolean flag)
                    update(player, doc, target, !flag, here);
                else
                    prompt(player, "editor.type-value", key, text -> update(player, doc, target, parse(text), here), here);
            }));
        }
        out.add(new Button(Menu.item(Material.LIME_DYE, 1, messages.text("editor.add"),
                messages.lines(node instanceof List ? "editor.add-list-lore" : "editor.add-map-lore")), click ->
                prompt(player, node instanceof List ? "editor.type-item" : "editor.type-entry", "", text -> {
                    int colon = text.indexOf(':');
                    if (node instanceof List<?> list)
                        update(player, doc, child(path, list.size()), parse(text), here);
                    else if (colon > 0)
                        update(player, doc, child(path, text.substring(0, colon).trim()), parse(text.substring(colon + 1)), here);
                    else
                        throw new IllegalArgumentException(text);
                }, here)));
        screen(player, path.isEmpty() ? text("advanced") : String.join(".", path), out, page, next -> tree(player, doc, path, next, back), back);
    }

    // ---------------------------------------------------------------- actions partagées avec les commandes

    void create(Player player, String name, String texture) {
        String id = name.toLowerCase(Locale.ROOT);
        String refusal = !id.matches(Config.ID) ? "id-invalid" : config().souls.containsKey(id) ? "id-taken"
                : !texture.isEmpty() && Heads.skin(texture) == null ? "texture-invalid" : null;
        if (refusal != null) {
            messages.send(player, refusal, "id", id);
            return;
        }
        String location = freeBlock(player, null);
        if (location == null)
            return;
        Map<String, Object> raw = map("name", "&d" + id, "enabled", true, "category", "default", "difficulty", "normal", "location", location,
                "texture", texture.isEmpty() ? plugin.main().text("default-texture", "") : texture, "challenges", new ArrayList<>(List.of(map("type", "memory"))),
                "limits", new LinkedHashMap<>(), "conditions", new ArrayList<>(), "rewards", new ArrayList<>());
        attempt(player, () -> {
            plugin.save(new Soul(id, raw));
            messages.send(player, "created", "id", id);
            soul(player, id);
        });
    }

    private void copy(Player player, Soul source, String name) {
        String id = name.toLowerCase(Locale.ROOT);
        if (!id.matches(Config.ID) || config().souls.containsKey(id)) {
            messages.send(player, id.matches(Config.ID) ? "id-taken" : "id-invalid", "id", id);
            soul(player, source.id);
            return;
        }
        Map<String, Object> raw = Params.copy(source.raw());
        // Sans lieu : deux Fairy Souls ne peuvent pas partager la même tête.
        raw.put("location", "");
        attempt(player, () -> {
            plugin.save(new Soul(id, raw));
            soul(player, id);
        });
    }

    void move(Player player, Soul soul, String location, Runnable after) {
        String old = soul.location();
        update(player, soulDoc(soul.id), List.of("location"), location, () -> {
            if (!old.isEmpty() && !old.equals(location))
                plugin.removeHead(old);
            after.run();
        });
    }

    /** Tête regardée, sinon bloc vide à la place du joueur. Null, avec un message, si ce n'est pas possible. */
    String freeBlock(Player player, Soul moved) {
        Block target = player.getTargetBlockExact(6);
        Block block = target != null && target.getType().name().startsWith("PLAYER_") ? target : player.getLocation().getBlock();
        Soul there = plugin.soulAt(block);
        if (there != null && (moved == null || !there.id.equals(moved.id)) || block != target && there == null && !block.isEmpty()) {
            messages.send(player, "place-occupied");
            return null;
        }
        return Heads.key(block);
    }

    /** Texture de la tête tenue en main, ou vide. */
    private static String heldTexture(Player player) {
        PlayerProfile profile = player.getInventory().getItemInMainHand().getItemMeta() instanceof SkullMeta meta ? meta.getOwnerProfile() : null;
        return profile == null || profile.getTextures().getSkin() == null ? "" : profile.getTextures().getSkin().toString();
    }

    void set(Soul soul, List<String> path, Object value) throws IOException {
        Doc doc = soulDoc(soul.id);
        doc.save(changed(doc.root(), path, value), path);
    }

    // ---------------------------------------------------------------- outils

    private interface Work {
        void run() throws IOException;
    }

    private void attempt(Player player, Work work) {
        try {
            work.run();
        } catch (IOException error) {
            plugin.getLogger().log(Level.SEVERE, "Enregistrement impossible", error);
            messages.send(player, "command-error", "error", error.getMessage());
        } catch (IllegalArgumentException refused) {
            messages.send(player, "command-error", "error", refused.getMessage());
        }
    }

    private void update(Player player, Doc doc, List<String> path, Object value, Runnable after) {
        if (doc.root() != null)
            attempt(player, () -> doc.save(changed(doc.root(), path, value), path));
        after.run();
    }

    private void prompt(Player player, String message, String key, Consumer<String> answer, Runnable cancel) {
        player.closeInventory();
        messages.send(player, message, "key", key);
        plugin.prompts().put(player.getUniqueId(), text -> {
            if (text.trim().equalsIgnoreCase(plugin.main().text("cancel-word", "annuler"))) {
                cancel.run();
                return;
            }
            try {
                answer.accept(text.trim());
            } catch (RuntimeException invalid) {
                messages.send(player, "editor.invalid", "error", String.valueOf(invalid.getMessage()));
                cancel.run();
            }
        });
    }

    private void screen(Player player, String title, List<Button> buttons, int page, Consumer<Integer> turn, Runnable back) {
        int shown = Math.min(page, Math.max(0, (buttons.size() - 1) / PAGE));
        Menu menu = new Menu(title, 54, false);
        for (int i = shown * PAGE; i < Math.min(buttons.size(), (shown + 1) * PAGE); i++)
            menu.set(i % PAGE, buttons.get(i).icon(), buttons.get(i).action());
        if (shown > 0)
            menu.set(48, Menu.item(Material.ARROW, 1, messages.text("menu.previous"), null), click -> turn.accept(shown - 1));
        if ((shown + 1) * PAGE < buttons.size())
            menu.set(50, Menu.item(Material.ARROW, 1, messages.text("menu.next"), null), click -> turn.accept(shown + 1));
        if (back != null)
            menu.set(45, Menu.item(Material.OAK_DOOR, 1, messages.text("menu.back"), null), click -> back.run());
        menu.open(player);
    }

    /** Bouton dont le nom et l'aide sont dans messages.yml (admin.&lt;clé&gt; et admin.&lt;clé&gt;-lore). */
    private Button button(Material icon, String key, Consumer<ClickType> action, Object... value) {
        List<String> lore = new ArrayList<>();
        if (value.length > 0)
            lore.add("§f" + value[0]);
        if (config().messages.get("admin." + key + "-lore") != null)
            lore.addAll(messages.lines("admin." + key + "-lore"));
        return new Button(Menu.item(icon, 1, text(key), lore), action);
    }

    private Button entry(Material icon, String name, Object value, Consumer<ClickType> action) {
        return new Button(Menu.item(icon, 1, "§d" + name, messages.lines("editor.entry-lore", "value", value)), action);
    }

    private String text(String key) {
        return messages.text("admin." + key);
    }

    /** Nom français d'un réglage, ou sa clé s'il n'en a pas. */
    private String label(String key) {
        String path = "fields." + key.replace('.', '-');
        return config().messages.get(path) == null ? key : messages.text(path);
    }

    private String choice(String value) {
        for (String group : new String[]{"choices.", "types."})
            if (config().messages.get(group + value) != null)
                return "§f" + messages.text(group + value) + " §8(" + value + ")";
        return "§f" + value;
    }

    private String shown(Object value) {
        return value instanceof Boolean flag ? yesNo(flag) : config().messages.get("choices." + value) != null ? messages.text("choices." + value)
                : shorten(String.valueOf(value));
    }

    private String yesNo(boolean value) {
        return messages.text(value ? "admin.yes" : "admin.no");
    }

    private String typeName(String kind, String type) {
        String path = (kind.equals("challenges") ? "types." : kind.equals("conditions") ? "condition-types." : "reward-types.") + type;
        return "§d" + (config().messages.get(path) == null ? type : messages.text(path));
    }

    private static Material icon(String kind, String type) {
        return switch (kind) {
            case "challenges" -> Material.TARGET;
            case "conditions" -> Material.IRON_BARS;
            case "questions" -> Material.WRITABLE_BOOK;
            default -> switch (type) {
                case "command" -> Material.COMMAND_BLOCK;
                case "item" -> Material.CHEST;
                case "xp" -> Material.EXPERIENCE_BOTTLE;
                case "message" -> Material.OAK_SIGN;
                case "permission" -> Material.TRIPWIRE_HOOK;
                default -> Material.GOLD_INGOT;
            };
        };
    }

    private static String shorten(String text) {
        return text.length() > 60 ? text.substring(0, 60) + "..." : text;
    }

    private static List<String> child(List<String> path, Object... keys) {
        List<String> out = new ArrayList<>(path);
        for (Object key : keys)
            out.add(String.valueOf(key));
        return out;
    }

    private static Map<String, Object> map(Object... pairs) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2)
            out.put((String) pairs[i], pairs[i + 1]);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }

    private static List<String> keys(Object node) {
        List<String> out = new ArrayList<>();
        if (node instanceof Map<?, ?> map)
            map.keySet().forEach(key -> out.add(String.valueOf(key)));
        else
            for (int i = 0; i < ((List<?>) node).size(); i++)
                out.add(String.valueOf(i));
        return out;
    }

    static Object find(Object node, List<String> path) {
        for (String key : path) {
            if (node instanceof Map<?, ?> map)
                node = map.get(key);
            else if (node instanceof List<?> list && key.matches("\\d{1,6}") && Integer.parseInt(key) < list.size())
                node = list.get(Integer.parseInt(key));
            else
                return null;
        }
        return node;
    }

    /** Copie modifiée : l'original reste intact pour les parties en cours. Valeur null = supprimer. */
    @SuppressWarnings("unchecked")
    static Map<String, Object> changed(Map<String, Object> source, List<String> path, Object value) {
        Map<String, Object> root = Params.copy(source);
        Object parent = root;
        for (String key : path.subList(0, path.size() - 1)) {
            Object next = find(parent, List.of(key));
            if (next == null && parent instanceof Map && value != null)
                ((Map<String, Object>) parent).put(key, next = new LinkedHashMap<String, Object>());
            parent = next;
        }
        String key = path.get(path.size() - 1);
        if (parent instanceof Map) {
            if (value == null)
                ((Map<String, Object>) parent).remove(key);
            else
                ((Map<String, Object>) parent).put(key, Params.copy(value));
        } else if (parent instanceof List) {
            List<Object> list = (List<Object>) parent;
            int index = Integer.parseInt(key);
            if (value == null)
                list.remove(index);
            else if (index == list.size())
                list.add(Params.copy(value));
            else
                list.set(index, Params.copy(value));
        } else if (value != null) {
            throw new IllegalArgumentException("chemin inconnu : " + String.join(".", path));
        }
        return root;
    }

    /** YAML seulement pour {..}, [..], nombres et booléens : ailleurs, « &a » serait pris pour une ancre YAML. */
    static Object parse(String text) {
        String value = text.trim();
        return value.matches("(?s)[{\\[].*|-?\\d+(\\.\\d+)?|true|false") ? Params.copy(new Yaml().<Object>load(value)) : value;
    }
}
