package sh.aki.boundpack.pack;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapeTest {

    @Test
    void singlePage() {
        Shape s = Shape.of(6, 1);
        assertFalse(s.paged());
        assertEquals(54, s.viewSize());
        assertEquals(54, s.storage().size());
        assertFalse(s.isButtonRow(53));
    }

    @Test
    void pagesLeaveRoomForButtons() {
        Shape s = Shape.of(6, 3);
        assertEquals(5, s.rows());
        assertEquals(54, s.viewSize());
        assertTrue(s.isButtonRow(45));
        assertTrue(s.isButtonRow(53));
        assertFalse(s.isButtonRow(44));
        assertFalse(s.isButtonRow(54));
        List<Integer> slots = s.storage();
        assertEquals(135, slots.size());
        assertEquals(54, slots.get(45));
        assertEquals(108 + 44, slots.getLast());
    }

    @Test
    void storedSlotsDoNotMoveWhenRowsChange() {
        assertEquals(Shape.of(3, 2).index(1, 5), Shape.of(5, 2).index(1, 5));
    }

    @Test
    void clamps() {
        assertEquals(new Shape(1, 1), Shape.of(0, 0));
        assertEquals(new Shape(5, 10), Shape.of(9, 99));
    }

    @Test
    void legacyPurchasesSurviveStepInsertionAndRemoval(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir)
            throws Exception {
        var file = dir.resolve("steps.txt");
        assertEquals(List.of(4, 6), Upgrades.migration(file, List.of(4, 6)));
        assertEquals(6, Upgrades.migration(file, List.of(4, 5, 6)).get(1));
        assertEquals(6, Upgrades.migration(file, List.of(5)).get(1));
        assertEquals(5, Shape.of(6, 2).rows());
    }

    @Test
    void recoveryDoesNotWriteOverOccupiedSlots() {
        Shape shape = Shape.of(5, 2);
        String[] items = new String[540];
        for (int i : shape.storage()) items[i] = "occupied";
        items[45] = "a";
        items[53] = "b";
        assertEquals(2, shape.recover(items, true));
        items[54] = null;
        assertEquals(2, shape.recover(items, false));
        assertEquals(1, shape.recover(items, true));
        assertEquals("a", items[54]);
        assertEquals("b", items[53]);
        assertEquals("occupied", items[55]);
        assertEquals(1, shape.recover(items, true));
    }
}
