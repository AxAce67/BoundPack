package sh.aki.boundpack.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Fired when a player dies and the backpack contents are about to be added to the death drops
 * ({@code on-death: drop}). Another plugin, such as a graves plugin, can take the items: edit
 * {@link #getItems()}, or cancel to keep them in the backpack.
 */
public final class BackpackDeathDropEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();
    private final List<ItemStack> items;
    private boolean cancelled;

    public BackpackDeathDropEvent(Player player, List<ItemStack> items) {
        super(player);
        this.items = items;
    }

    /** The items that will be dropped. Changes are applied. */
    public List<ItemStack> getItems() {
        return items;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
