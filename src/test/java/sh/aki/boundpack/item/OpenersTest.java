package sh.aki.boundpack.item;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenersTest {

    @Test
    void versionComparison() {
        assertTrue(Openers.atLeast("1.21.2", 1, 21, 2));
        assertTrue(Openers.atLeast("1.21.11", 1, 21, 2));
        assertTrue(Openers.atLeast("26.3", 1, 21, 2));
        assertTrue(Openers.atLeast("26.1.2", 1, 21, 2));
        assertFalse(Openers.atLeast("1.21.1", 1, 21, 2));
        assertFalse(Openers.atLeast("1.21", 1, 21, 2));
        assertFalse(Openers.atLeast("1.20.6", 1, 21, 2));
        assertTrue(Openers.atLeast("1.21.2-rc1", 1, 21, 2));
    }
}
