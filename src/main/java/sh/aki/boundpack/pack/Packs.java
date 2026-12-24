package sh.aki.boundpack.pack;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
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
import org.bukkit.persistence.PersistentDataType;
import sh.aki.boundpack.BoundPackPlugin;
import sh.aki.boundpack.api.BackpackDeathDropEvent;
import sh.aki.boundpack.config.PluginConfig;
import sh.aki.boundpack.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Open backpacks. There is at most one live inventory per owner, shared by everyone looking at it,
 * so two viewers can never take the same item. Changes are written to the owner's player data at
 * the start of the next tick, which is before the server's next autosave.
 */
public final class Packs implements Listener {

    static final class Session implements InventoryHolder {
        final UUID owner;
        final ItemStack[] all;
        final Shape shape;
        int page;
        Inventory inventory;
        boolean dirty;

        Session(UUID owner, ItemStack[] all, Shape shape) {
            this.owner = owner;
            this.all = all;
            this.shape = shape;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final BoundPackPlugin plugin;
    private final PackStore store;
    private final NamespacedKey buttonKey;
    private final NamespacedKey autoSortKey;
    private final Map<UUID, Session> sessions = new HashMap<>();

    public Packs(BoundPackPlugin plugin, PackStore store) {
        this.plugin = plugin;
        this.store = store;
        this.buttonKey = new NamespacedKey(plugin, "page_button");
        this.autoSortKey = new NamespacedKey(plugin, "auto_sort");
    }

    /** Whether the player's backpack is sorted each time it is opened. */
    public boolean autoSort(Player owner) {
        PluginConfig.AutoSort settings = plugin.settings().autoSort();
        Byte chosen = owner.getPersistentDataContainer().get(autoSortKey, PersistentDataType.BYTE);
        return settings.allowed() && (chosen == null ? settings.defaultOn() : chosen != 0);
    }

    public void setAutoSort(Player owner, boolean on) {
        owner.getPersistentDataContainer().set(autoSortKey, PersistentDataType.BYTE, (byte) (on ? 1 : 0));
    }

    public int pagesFor(Player owner) {
        int pages = plugin.settings().backpack().pages();
        for (int p = Shape.MAX_PAGES; p > pages; p--) {
            if (owner.hasPermission("boundpack.pages." + p)) {
                return p;
            }
        }
        return pages;
    }

    public Shape shapeFor(Player owner) {
        return Shape.of(rowsFor(owner), pagesFor(owner));
    }

    private final Map<UUID, Long> lastFight = new HashMap<>();

    public int rowsFor(Player owner) {
        int rows = Math.max(plugin.settings().backpack().rows(), plugin.upgrades().rows(owner));
        for (int r = 6; r > rows; r--) {
            if (owner.hasPermission("boundpack.rows." + r)) {
                return r;
            }
        }
        return rows;
    }

    public boolean worldAllowed(Player player) {
        return !plugin.settings().backpack().disabledWorlds()
                .contains(player.getWorld().getName().toLowerCase(Locale.ROOT));
    }

    /** Seconds until the player may open their backpack after fighting another player, 0 when they may. */
    public long combatLeft(Player player) {
        Long last = lastFight.get(player.getUniqueId());
        long limit = plugin.settings().backpack().combatSeconds() * 1000L;
        return last == null ? 0 : Math.max(0, (last + limit - System.currentTimeMillis() + 999) / 1000);
    }

    /** Opening your own backpack, with the world and combat rules. Admins opening others skip them. */
    public boolean openOwn(Player player) {
        return openOwn(player, 0);
    }

    /** @param page from 1, or 0 for the first, or the one it is open at */
    public boolean openOwn(Player player, int page) {
        if (!worldAllowed(player)) {
            plugin.messages().send(player, "error.world");
            return false;
        }
        long left = combatLeft(player);
        if (left > 0) {
            plugin.messages().send(player, "error.combat", left);
            return false;
        }
        if (!open(player, player)) {
            return false;
        }
        Session s = sessions.get(player.getUniqueId());
        if (page > 0 && s != null && s.page != page - 1) {
            turn(s, page - 1);
        }
        return true;
    }

    /** Sorts all visible slots of a backpack, over every page: same items merged, then by type. */
    public boolean sort(Player owner) {
        try {
            edit(owner, (all, shape) -> {
                sort(all, shape);
                return null;
            });
            return true;
        } catch (IllegalStateException e) {
            plugin.messages().send(owner, "error.load-failed");
            return false;
        }
    }

    private static void sort(ItemStack[] all, Shape shape) {
        ItemStack[] before = all.clone();
        List<ItemStack> items = new ArrayList<>();
        for (int i : shape.storage()) {
            if (all[i] != null && !all[i].getType().isAir()) {
                items.add(all[i]);
            }
            all[i] = null;
        }
        items.sort(Comparator.comparing((ItemStack i) -> i.getType().name()).thenComparing(i -> -i.getAmount()));
        for (ItemStack item : items) {
            if (insert(all, shape, item) != null) {
                // Stacks larger than usual need more room apart: leave everything where it was.
                System.arraycopy(before, 0, all, 0, all.length);
                return;
            }
        }
    }

    /**
     * Puts an item into a player's backpack, on any page, for example a picked up item.
     * Returns what did not fit (blocked items never fit). Null when everything fit.
     */
    public ItemStack add(Player owner, ItemStack item) {
        if (blocked(item)) {
            return item;
        }
        try {
            return edit(owner, (all, shape) -> insert(all, shape, item));
        } catch (IllegalStateException e) {
            return item; // the backpack can't be read: nothing went in
        }
    }

    /** How many of an item would fit into a player's backpack. Changes nothing. */
    public int room(Player owner, ItemStack item) {
        if (blocked(item)) {
            return 0;
        }
        try {
            Session s = sessions.get(owner.getUniqueId());
            if (s != null) {
                flush(s);
            }
            // Read again: a trial on the open session's items would change them.
            ItemStack rest = insert(store.load(owner), s != null ? s.shape : shapeFor(owner), item);
            return item.getAmount() - (rest == null ? 0 : rest.getAmount());
        } catch (IllegalStateException e) {
            return 0;
        }
    }

    /** Items of one kind in a backpack: how many on each page, counted from 1. */
    public record Found(ItemStack item, SortedMap<Integer, Integer> pages) {
        public int total() {
            return pages.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    /**
     * The matching items by kind and by the name given on an anvil, in the order they lie there. Changes nothing.
     *
     * @throws IllegalStateException when the contents cannot be read
     */
    public List<Found> find(Player owner, Predicate<ItemStack> wanted) {
        Session s = sessions.get(owner.getUniqueId());
        if (s != null) {
            flush(s);
        }
        ItemStack[] all = s != null ? s.all : store.load(owner);
        Shape shape = s != null ? s.shape : shapeFor(owner);
        if (s == null && autoSort(owner)) {
            sort(all, shape); // as it will be when the player opens it
        }
        Map<String, Found> found = new LinkedHashMap<>();
        for (int i : shape.storage()) {
            ItemStack item = all[i];
            if (item != null && !item.getType().isAir() && wanted.test(item)) {
                found.computeIfAbsent(item.getType() + "/" + givenName(item), k -> new Found(item.clone(), new TreeMap<>()))
                        .pages().merge(i / Shape.STRIDE + 1, item.getAmount(), Integer::sum);
            }
        }
        return List.copyOf(found.values());
    }

    /** The name given on an anvil or by a plugin, or "". */
    public static String givenName(ItemStack item) {
        Component name = item.hasItemMeta() ? item.getItemMeta().displayName() : null;
        return name == null ? "" : PlainTextComponentSerializer.plainText().serialize(name);
    }

    private interface Change {
        ItemStack apply(ItemStack[] all, Shape shape);
    }

    /**
     * Applies a change to the stored contents, through the open session if there is one.
     *
     * @throws IllegalStateException when the contents cannot be read; nothing is changed then
     */
    private ItemStack edit(Player owner, Change change) {
        Session s = sessions.get(owner.getUniqueId());
        if (s != null) {
            flush(s);
            ItemStack rest = change.apply(s.all, s.shape);
            store.save(owner, s.all);
            render(s);
            return rest;
        }
        ItemStack[] all = store.load(owner);
        ItemStack rest = change.apply(all, shapeFor(owner));
        store.save(owner, all);
        return rest;
    }

    /** Merges into similar stacks first, then fills empty slots. Returns what did not fit. */
    private static ItemStack insert(ItemStack[] all, Shape shape, ItemStack item) {
        ItemStack left = item.clone();
        List<Integer> slots = shape.storage();
        for (int i : slots) {
            ItemStack there = all[i];
            if (there != null && there.isSimilar(left) && there.getAmount() < there.getMaxStackSize()) {
                int move = Math.min(left.getAmount(), there.getMaxStackSize() - there.getAmount());
                there.setAmount(there.getAmount() + move);
                left.setAmount(left.getAmount() - move);
                if (left.getAmount() == 0) {
                    return null;
                }
            }
        }
        for (int i : slots) {
            if (all[i] == null || all[i].getType().isAir()) {
                int move = Math.min(left.getAmount(), left.getMaxStackSize());
                ItemStack put = left.clone();
                put.setAmount(move);
                all[i] = put;
                left.setAmount(left.getAmount() - move);
                if (left.getAmount() == 0) {
                    return null;
                }
            }
        }
        return left;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFight(EntityDamageByEntityEvent event) {
        if (plugin.settings().backpack().combatSeconds() <= 0 || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = event.getDamager() instanceof Player p ? p
                : event.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p2 ? p2 : null;
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        long now = System.currentTimeMillis();
        lastFight.put(victim.getUniqueId(), now);
        lastFight.put(attacker.getUniqueId(), now);
        for (Player p : List.of(victim, attacker)) {
            Session s = sessions.get(p.getUniqueId());
            if (s != null && s.inventory.getViewers().contains(p)) {
                p.closeInventory();
            }
        }
    }

    private Component title(Player owner) {
        String own = plugin.settings().backpack().title();
        return own.isEmpty() ? plugin.messages().get(owner, "pack.title") : Text.parse(own);
    }

    /** Opens {@code owner}'s backpack for {@code viewer}. False when it could not be read. */
    public boolean open(Player viewer, Player owner) {
        if (viewer.isDead()) {
            return false;
        }
        // Opening the same screen again would close it on the way, which ends the session it belongs to.
        if (viewer.getOpenInventory().getTopInventory().getHolder(false) instanceof Session) {
            viewer.closeInventory();
        }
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
            Shape shape = shapeFor(owner);
            if (autoSort(owner)) {
                sort(all, shape); // stored when the screen closes, like everything else done in it
            }
            s = new Session(owner.getUniqueId(), all, shape);
            s.inventory = Bukkit.createInventory(s, s.shape.viewSize(), title(owner));
            render(s);
            sessions.put(owner.getUniqueId(), s);
        }
        viewer.openInventory(s.inventory);
        if (!s.inventory.getViewers().contains(viewer)) { // another plugin did not allow it
            if (s.inventory.getViewers().isEmpty()) {
                sessions.remove(s.owner, s);
            }
            return false;
        }
        sound(viewer, "block.chest.open");
        return true;
    }

    private void render(Session s) {
        s.inventory.clear();
        for (int i = 0; i < s.shape.pageSlots(); i++) {
            s.inventory.setItem(i, s.all[s.shape.index(s.page, i)]);
        }
        if (!s.shape.paged()) {
            return;
        }
        int row = s.shape.pageSlots();
        for (int i = 0; i < 9; i++) {
            s.inventory.setItem(row + i, button(Material.GRAY_STAINED_GLASS_PANE, "fill", Component.space()));
        }
        Player owner = Bukkit.getPlayer(s.owner);
        if (s.page > 0) {
            s.inventory.setItem(row, button(Material.ARROW, "previous", plugin.messages().get(owner, "page.previous")));
        }
        s.inventory.setItem(row + 4, button(Material.PAPER, "info",
                plugin.messages().get(owner, "page.info", s.page + 1, s.shape.pages())));
        if (s.page < s.shape.pages() - 1) {
            s.inventory.setItem(row + 8, button(Material.ARROW, "next", plugin.messages().get(owner, "page.next")));
        }
    }

    private ItemStack button(Material material, String kind, Component name) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(Text.item(name));
            meta.getPersistentDataContainer().set(buttonKey, PersistentDataType.STRING, kind);
        });
        return item;
    }

    private String buttonOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(buttonKey, PersistentDataType.STRING);
    }

