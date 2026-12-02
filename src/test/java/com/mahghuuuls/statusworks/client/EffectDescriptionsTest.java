package com.mahghuuuls.statusworks.client;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectDescriptionsTest {

    /** A fake language table; like the game's, it answers a key it does not hold with the key itself. */
    private static final class Table implements EffectDescriptions.Table {
        final Map<String, String> entries = new HashMap<>();

        Table with(String key, String text) {
            entries.put(key, text);
            return this;
        }

        @Override
        public boolean has(String key) {
            return entries.containsKey(key);
        }

        @Override
        public String text(String key) {
            return entries.containsKey(key) ? entries.get(key) : key;
        }
    }

    @Test
    void theKeyForms() {
        assertEquals("statusworks.description.minecraft.speed", EffectDescriptions.statusworksKey("minecraft:speed"));
        assertEquals("statusworks.description.somemod.fire_ward",
                EffectDescriptions.statusworksKey("somemod:fire_ward"));
        assertEquals("description.effect.moveSpeed", EffectDescriptions.sharedKey("effect.moveSpeed"));
        assertEquals("statusworks.builtin_description.minecraft.speed",
                EffectDescriptions.builtInKey("minecraft:speed"));
    }

    @Test
    void theStatusworksKeyComesFirst() {
        Table table = new Table().with("statusworks.description.minecraft.speed", "own")
                .with("description.effect.moveSpeed", "shared")
                .with("statusworks.builtin_description.minecraft.speed", "built-in");
        assertEquals("own", EffectDescriptions.text(true, "minecraft:speed", "effect.moveSpeed", table));
    }

    @Test
    void theSharedKeyIsUsedWithoutTheStatusworksKey() {
        Table table = new Table().with("description.effect.moveSpeed", "shared")
                .with("statusworks.builtin_description.minecraft.speed", "built-in");
        assertEquals("shared", EffectDescriptions.text(true, "minecraft:speed", "effect.moveSpeed", table));
    }

    @Test
    void theBuiltInKeyIsUsedLast() {
        Table table = new Table().with("statusworks.builtin_description.minecraft.speed", "built-in");
        assertEquals("built-in", EffectDescriptions.text(true, "minecraft:speed", "effect.moveSpeed", table));
    }

    @Test
    void noKeyGivesNoDescription() {
        assertNull(EffectDescriptions.text(true, "somemod:thing", "effect.thing", new Table()));
    }

    @Test
    void theSettingOffGivesNoDescription() {
        Table table = new Table().with("statusworks.description.minecraft.speed", "own")
                .with("description.effect.moveSpeed", "shared");
        assertNull(EffectDescriptions.text(false, "minecraft:speed", "effect.moveSpeed", table));
    }

    @Test
    void anEmptyTextInTheFirstHeldKeyGivesNoDescription() {
        // A resource pack can hide the description in the Statusworks tooltip only.
        Table own = new Table().with("statusworks.description.minecraft.speed", "")
                .with("description.effect.moveSpeed", "shared")
                .with("statusworks.builtin_description.minecraft.speed", "built-in");
        assertNull(EffectDescriptions.text(true, "minecraft:speed", "effect.moveSpeed", own));
        Table shared = new Table().with("description.effect.moveSpeed", "")
                .with("statusworks.builtin_description.minecraft.speed", "built-in");
        assertNull(EffectDescriptions.text(true, "minecraft:speed", "effect.moveSpeed", shared));
    }

    @Test
    void theBuiltInTextsCoverEveryVanillaEffectOnTheBuiltInKeyOnly() throws Exception {
        String[] names = {"speed", "slowness", "haste", "mining_fatigue", "strength", "instant_health",
                "instant_damage", "jump_boost", "nausea", "regeneration", "resistance", "fire_resistance",
                "water_breathing", "invisibility", "blindness", "night_vision", "hunger", "weakness", "poison",
                "wither", "health_boost", "absorption", "saturation", "glowing", "levitation", "luck", "unluck"};
        assertEquals(27, names.length);
        Map<String, String> lang = new HashMap<>();
        try (InputStream in = getClass().getResourceAsStream("/assets/statusworks/lang/en_us.lang")) {
            assertNotNull(in, "en_us.lang on the classpath");
            Scanner scanner = new Scanner(in, StandardCharsets.UTF_8.name());
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine();
                int eq = line.indexOf('=');
                if (!line.startsWith("#") && eq > 0) {
                    lang.put(line.substring(0, eq), line.substring(eq + 1));
                    // Another mod's or a resource pack's text must never lose to Statusworks' language file.
                    assertFalse(line.startsWith("description."), "no shared key: " + line);
                    assertFalse(line.startsWith("statusworks.description."), "no Statusworks key: " + line);
                }
            }
        }
        for (String name : names) {
            String text = lang.get(EffectDescriptions.builtInKey("minecraft:" + name));
            assertNotNull(text, "a built-in description for minecraft:" + name);
            assertFalse(text.isEmpty(), "effect." + name);
            assertFalse(text.contains("%"), "no format sign in effect." + name);
            assertTrue(text.chars().allMatch(c -> c < 128), "ASCII only in effect." + name);
        }
    }
}
