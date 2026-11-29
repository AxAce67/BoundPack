package sh.aki.boundpack.pack;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackCodecTest {

    @Test
    void roundTrip() {
        Map<Integer, byte[]> slots = Map.of(0, new byte[]{1, 2, 3}, 53, new byte[]{9}, 17, new byte[300]);
        Map<Integer, byte[]> back = PackCodec.decode(PackCodec.encode(slots));
        assertEquals(slots.keySet(), back.keySet());
        slots.forEach((k, v) -> assertArrayEquals(v, back.get(k)));
    }

    @Test
    void emptyAndMissing() {
        assertTrue(PackCodec.decode(null).isEmpty());
        assertTrue(PackCodec.decode(new byte[0]).isEmpty());
        assertTrue(PackCodec.decode(PackCodec.encode(Map.of())).isEmpty());
    }

    @Test
    void rejectsSlotsOutOfRange() {
        assertThrows(IllegalArgumentException.class, () -> PackCodec.encode(Map.of(54, new byte[]{1})));
        assertThrows(IllegalArgumentException.class, () -> PackCodec.encode(Map.of(-1, new byte[]{1})));
    }

    @Test
    void rejectsDamagedData() {
        byte[] good = PackCodec.encode(Map.of(3, new byte[]{1, 2, 3, 4}));
        byte[] truncated = java.util.Arrays.copyOf(good, good.length - 2);
        byte[] trailing = java.util.Arrays.copyOf(good, good.length + 1);
        byte[] future = good.clone();
        future[0] = 99;
        for (byte[] bad : new byte[][]{truncated, trailing, future, {1}, {1, 0, 1, 70, 0, 0, 0, 1, 5}}) {
            assertThrows(IllegalArgumentException.class, () -> PackCodec.decode(bad));
        }
    }
}