    /** Only the item rows of the current page are stored; the button row never is. */
    private void flush(Session s) {
        Player owner = Bukkit.getPlayer(s.owner);
        if (owner == null) {
            return;
        }
        for (int i = 0; i < s.shape.pageSlots(); i++) {
            ItemStack item = s.inventory.getItem(i);
            s.all[s.shape.index(s.page, i)] = buttonOf(item) == null ? item : null;
        }
        store.save(owner, s.all);
        s.dirty = false;
    }

    private void turn(Session s, int page) {
        if (page < 0 || page >= s.shape.pages() || sessions.get(s.owner) != s) {
            return;
        }
        flush(s);
        s.page = page;
        render(s);
        for (HumanEntity viewer : s.inventory.getViewers()) {
            if (viewer instanceof Player p) {
                sound(p, "item.book.page_turn");
            }
        }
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

    /** Saves and closes one owner's backpack, for example before its size changes. */
    public void close(Player owner) {
        Session s = sessions.get(owner.getUniqueId());
        if (s != null) {
            saveAndClose(s);
        }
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
            case COLLECT_TO_CURSOR, CLONE_STACK, NOTHING -> null;
            default -> event.getCursor(); // also into a bundle that lies in the backpack
        };
    }

    private boolean blocked(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        return plugin.openers().isOpener(item) || buttonOf(item) != null
                || plugin.settings().backpack().isBlocked(item.getType().name());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getInventory();
        if (!(top.getHolder(false) instanceof Session s)) {
            return;
        }
        if (sessions.get(s.owner) != s) { // no longer the live screen: nothing done here would be saved
            event.setCancelled(true);
            return;
        }
        if (s.shape.isButtonRow(event.getRawSlot()) || buttonOf(event.getCurrentItem()) != null
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR && s.shape.paged()) {
            event.setCancelled(true);
            String button = buttonOf(event.getCurrentItem());
            if ("previous".equals(button) || "next".equals(button)) {
                int to = s.page + ("next".equals(button) ? 1 : -1);
                plugin.getServer().getScheduler().runTask(plugin, () -> turn(s, to));
            }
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
        if (top.getHolder(false) instanceof Session session && (sessions.get(session.owner) != session
                || event.getRawSlots().stream().anyMatch(session.shape::isButtonRow))) {
            event.setCancelled(true);
            return;
        }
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
        // Kept for players who leave: joining again must not end the wait.
        long over = System.currentTimeMillis() - plugin.settings().backpack().combatSeconds() * 1000L;
        lastFight.values().removeIf(at -> at < over);
        Session s = sessions.get(event.getPlayer().getUniqueId());
        if (s != null) {
            saveAndClose(s);
        }
    }

    private record Dropped(ItemStack[] all, List<ItemStack> items) {
    }

    /** What dying players' backpacks held, until the death is final. */
    private final Map<UUID, Dropped> dropped = new HashMap<>();

    /**
     * A plugin that ran later called the death off: the drops are gone, so the backpack is filled again. When it
     * only kept the inventory, what still lies in the drops goes back; the rest was taken, for example by a grave.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void afterDeath(PlayerDeathEvent event) {
        Dropped d = dropped.remove(event.getPlayer().getUniqueId());
        if (d == null) {
            return;
        }
        if (event.isCancelled()) {
            store.save(event.getPlayer(), d.all());
        } else if (event.getKeepInventory()) {
            for (ItemStack item : d.items()) {
                if (event.getDrops().remove(item)) {
                    ItemStack rest = add(event.getPlayer(), item);
                    if (rest != null) {
                        event.getDrops().add(rest);
                    }
                }
            }
        }
    }

    /** Late enough to see that another plugin keeps the inventory, before graves plugins collect the drops. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        Session s = sessions.get(player.getUniqueId());
        if (s != null) {
            flush(s);
            sessions.remove(s.owner);
            for (HumanEntity viewer : List.copyOf(s.inventory.getViewers())) {
                if (!viewer.equals(player)) {
                    viewer.closeInventory();
                }
            }
            // The server closes the dying player's screen itself, as with a chest; newer versions then drop the item
            // on the cursor. Closed here, that item would go into an inventory that is about to be emptied.
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (s.inventory.getViewers().contains(player)) {
                    player.closeInventory();
                }
            });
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
        dropped.put(player.getUniqueId(), new Dropped(all, List.copyOf(drop.getItems())));
        event.getDrops().addAll(drop.getItems());
    }

    private void sound(Player player, String key) {
        if (plugin.settings().backpack().sounds()) {
            player.playSound(Sound.sound(Key.key(key), Sound.Source.BLOCK, 0.7f, 1f));
        }
    }
}
