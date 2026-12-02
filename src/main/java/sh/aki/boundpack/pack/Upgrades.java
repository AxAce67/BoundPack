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

    public Upgrades(BoundPackPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "upgrades");
    }

    public int bought(Player player) {
        Integer n = player.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        return n == null ? 0 : n;
    }

    /** Rows from upgrades, or 0 when none apply. */
    public int rows(Player player) {
        PluginConfig.Upgrades u = plugin.settings().upgrades();
        int n = Math.min(bought(player), u.steps().size());
        return !u.enabled() || n == 0 ? 0 : u.steps().get(n - 1).rows();
    }

    public Optional<PluginConfig.Step> next(Player player) {
        List<PluginConfig.Step> steps = plugin.settings().upgrades().steps();
        int n = bought(player);
        return n < steps.size() ? Optional.of(steps.get(n)) : Optional.empty();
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
        player.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, bought(player) + 1);
        return Result.DONE;
    }

    private static Material material(String name) {
        return Objects.requireNonNull(Material.matchMaterial(name));
    }
}
