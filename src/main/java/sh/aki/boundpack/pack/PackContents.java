package sh.aki.boundpack.pack;

import org.bukkit.inventory.ItemStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Operations on stored slots only. Viewer controls and hidden rows are never touched. */
final class PackContents {
    private PackContents() {}

    static void sort(ItemStack[] all, Shape shape) {
        ItemStack[] before = all.clone();
        List<Integer> slots = shape.storage();
        List<ItemStack> items = new ArrayList<>();
        for (int i : slots) {
            if (all[i] != null && !all[i].getType().isAir()) {
                items.add(all[i]);
            }
            all[i] = null;
        }
        items.sort(Comparator.comparing((ItemStack i) -> i.getType().name()).thenComparing(i -> -i.getAmount()));
        for (ItemStack item : items) {
            if (insert(all, slots, item) != null) {
                // Stacks larger than usual need more room apart: leave everything where it was.
                System.arraycopy(before, 0, all, 0, all.length);
                return;
            }
        }
    }

    /** Merges into similar stacks first, then fills empty slots. Returns what did not fit. */
    static ItemStack insert(ItemStack[] all, Shape shape, ItemStack item) {
        return insert(all, shape.storage(), item);
    }

    private static ItemStack insert(ItemStack[] all, List<Integer> slots, ItemStack item) {
        ItemStack left = item.clone();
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
}
