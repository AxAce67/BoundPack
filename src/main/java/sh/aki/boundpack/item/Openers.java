package sh.aki.boundpack.item;

import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.data.Powerable;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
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
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import sh.aki.boundpack.BoundPackPlugin;
import sh.aki.boundpack.config.PluginConfig;
import sh.aki.boundpack.text.Text;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The item that opens the backpack. It only opens the owner's own backpack, so a copy of it is
 * worth nothing; locking it just keeps it in the player's inventory.
 */
public final class Openers implements Listener {

    private static final Set<InventoryType> OWN_INVENTORY = Set.of(InventoryType.CRAFTING, InventoryType.CREATIVE,
            InventoryType.PLAYER);

    private final BoundPackPlugin plugin;
    private final NamespacedKey key;
    private final NamespacedKey recipeKey;
    /** On a player who died with the item and gets it back on respawn, also after a restart in between. */
    private final NamespacedKey owedKey;
    private Material material = Material.CHEST;
    private boolean warnedModel;

    public Openers(BoundPackPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "opener");
        this.owedKey = new NamespacedKey(plugin, "opener_owed");
        this.recipeKey = new NamespacedKey(plugin, "backpack");
    }

    /** Applies the item settings: material (bundles only exist from 1.21.2) and recipe. */
    public void reload() {
        Material m = Objects.requireNonNull(Material.matchMaterial(plugin.settings().item().material()));
        if (!exists(m)) {
            plugin.getLogger().warning(m + " does not exist on this server version; the backpack item is a CHEST");
            m = Material.CHEST;
        }
        material = m;
        registerRecipe();
    }

    /** Bundles are only usable without experiments from 1.21.2 on. */
    private static boolean exists(Material m) {
        return !m.name().endsWith("BUNDLE") || atLeast(Bukkit.getMinecraftVersion(), 1, 21, 2);
    }

    static boolean atLeast(String version, int... min) {
        String[] parts = version.split("[.-]");
        for (int i = 0; i < min.length; i++) {
            int v;
            try {
                v = i < parts.length ? Integer.parseInt(parts[i]) : 0;
            } catch (NumberFormatException e) {
                v = 0;
            }
            if (v != min[i]) {
                return v > min[i];
            }
        }
        return true;
    }

    private void registerRecipe() {
        Bukkit.removeRecipe(recipeKey);
        PluginConfig.Recipe r = plugin.settings().recipe();
        if (!r.enabled() || !enabled()) {
            return;
        }
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, create(Bukkit.getConsoleSender()));
        recipe.shape(r.shape().toArray(String[]::new));
        r.ingredients().forEach((k, m) -> recipe.setIngredient(k, Objects.requireNonNull(Material.matchMaterial(m))));
        Bukkit.addRecipe(recipe);
        Bukkit.getOnlinePlayers().forEach(p -> p.discoverRecipe(recipeKey));
    }

    public void unregisterRecipe() {
        Bukkit.removeRecipe(recipeKey);
    }

    public boolean isOpener(ItemStack item) {
        return item != null && !item.getType().isAir() && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    /** The item, named in the language of {@code reader}. */
    private ItemStack create(CommandSender reader) {
        PluginConfig.Item c = plugin.settings().item();
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(Text.item(c.name().isEmpty() ? plugin.messages().get(reader, "item.name")
                    : Text.parse(c.name())));
            meta.lore(c.lore() == null ? List.of(Text.item(plugin.messages().get(reader, "item.lore")))
                    : c.lore().stream().map(l -> Text.item(Text.parse(l))).toList());
            // Without this a bundle says it is empty, which looks as if the backpack were.
            meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            if (c.customModelData() > 0) {
                meta.setCustomModelData(c.customModelData());
            }
            if (!c.model().isEmpty()) {
                setItemModel(meta, c.model());
            }
        });
        return item;
    }

    /** Item models exist from 1.21.4; older servers just keep the normal look. */
    private void setItemModel(ItemMeta meta, String model) {
        NamespacedKey id = NamespacedKey.fromString(model);
        if (id == null) {
            return;
        }
        try {
            ItemMeta.class.getMethod("setItemModel", NamespacedKey.class).invoke(meta, id);
        } catch (ReflectiveOperationException e) {
            if (!warnedModel) {
                plugin.getLogger().warning("item.model needs Minecraft 1.21.4 or newer; it is ignored");
                warnedModel = true;
            }
        }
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
        return player.getInventory().addItem(create(player)).isEmpty();
    }

    private boolean enabled() {
        return plugin.settings().item().enabled();
    }

    private boolean locked() {
        return enabled() && plugin.settings().item().locked();
    }

    /** A recipe has one result for everyone, so the item is named for the player who crafts it. */
    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        if (event.getView().getPlayer() instanceof Player player && event.getRecipe() instanceof Keyed recipe
                && recipe.getKey().equals(recipeKey) && isOpener(event.getInventory().getResult())) {
            event.getInventory().setResult(create(player));
        }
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
        takeOut(event.getItem()).forEach(item -> player.getInventory().addItem(item).values()
                .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest)));
        if (player.hasPermission("boundpack.use")) {
            plugin.packs().openOwn(player);
        } else {
            plugin.messages().send(player, "error.no-permission");
        }
    }

    /** Empties a backpack bundle that items got into, which older versions let happen, and returns them. */
    private static List<ItemStack> takeOut(ItemStack opener) {
        if (!(opener.getItemMeta() instanceof BundleMeta meta) || !meta.hasItems()) {
            return List.of();
        }
        List<ItemStack> items = List.copyOf(meta.getItems());
        meta.setItems(null);
        opener.setItemMeta(meta);
        return items;
    }

    /** A powered shelf swaps the whole hotbar, whatever is in the hand. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onShelf(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (!locked() || event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null
                || !block.getType().name().endsWith("_SHELF")
                || !(block.getBlockData() instanceof Powerable shelf) || !shelf.isPowered()) {
            return;
        }
        for (int i = 0; i < 9; i++) {
            if (isOpener(event.getPlayer().getInventory().getItem(i))) {
                event.setUseInteractedBlock(Event.Result.DENY);
                return;
            }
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

    /** Armor stands: a kind of its own, not covered by the event above. */
    @EventHandler(ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent event) {
        if (locked() && isOpener(event.getPlayerItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (locked() && isOpener(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    /** A bundle used as a backpack must never store items itself, and must not go into another bundle. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBundleClick(InventoryClickEvent event) {
        ItemStack there = event.getCurrentItem();
        ItemStack cursor = event.getCursor();
        if (!enabled() || !isOpener(there) && !isOpener(cursor)) {
            return;
        }
        boolean both = there != null && !there.getType().isAir() && cursor != null && !cursor.getType().isAir();
        if (event.getClick().isRightClick() || both && (isBundle(there) || isBundle(cursor))) {
            event.setCancelled(true);
        }
    }

    private static boolean isBundle(ItemStack item) {
        return item.getType().name().endsWith("BUNDLE");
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
        if (!locked() || event.getKeepInventory()) {
            return;
        }
        List<ItemStack> openers = event.getDrops().stream().filter(this::isOpener).toList();
        if (openers.isEmpty()) {
            return;
        }
        event.getDrops().removeIf(this::isOpener);
        openers.forEach(opener -> event.getDrops().addAll(takeOut(opener)));
        event.getPlayer().getPersistentDataContainer().set(owedKey, PersistentDataType.BYTE, (byte) 1);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (player.getPersistentDataContainer().has(owedKey, PersistentDataType.BYTE)) {
            player.getPersistentDataContainer().remove(owedKey);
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
        if (plugin.settings().recipe().enabled()) {
            player.discoverRecipe(recipeKey);
        }
        if (enabled() && plugin.settings().item().giveOnJoin() && player.hasPermission("boundpack.use")
                && !has(player)) {
            give(player);
        }
    }
}
