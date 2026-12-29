package sh.aki.boundpack.config;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** The parsed and validated config. Problems become warnings instead of failing the load. */
public record PluginConfig(String language, Backpack backpack, Item item, Recipe recipe, AutoPickup autoPickup,
                           AutoSort autoSort, Upgrades upgrades, boolean japaneseNames, List<String> warnings) {

    public enum DeathAction { KEEP, DROP }

    private static final List<String> DEFAULT_SHAPE = List.of("LSL", "LCL", "LLL");
    private static final Map<Character, String> DEFAULT_INGREDIENTS = Map.of('L', "LEATHER", 'S', "STRING", 'C', "CHEST");

    /** An empty {@code title} means the usual one, in the language of the player. */
    public record Backpack(String title, int rows, boolean openCommand, Set<String> blocked,
                           boolean allowShulkerBoxes, DeathAction onDeath, boolean sounds, Set<String> disabledWorlds,
                           int combatSeconds, int pages) {

        public boolean isBlocked(String material) {
            return blocked.contains(material) || (!allowShulkerBoxes && material.endsWith("SHULKER_BOX"));
        }
    }

    /** An empty {@code name} or a null {@code lore} means the usual one, in the language of the player. */
    public record Item(boolean enabled, String material, String name, List<String> lore, boolean giveOnJoin,
                       boolean locked, int customModelData, String model) {
    }

    /** One upgrade: the backpack gets {@code rows} rows for the given levels and items. */
    public record Step(int rows, int levels, Map<String, Integer> items) {
    }

    public record Upgrades(boolean enabled, List<Step> steps) {
    }

    public record Recipe(boolean enabled, List<String> shape, Map<Character, String> ingredients) {
    }

    public record AutoPickup(boolean allowed, boolean defaultOn) {
    }

    public record AutoSort(boolean allowed, boolean defaultOn) {
    }

    public static PluginConfig parse(ConfigurationSection c, Predicate<String> validItem) {
        List<String> warnings = new ArrayList<>();

        int rows = c.getInt("backpack.rows", 3);
        if (rows < 1 || rows > 6) {
            warnings.add("backpack.rows must be 1-6, got " + rows);
            rows = Math.clamp(rows, 1, 6);
        }
        Set<String> blocked = new LinkedHashSet<>();
        for (String m : c.getStringList("backpack.blocked-items")) {
            String name = m.trim().toUpperCase(Locale.ROOT);
            if (validItem.test(name)) {
                blocked.add(name);
            } else {
                warnings.add("backpack.blocked-items: unknown item " + m);
            }
        }
        DeathAction onDeath;
        String death = c.getString("backpack.on-death", "keep");
        try {
            onDeath = DeathAction.valueOf(death.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            warnings.add("backpack.on-death must be keep or drop, got " + death);
            onDeath = DeathAction.KEEP;
        }
        Set<String> worlds = new LinkedHashSet<>();
        c.getStringList("backpack.disabled-worlds").forEach(w -> worlds.add(w.toLowerCase(Locale.ROOT)));
        int combat = Math.max(0, c.getInt("backpack.combat-seconds", 0));
        int pages = c.getInt("backpack.pages", 1);
        if (pages < 1 || pages > 10) {
            warnings.add("backpack.pages must be 1-10, got " + pages);
            pages = Math.clamp(pages, 1, 10);
        }
        Backpack backpack = new Backpack(own(c.getString("backpack.title"), "<dark_gray>Backpack"), rows,
                c.getBoolean("backpack.open-command", true), Set.copyOf(blocked),
                c.getBoolean("backpack.allow-shulker-boxes", true), onDeath, c.getBoolean("backpack.sounds", true),
                Set.copyOf(worlds), combat, pages);

        String material = c.getString("item.material", "BUNDLE").trim().toUpperCase(Locale.ROOT);
        if (!validItem.test(material)) {
            warnings.add("item.material: unknown item " + material);
            material = "CHEST";
        }
        Item item = new Item(c.getBoolean("item.enabled", true), material, own(c.getString("item.name"),
                "<gold>Backpack <gray>(Right click)"), lore(c), c.getBoolean("item.give-on-join", false),
                c.getBoolean("item.locked", true), Math.max(0, c.getInt("item.custom-model-data", 0)),
                c.getString("item.model", "").trim());

        Recipe recipe = recipe(c, validItem, warnings);
        AutoPickup autoPickup = new AutoPickup(c.getBoolean("auto-pickup.allowed", true),
                c.getBoolean("auto-pickup.default", false));
        AutoSort autoSort = new AutoSort(c.getBoolean("auto-sort.allowed", true),
                c.getBoolean("auto-sort.default", false));

        Upgrades upgrades = upgrades(c, rows, validItem, warnings);

        return new PluginConfig(c.getString("language", "auto"), backpack, item, recipe, autoPickup, autoSort,
                upgrades, c.getBoolean("search.japanese-names", true), List.copyOf(warnings));
    }

    /** A text set by the server's owner; empty when it is missing or still what older versions wrote into the file. */
    private static String own(String set, String was) {
        return set == null || set.equals(was) ? "" : set;
    }

    private static List<String> lore(ConfigurationSection c) {
        List<String> set = c.getStringList("item.lore");
        return !c.isSet("item.lore") || set.equals(List.of("<gray>Your personal storage")) ? null : set;
    }

    private static Upgrades upgrades(ConfigurationSection c, int baseRows, Predicate<String> validItem,
                                     List<String> warnings) {
        boolean enabled = c.getBoolean("upgrades.enabled", false);
        List<Step> steps = new ArrayList<>();
        int previous = baseRows;
        var configured = c.getMapList("upgrades.steps");
        if (c.contains("upgrades.steps") && (!c.isList("upgrades.steps")
                || c.getList("upgrades.steps", List.of()).size() != configured.size())) {
            warnings.add("upgrades.steps must be a list of steps");
            return new Upgrades(false, List.of());
        }
        for (Map<?, ?> raw : configured) {
            Object rowsValue = raw.get("rows");
            int rows = rowsValue instanceof Integer n ? n : -1;
            int levels = raw.get("levels") instanceof Integer n ? n : raw.containsKey("levels") ? -1 : 0;
            if (levels < 0 || raw.containsKey("items") && !(raw.get("items") instanceof List<?>)) {
                warnings.add("upgrades.steps: levels must be a non-negative integer and items a list: " + raw);
                return new Upgrades(false, List.of());
            }
            if (rows <= previous || rows > 6) {
                warnings.add("upgrades.steps: each step needs more rows than the last (up to 6), got " + raw);
                return new Upgrades(false, List.of());
            }
            Map<String, Integer> items = new LinkedHashMap<>();
            if (raw.get("items") instanceof List<?> list) {
                for (Object o : list) {
                    String[] parts = String.valueOf(o).trim().toUpperCase(Locale.ROOT).split(":", -1);
                    int amount;
                    try {
                        amount = parts.length == 2 ? Integer.parseInt(parts[1]) : 1;
                    } catch (NumberFormatException e) {
                        amount = -1;
                    }
                    if (parts.length > 2 || parts[0].isBlank() || amount < 1 || !validItem.test(parts[0])
                            || amount > Integer.MAX_VALUE - items.getOrDefault(parts[0], 0)) {
                        warnings.add("upgrades.steps: invalid item " + o + " (use MATERIAL:amount)");
                        return new Upgrades(false, List.of());
                    }
                    items.merge(parts[0], amount, Integer::sum);
                }
            }
            steps.add(new Step(rows, levels, Map.copyOf(items)));
            previous = rows;
        }
        return new Upgrades(enabled && !steps.isEmpty(), List.copyOf(steps));
    }

    private static Recipe recipe(ConfigurationSection c, Predicate<String> validItem, List<String> warnings) {
        boolean enabled = c.getBoolean("recipe.enabled", true);
        if (!c.contains("recipe.shape")) {
            return new Recipe(enabled, DEFAULT_SHAPE, DEFAULT_INGREDIENTS);
        }
        List<String> shape = c.getStringList("recipe.shape");
        Map<Character, String> ingredients = new LinkedHashMap<>();
        ConfigurationSection section = c.getConfigurationSection("recipe.ingredients");
        if (section != null) {
            for (String k : section.getKeys(false)) {
                String m = String.valueOf(section.get(k)).trim().toUpperCase(Locale.ROOT);
                if (k.length() != 1 || !validItem.test(m)) {
                    warnings.add("recipe.ingredients: invalid entry " + k + ": " + m);
                    return new Recipe(false, List.of(), Map.of());
                }
                ingredients.put(k.charAt(0), m);
            }
        }
        if (!enabled) {
            return new Recipe(false, List.of(), Map.of());
        }
        boolean shapeOk = !shape.isEmpty() && shape.size() <= 3
                && shape.stream().allMatch(r -> !r.isEmpty() && r.length() <= 3 && r.length() == shape.getFirst().length());
        boolean keysOk = shapeOk && shape.stream().flatMapToInt(String::chars)
                .allMatch(ch -> ch == ' ' || ingredients.containsKey((char) ch));
        if (!shapeOk || !keysOk) {
            warnings.add("recipe: the shape must be 1-3 rows of equal length using only ingredient letters (disabled)");
            return new Recipe(false, List.of(), Map.of());
        }
        return new Recipe(true, List.copyOf(shape), Map.copyOf(ingredients));
    }
}
