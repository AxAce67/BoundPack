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
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginConfigTest {

    private static final Predicate<String> ITEMS = Set.of("CHEST", "DIAMOND", "ENDER_CHEST", "SHULKER_BOX",
            "RED_SHULKER_BOX", "BUNDLE", "LEATHER", "STRING")::contains;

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
        }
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
}
