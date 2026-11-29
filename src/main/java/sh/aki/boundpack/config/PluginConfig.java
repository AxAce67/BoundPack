package sh.aki.boundpack.config;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** The parsed and validated config. Problems become warnings instead of failing the load. */
public record PluginConfig(String language, Backpack backpack, Item item, List<String> warnings) {

    public enum DeathAction { KEEP, DROP }

    public record Backpack(String title, int rows, boolean openCommand, Set<String> blocked,
                           boolean allowShulkerBoxes, DeathAction onDeath, boolean sounds) {

        public boolean isBlocked(String material) {
            return blocked.contains(material) || (!allowShulkerBoxes && material.endsWith("SHULKER_BOX"));
        }
    }

    public record Item(boolean enabled, String material, String name, List<String> lore, boolean giveOnJoin,
                       boolean locked) {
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

        String material = c.getString("item.material", "CHEST").trim().toUpperCase(Locale.ROOT);
        if (!validItem.test(material)) {
            warnings.add("item.material: unknown item " + material);
            material = "CHEST";
        }
        Item item = new Item(c.getBoolean("item.enabled", true), material, c.getString("item.name", "Backpack"),
                c.getStringList("item.lore"), c.getBoolean("item.give-on-join", false),
                c.getBoolean("item.locked", true));

        return new PluginConfig(c.getString("language", "auto"), backpack, item, List.copyOf(warnings));
    }
}
