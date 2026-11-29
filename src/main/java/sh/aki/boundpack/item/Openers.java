package sh.aki.boundpack.item;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import sh.aki.boundpack.BoundPackPlugin;
import sh.aki.boundpack.config.PluginConfig;
import sh.aki.boundpack.text.Text;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The item that opens the backpack. It only opens the owner's own backpack, so a copy of it is
 * worth nothing; locking it just keeps it in the player's inventory.
 */
public final class Openers implements Listener {

    private static final Set<InventoryType> OWN_INVENTORY = Set.of(InventoryType.CRAFTING, InventoryType.CREATIVE,
            InventoryType.PLAYER);

    private final BoundPackPlugin plugin;
    private final NamespacedKey key;
    private final Set<UUID> keptOnDeath = new HashSet<>();

    public Openers(BoundPackPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "opener");
    }

    public boolean isOpener(ItemStack item) {
        return item != null && !item.getType().isAir() && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public ItemStack create() {
        PluginConfig.Item c = plugin.settings().item();
        ItemStack item = new ItemStack(Objects.requireNonNull(Material.matchMaterial(c.material())));
        item.editMeta(meta -> {
            meta.displayName(Text.item(Text.parse(c.name())));
            meta.lore(c.lore().stream().map(l -> Text.item(Text.parse(l))).toList());
            meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        });
        return item;
    }

    public boolean has(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isOpener(item)) {
                return true;
            }
        }
        return false;
    }

    /** False when the inventory is full. */
    public boolean give(Player player) {
        return player.getInventory().addItem(create()).isEmpty();
    }

    private boolean enabled() {
        return plugin.settings().item().enabled();
    }

    private boolean locked() {
        return enabled() && plugin.settings().item().locked();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        if (!enabled() || !isOpener(event.getItem())) {
            return;
        }
        event.setCancelled(true);
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (player.hasPermission("boundpack.use")) {
            plugin.packs().open(player, player);
        } else {
            plugin.messages().send(player, "error.no-permission");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (enabled() && isOpener(event.getItemInHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (locked() && isOpener(event.getPlayer().getInventory().getItem(event.getHand()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (locked() && isOpener(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    /** With another container open, the item must stay out of it. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getInventory();
        if (!locked() || OWN_INVENTORY.contains(top.getType())) {
            return;
        }
        boolean hotbar = event.getHotbarButton() >= 0
                && isOpener(event.getWhoClicked().getInventory().getItem(event.getHotbarButton()));
        boolean offhand = event.getClick() == ClickType.SWAP_OFFHAND
                && isOpener(event.getWhoClicked().getInventory().getItemInOffHand());
        if (isOpener(event.getCurrentItem()) || isOpener(event.getCursor()) || hotbar || offhand) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getInventory();
        if (locked() && !OWN_INVENTORY.contains(top.getType()) && isOpener(event.getOldCursor())
                && event.getRawSlots().stream().anyMatch(s -> s < top.getSize())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDeath(PlayerDeathEvent event) {
        if (locked() && !event.getKeepInventory() && event.getDrops().removeIf(this::isOpener)) {
            keptOnDeath.add(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (keptOnDeath.remove(player.getUniqueId())) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && !has(player)) {
                    give(player);
                }
            });
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (enabled() && plugin.settings().item().giveOnJoin() && player.hasPermission("boundpack.use")
                && !has(player)) {
            give(player);
        }
    }
}
