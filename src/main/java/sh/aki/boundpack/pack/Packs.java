package sh.aki.boundpack.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import sh.aki.boundpack.BoundPackPlugin;
import sh.aki.boundpack.api.BackpackDeathDropEvent;
import sh.aki.boundpack.config.PluginConfig;
import sh.aki.boundpack.text.Text;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Open backpacks. There is at most one live inventory per owner, shared by everyone looking at it,
 * so two viewers can never take the same item. Changes are written to the owner's player data at
 * the start of the next tick, which is before the server's next autosave.
 */
public final class Packs implements Listener {

    static final class Session implements InventoryHolder {
        final UUID owner;
        final ItemStack[] all;
        Inventory inventory;
        boolean dirty;

        Session(UUID owner, ItemStack[] all) {
            this.owner = owner;
            this.all = all;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final BoundPackPlugin plugin;
    private final PackStore store;
    private final Map<UUID, Session> sessions = new HashMap<>();

    public Packs(BoundPackPlugin plugin, PackStore store) {
        this.plugin = plugin;
        this.store = store;
    }

    public int rowsFor(Player owner) {
        for (int rows = 6; rows >= 1; rows--) {
            if (owner.hasPermission("boundpack.rows." + rows)) {
                return rows;
            }
        }
        return plugin.settings().backpack().rows();
    }

    /** Opens {@code owner}'s backpack for {@code viewer}. False when it could not be read. */
    public boolean open(Player viewer, Player owner) {
        Session s = sessions.get(owner.getUniqueId());
        if (s == null) {
            ItemStack[] all;
            try {
                all = store.load(owner);
            } catch (IllegalStateException e) {
                plugin.getLogger().severe(e.getMessage() + ": " + e.getCause());
                plugin.messages().send(viewer, "error.load-failed");
                return false;
            }
            s = new Session(owner.getUniqueId(), all);
            int size = rowsFor(owner) * 9;
            s.inventory = Bukkit.createInventory(s, size, Text.parse(plugin.settings().backpack().title()));
            s.inventory.setContents(Arrays.copyOf(all, size));
            sessions.put(owner.getUniqueId(), s);
        }
        viewer.openInventory(s.inventory);
        sound(viewer, "block.chest.open");
        return true;
    }

    private void flush(Session s) {
        Player owner = Bukkit.getPlayer(s.owner);
        if (owner == null) {
            return;
        }
        ItemStack[] visible = s.inventory.getContents();
        System.arraycopy(visible, 0, s.all, 0, visible.length);
        store.save(owner, s.all);
        s.dirty = false;
    }

    private void markDirty(Session s) {
        if (s.dirty) {
            return;
        }
        s.dirty = true;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (s.dirty && sessions.get(s.owner) == s) {
                flush(s);
            }
        });
    }

    private void saveAndClose(Session s) {
        flush(s);
        sessions.remove(s.owner);
        for (HumanEntity viewer : List.copyOf(s.inventory.getViewers())) {
            viewer.closeInventory();
        }
    }

    /**
     * Puts an item into the visible part of a player's backpack, for example a picked up item.
     * Returns what did not fit (blocked items never fit). Null when everything fit.
     */
    public ItemStack add(Player owner, ItemStack item) {
        if (blocked(item)) {
            return item;
        }
        Session s = sessions.get(owner.getUniqueId());
        if (s != null) {
            ItemStack rest = s.inventory.addItem(item).values().stream().findFirst().orElse(null);
            markDirty(s);
            return rest;
        }
        ItemStack[] all;
        try {
            all = store.load(owner);
        } catch (IllegalStateException e) {
            return item;
        }
        Inventory scratch = Bukkit.createInventory(null, rowsFor(owner) * 9);
        scratch.setContents(Arrays.copyOf(all, scratch.getSize()));
        ItemStack rest = scratch.addItem(item).values().stream().findFirst().orElse(null);
        ItemStack[] visible = scratch.getContents();
        System.arraycopy(visible, 0, all, 0, visible.length);
        store.save(owner, all);
        return rest;
    }

    public void closeAll() {
        List.copyOf(sessions.values()).forEach(this::saveAndClose);
    }

    private ItemStack incoming(InventoryClickEvent event, Inventory top) {
        boolean inTop = event.getRawSlot() >= 0 && event.getRawSlot() < top.getSize();
        InventoryAction action = event.getAction();
        if (action == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            return inTop ? null : event.getCurrentItem();
        }
        if (!inTop) {
            return null;
        }
        if (event.getClick() == ClickType.NUMBER_KEY) {
            return event.getHotbarButton() >= 0
                    ? event.getWhoClicked().getInventory().getItem(event.getHotbarButton()) : null;
        }
        if (event.getClick() == ClickType.SWAP_OFFHAND) {
            return event.getWhoClicked().getInventory().getItemInOffHand();
        }
        return switch (action) {
            case PLACE_ALL, PLACE_ONE, PLACE_SOME, SWAP_WITH_CURSOR -> event.getCursor();
            default -> null;
        };
    }

    private boolean blocked(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        return plugin.openers().isOpener(item) || plugin.settings().backpack().isBlocked(item.getType().name());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getInventory();
        if (!(top.getHolder(false) instanceof Session)) {
            return;
        }
        if (blocked(incoming(event, top))) {
            event.setCancelled(true);
            plugin.messages().send(event.getWhoClicked(), "error.blocked");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getInventory();
        if (top.getHolder(false) instanceof Session
                && event.getRawSlots().stream().anyMatch(s -> s < top.getSize()) && blocked(event.getOldCursor())) {
            event.setCancelled(true);
            plugin.messages().send(event.getWhoClicked(), "error.blocked");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder(false) instanceof Session s) {
            markDirty(s);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder(false) instanceof Session s) {
            markDirty(s);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Session s) || sessions.get(s.owner) != s) {
            return;
        }
        flush(s);
        if (event.getPlayer() instanceof Player p) {
            sound(p, "block.chest.close");
        }
        // The closing player is still counted as a viewer here.
        if (s.inventory.getViewers().size() <= 1) {
            sessions.remove(s.owner);
        }
    }

    /** Before anything else saves the player's data on quit (including inventory sync plugins). */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Session s = sessions.get(event.getPlayer().getUniqueId());
        if (s != null) {
            saveAndClose(s);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        Session s = sessions.get(player.getUniqueId());
        if (s != null) {
            saveAndClose(s);
        }
        if (plugin.settings().backpack().onDeath() != PluginConfig.DeathAction.DROP || event.getKeepInventory()) {
            return;
        }
        ItemStack[] all;
        try {
            all = store.load(player);
        } catch (IllegalStateException e) {
            plugin.getLogger().severe(e.getMessage() + ": " + e.getCause() + " (contents kept)");
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack item : all) {
            if (item != null && !item.getType().isAir()) {
                items.add(item);
            }
        }
        if (items.isEmpty()) {
            return;
        }
        BackpackDeathDropEvent drop = new BackpackDeathDropEvent(player, items);
        if (!drop.callEvent()) {
            return;
        }
        store.clear(player);
        event.getDrops().addAll(drop.getItems());
    }

    private void sound(Player player, String key) {
        if (plugin.settings().backpack().sounds()) {
            player.playSound(Sound.sound(Key.key(key), Sound.Source.BLOCK, 0.7f, 1f));
        }
    }
}
