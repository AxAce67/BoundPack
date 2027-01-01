package sh.aki.boundpack.pack;

import java.util.ArrayList;
import java.util.List;

/**
 * How a backpack is laid out. Every page owns 54 stored slots, so items keep their place when the number of
 * rows changes. With more than one page the screen has at most 5 rows of items and a row of page buttons.
 */
public record Shape(int rows, int pages) {

    public static final int STRIDE = 54;
    public static final int MAX_PAGES = 10;

    public static Shape of(int rows, int pages) {
        int p = Math.max(1, Math.min(pages, MAX_PAGES));
        int r = Math.max(1, Math.min(rows, p > 1 ? 5 : 6));
        return new Shape(r, p);
    }

    public boolean paged() {
        return pages > 1;
    }

    public int pageSlots() {
        return rows * 9;
    }

    public int viewSize() {
        return paged() ? pageSlots() + 9 : pageSlots();
    }

    public int index(int page, int slot) {
        return page * STRIDE + slot;
    }

    /** Stored slots that are visible on some page, in page order. */
    public List<Integer> storage() {
        List<Integer> slots = new ArrayList<>(pages * pageSlots());
        for (int p = 0; p < pages; p++) {
            for (int i = 0; i < pageSlots(); i++) {
                slots.add(index(p, i));
            }
        }
        return slots;
    }

    /** Whole stacks only. Leave both occupied destinations and any overflow untouched. */
    int recover(Object[] all, boolean move) {
        List<Integer> visible = storage();
        boolean[] active = new boolean[all.length];
        for (int index : visible) active[index] = true;
        int remaining = 0;
        int next = 0;
        for (int i = 0; i < all.length; i++) {
            if (active[i] || all[i] == null) continue;
            while (next < visible.size() && all[visible.get(next)] != null) next++;
            if (!move || next == visible.size()) {
                remaining++;
                continue;
            }
            all[visible.get(next++)] = all[i];
            all[i] = null;
        }
        return remaining;
    }

    public boolean isButtonRow(int rawSlot) {
        return paged() && rawSlot >= pageSlots() && rawSlot < viewSize();
    }
}
