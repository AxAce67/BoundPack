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
                           List<String> warnings) {

    public enum DeathAction { KEEP, DROP }

    private static final List<String> DEFAULT_SHAPE = List.of("LSL", "LCL", "LLL");
    private static final Map<Character, String> DEFAULT_INGREDIENTS = Map.of('L', "LEATHER", 'S', "STRING", 'C', "CHEST");

    public record Backpack(String title, int rows, boolean openCommand, Set<String> blocked,
                           boolean allowShulkerBoxes, DeathAction onDeath, boolean sounds) {

        public boolean isBlocked(String material) {
            return blocked.contains(material) || (!allowShulkerBoxes && material.endsWith("SHULKER_BOX"));
        }
    }

    public record Item(boolean enabled, String material, String name, List<String> lore, boolean giveOnJoin,
                       boolean locked) {
    }

    public record Recipe(boolean enabled, List<String> shape, Map<Character, String> ingredients) {
    }

    public record AutoPickup(boolean allowed, boolean defaultOn) {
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
        Backpack backpack = new Backpack(c.getString("backpack.title", "Backpack"), rows,
                c.getBoolean("backpack.open-command", true), Set.copyOf(blocked),
                c.getBoolean("backpack.allow-shulker-boxes", true), onDeath, c.getBoolean("backpack.sounds", true));

        String material = c.getString("item.material", "BUNDLE").trim().toUpperCase(Locale.ROOT);
        if (!validItem.test(material)) {
            warnings.add("item.material: unknown item " + material);
            material = "CHEST";
        }
        Item item = new Item(c.getBoolean("item.enabled", true), material, c.getString("item.name", "Backpack"),
                c.getStringList("item.lore"), c.getBoolean("item.give-on-join", false),
                c.getBoolean("item.locked", true));

        Recipe recipe = recipe(c, validItem, warnings);
        AutoPickup autoPickup = new AutoPickup(c.getBoolean("auto-pickup.allowed", true),
                c.getBoolean("auto-pickup.default", false));

        return new PluginConfig(c.getString("language", "auto"), backpack, item, recipe, autoPickup,
                List.copyOf(warnings));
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
