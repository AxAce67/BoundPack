package sh.aki.boundpack.pack;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchTest {

    @Test
    void findsPartsOfAnyName() {
        assertTrue(Search.matches("Oak Log", "dark_oak_log", ""));
        assertTrue(Search.matches("oak_l", "dark_oak_log", ""));
        assertTrue(Search.matches("ダイヤ", "diamond", "ダイヤモンド"));
        assertTrue(Search.matches("だいや", "diamond", "ダイヤモンド"));
        assertTrue(Search.matches("ﾀﾞｲﾔ", "diamond", "ダイヤモンド"));
        assertTrue(Search.matches("excalibur", "iron_sword", "鉄の剣", "Excalibur II"));
        assertFalse(Search.matches("ダイヤ", "diamond", ""));
        assertFalse(Search.matches(" ", "diamond"));
    }

    @Test
    void onlyJapaneseNeedsJapaneseNames() {
        assertTrue(Search.needsJapanese("石"));
        assertTrue(Search.needsJapanese("ﾀﾞｲﾔ"));
        assertFalse(Search.needsJapanese("oak log"));
    }
}
