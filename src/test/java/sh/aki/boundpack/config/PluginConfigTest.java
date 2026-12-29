package sh.aki.boundpack.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginConfigTest {

    private static final Predicate<String> ITEMS = Set.of("CHEST", "DIAMOND", "ENDER_CHEST", "SHULKER_BOX",
            "RED_SHULKER_BOX", "BUNDLE", "LEATHER", "STRING", "IRON_INGOT", "GOLD_INGOT")::contains;

    private static YamlConfiguration yaml(String s) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString(s);
        return c;
    }

    @Test
    void bundledConfigLoadsCleanly() throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("config.yml")) {
            PluginConfig c = PluginConfig.parse(
                    YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)), ITEMS);
            assertEquals(List.of(), c.warnings());
            assertEquals(3, c.backpack().rows());
            assertEquals(PluginConfig.DeathAction.KEEP, c.backpack().onDeath());
            assertTrue(c.item().locked());
            assertEquals("BUNDLE", c.item().material());
            assertTrue(c.recipe().enabled());
            assertEquals(List.of("LSL", "LCL", "LLL"), c.recipe().shape());
            assertEquals("LEATHER", c.recipe().ingredients().get('L'));
            assertTrue(c.autoPickup().allowed());
            assertFalse(c.autoPickup().defaultOn());
            assertTrue(c.autoSort().allowed());
            assertFalse(c.autoSort().defaultOn());
            assertFalse(c.upgrades().enabled());
            assertEquals(3, c.upgrades().steps().size());
            assertEquals(0, c.backpack().combatSeconds());
            assertEquals(0, c.item().customModelData());
            assertEquals("", c.backpack().title());
            assertEquals("", c.item().name());
            assertNull(c.item().lore());
        }
    }

    @Test
    void textsFromOlderFilesFollowThePlayerAndOwnTextsStay() throws Exception {
        PluginConfig old = PluginConfig.parse(yaml("""
                backpack:
                  title: "<dark_gray>Backpack"
                item:
                  name: "<gold>Backpack <gray>(Right click)"
                  lore: ["<gray>Your personal storage"]
                """), ITEMS);
        assertEquals("", old.backpack().title());
        assertEquals("", old.item().name());
        assertNull(old.item().lore());
        PluginConfig own = PluginConfig.parse(yaml("""
                backpack:
                  title: "My bag"
                item:
                  name: "Bag"
                  lore: []
                """), ITEMS);
        assertEquals("My bag", own.backpack().title());
        assertEquals("Bag", own.item().name());
        assertEquals(List.of(), own.item().lore());
    }

    @Test
    void blockedItemsAndShulkerBoxes() throws Exception {
        PluginConfig c = PluginConfig.parse(yaml("""
                backpack:
                  blocked-items: [ender_chest, NOPE]
                  allow-shulker-boxes: false
                  on-death: drop
                """), ITEMS);
        assertTrue(c.backpack().isBlocked("ENDER_CHEST"));
        assertTrue(c.backpack().isBlocked("RED_SHULKER_BOX"));
        assertFalse(c.backpack().isBlocked("DIAMOND"));
        assertEquals(PluginConfig.DeathAction.DROP, c.backpack().onDeath());
        assertEquals(1, c.warnings().size());
    }

    @Test
    void badValuesFallBack() throws Exception {
        PluginConfig c = PluginConfig.parse(yaml("""
                backpack: {rows: 9, on-death: explode}
                item: {material: NOPE}
                """), ITEMS);
        assertEquals(6, c.backpack().rows());
        assertEquals(PluginConfig.DeathAction.KEEP, c.backpack().onDeath());
        assertEquals("CHEST", c.item().material());
        assertEquals(3, c.warnings().size());
    }

    @Test
    void badRecipesAreDisabled() throws Exception {
        for (String recipe : new String[]{
                "recipe: {shape: [\"AB\", \"A\"], ingredients: {A: CHEST, B: STRING}}",
                "recipe: {shape: [\"AX\"], ingredients: {A: CHEST}}",
                "recipe: {shape: [\"A\"], ingredients: {A: NOPE}}",
                "recipe: {shape: [\"AAAA\"], ingredients: {A: CHEST}}",
        }) {
            PluginConfig c = PluginConfig.parse(yaml(recipe), ITEMS);
            assertFalse(c.recipe().enabled(), recipe);
            assertEquals(1, c.warnings().size(), recipe);
        }
        PluginConfig off = PluginConfig.parse(yaml("recipe: {enabled: false}"), ITEMS);
        assertFalse(off.recipe().enabled());
        assertTrue(off.warnings().isEmpty());
    }

    @Test
    void upgrades() throws Exception {
        PluginConfig c = PluginConfig.parse(yaml("""
                backpack: {rows: 3}
                upgrades:
                  enabled: true
                  steps:
                    - {rows: 4, levels: 5, items: ["iron_ingot:8", "IRON_INGOT:2"]}
                    - {rows: 6, levels: 0}
                """), ITEMS);
        assertTrue(c.upgrades().enabled());
        assertEquals(10, c.upgrades().steps().getFirst().items().get("IRON_INGOT"));
        assertEquals(6, c.upgrades().steps().get(1).rows());
        assertTrue(c.warnings().isEmpty());

        for (String bad : new String[]{
                "upgrades: {enabled: true, steps: [{rows: 4, levels: '5'}]}",
                "upgrades: {enabled: true, steps: [{rows: 4, levels: 1.2}]}",
                "upgrades: {enabled: true, steps: [{rows: 4, items: 'IRON_INGOT:1'}]}",
                "upgrades: {enabled: true, steps: [{rows: 4, items: [':']}]}",
                "upgrades: {enabled: true, steps: [{rows: 4, items: ['IRON_INGOT:2147483647', IRON_INGOT]}]}",
                "upgrades: {enabled: true, steps: [{rows: 3}]}",
                "upgrades: {enabled: true, steps: [{rows: 5}, {rows: 4}]}",
                "upgrades: {enabled: true, steps: [{rows: 7}]}",
                "upgrades: {enabled: true, steps: [{rows: 4, items: [\"NOPE:1\"]}]}",
                "upgrades: {enabled: true, steps: [{rows: 4, items: [\"IRON_INGOT:x\"]}]}",
        }) {
            PluginConfig p = PluginConfig.parse(yaml(bad), ITEMS);
            assertFalse(p.upgrades().enabled(), bad);
            assertEquals(1, p.warnings().size(), bad);
        }
    }
}
