package sh.aki.boundpack.pack;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import sh.aki.boundpack.BoundPackPlugin;
import sh.aki.boundpack.config.PluginConfig;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Bought backpack sizes, stored with the player like the contents. */
public final class Upgrades {

    public enum Result { DONE, MAXED, DISABLED, NOT_ENOUGH_LEVELS, NOT_ENOUGH_ITEMS }

    private final BoundPackPlugin plugin;
    private final NamespacedKey key;
    private final NamespacedKey purchasedRows;
    private final List<Integer> legacy;

    public Upgrades(BoundPackPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "upgrades");
        purchasedRows = new NamespacedKey(plugin, "purchased_rows");
        try {
            legacy = migration(plugin.getDataFolder().toPath().resolve("legacy-upgrade-rows.txt"),
                    plugin.settings().upgrades().steps().stream().map(PluginConfig.Step::rows).toList());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot preserve purchased backpack sizes", e);
        }
    }

    public int bought(Player player) {
        Integer n = player.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        return n == null ? 0 : n;
    }

    /** Rows from upgrades, or 0 when none apply. */
    public int rows(Player player) {
        PluginConfig.Upgrades u = plugin.settings().upgrades();
        var data = player.getPersistentDataContainer();
        Integer rows = data.get(purchasedRows, PersistentDataType.INTEGER);
        int n = bought(player);
        if (rows == null && n > 0 && n <= legacy.size()) {
            rows = legacy.get(n - 1);
            data.set(purchasedRows, PersistentDataType.INTEGER, rows);
        }
        return !u.enabled() || rows == null ? 0 : rows;
    }

    /** The next step that makes the backpack larger; steps that a permission already covers are passed over. */
    public Optional<PluginConfig.Step> next(Player player) {
        int n = nextIndex(player);
        return n < 0 ? Optional.empty() : Optional.of(plugin.settings().upgrades().steps().get(n));
    }

    private int nextIndex(Player player) {
        List<PluginConfig.Step> steps = plugin.settings().upgrades().steps();
        Shape now = plugin.packs().shapeFor(player);
        for (int n = 0; n < steps.size(); n++) {
            if (Shape.of(steps.get(n).rows(), now.pages()).rows() > now.rows()) {
                return n;
            }
        }
        return -1;
    }

    public Result buy(Player player) {
        if (!plugin.settings().upgrades().enabled()) {
            return Result.DISABLED;
        }
        Optional<PluginConfig.Step> next = next(player);
        if (next.isEmpty()) {
            return Result.MAXED;
        }
        PluginConfig.Step step = next.get();
        int index = nextIndex(player);
        if (player.getLevel() < step.levels()) {
            return Result.NOT_ENOUGH_LEVELS;
        }
        for (Map.Entry<String, Integer> e : step.items().entrySet()) {
            if (!player.getInventory().containsAtLeast(new ItemStack(material(e.getKey())), e.getValue())) {
                return Result.NOT_ENOUGH_ITEMS;
            }
        }
        step.items().forEach((m, amount) -> player.getInventory().removeItem(new ItemStack(material(m), amount)));
        player.setLevel(player.getLevel() - step.levels());
        player.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, index + 1);
        player.getPersistentDataContainer().set(purchasedRows, PersistentDataType.INTEGER, step.rows());
        return Result.DONE;
    }

    public static Material material(String name) {
        return Objects.requireNonNull(Material.matchMaterial(name));
    }

    /** Keep the original mapping for owners offline during the upgrade. Never replace it on reload. */
    static List<Integer> migration(java.nio.file.Path file, List<Integer> rows) throws java.io.IOException {
        if (java.nio.file.Files.notExists(file)) {
            if (rows.isEmpty()) return List.of();
            var temp = file.resolveSibling(file.getFileName() + ".tmp");
            java.nio.file.Files.write(temp, rows.stream().map(Object::toString).toList());
            java.nio.file.Files.move(temp, file, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        }
        var saved = java.nio.file.Files.readAllLines(file).stream().map(Integer::valueOf).toList();
        if (saved.isEmpty() || saved.stream().anyMatch(r -> r < 1 || r > 6))
            throw new java.io.IOException("Invalid upgrade history in " + file);
        return saved;
    }
}
