package sh.aki.boundpack.pack;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;

/**
 * Keeps a player's backpack in the player's own data (PersistentDataContainer). It is saved in the
 * same file and at the same moment as the inventory, so a crash rolls both back together and items
 * cannot be duplicated between them. Inventory sync plugins that copy player data carry it along.
 */
public final class PackStore {

    private final NamespacedKey key;

    public PackStore(NamespacedKey key) {
        this.key = key;
    }

    /** @throws IllegalStateException when the stored items cannot be read; nothing is changed then */
    public ItemStack[] load(Player player) {
        byte[] raw = player.getPersistentDataContainer().get(key, PersistentDataType.BYTE_ARRAY);
        ItemStack[] items = new ItemStack[PackCodec.MAX_SLOTS];
        try {
            for (Map.Entry<Integer, byte[]> e : PackCodec.decode(raw).entrySet()) {
                items[e.getKey()] = ItemStack.deserializeBytes(e.getValue());
            }
        } catch (RuntimeException e) {
            throw new IllegalStateException("cannot read the backpack of " + player.getName(), e);
        }
        return items;
    }

    public void save(Player player, ItemStack[] items) {
        Map<Integer, byte[]> slots = new HashMap<>();
        for (int i = 0; i < Math.min(items.length, PackCodec.MAX_SLOTS); i++) {
            ItemStack item = items[i];
            if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
                slots.put(i, item.serializeAsBytes());
            }
        }
        if (slots.isEmpty()) {
            player.getPersistentDataContainer().remove(key);
        } else {
            player.getPersistentDataContainer().set(key, PersistentDataType.BYTE_ARRAY, PackCodec.encode(slots));
        }
    }

    public void clear(Player player) {
        player.getPersistentDataContainer().remove(key);
    }
}
