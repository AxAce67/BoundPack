package sh.aki.boundpack.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import sh.aki.boundpack.BoundPackPlugin;

/** Items that do not fit into a full inventory go into the backpack, for players who switched it on. */
public final class AutoPickup implements Listener {

    private final BoundPackPlugin plugin;
    private final NamespacedKey key;

    public AutoPickup(BoundPackPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "auto_pickup");
    }

    public boolean isOn(Player player) {
        Byte b = player.getPersistentDataContainer().get(key, PersistentDataType.BYTE);
        return b == null ? plugin.settings().autoPickup().defaultOn() : b != 0;
    }

    public void set(Player player, boolean on) {
        player.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) (on ? 1 : 0));
    }

    /** Only when nothing fits into the inventory; a partial fit is picked up normally first. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(PlayerAttemptPickupItemEvent event) {
        Player player = event.getPlayer();
        Item entity = event.getItem();
        ItemStack stack = entity.getItemStack();
        if (event.getRemaining() < stack.getAmount() || !plugin.settings().autoPickup().allowed()
                || !player.hasPermission("boundpack.use") || !isOn(player) || !plugin.packs().worldAllowed(player)) {
            return;
        }
        ItemStack rest = plugin.packs().add(player, stack.clone());
        int moved = stack.getAmount() - (rest == null ? 0 : rest.getAmount());
        if (moved <= 0) {
            return;
        }
        event.setCancelled(true);
        if (rest == null) {
            entity.remove();
        } else {
            entity.setItemStack(rest);
        }
        player.playSound(Sound.sound(Key.key("entity.item.pickup"), Sound.Source.PLAYER, 0.2f, 0.8f));
    }
}
