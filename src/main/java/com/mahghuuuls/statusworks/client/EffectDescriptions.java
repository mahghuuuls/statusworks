package com.mahghuuuls.statusworks.client;

import javax.annotation.Nullable;

/**
 * Which language key gives a potion effect's description in the Statusworks tooltip: first the Statusworks key of the
 * potion's registry name, so a resource pack can change only this tooltip; else the shared key
 * {@code description.<potion name>} that Potion Descriptions and resource packs use; else Statusworks' built-in text.
 * Statusworks' own language file defines only the built-in key, so another mod's or a resource pack's text for the
 * first two keys always comes first, whatever order the game reads the language files in. The first key the table
 * holds decides, and an empty text there means no description, so a resource pack can hide one. Plain Java, so the
 * rule is tested without the game; {@link PotionDetails} asks the game's language table.
 */
final class EffectDescriptions {

    /** The game's language table, as far as this rule needs it. */
    interface Table {
        boolean has(String key);

        /** The text of a key the table holds. */
        String text(String key);
    }

    private EffectDescriptions() {
    }

    /** For {@code minecraft:speed}, {@code statusworks.description.minecraft.speed}. */
    static String statusworksKey(String registryName) {
        return "statusworks.description." + registryName.replace(':', '.');
    }

    /** For a potion that reports the name {@code effect.moveSpeed}, {@code description.effect.moveSpeed}. */
    static String sharedKey(String potionName) {
        return "description." + potionName;
    }

    /** For {@code minecraft:speed}, {@code statusworks.builtin_description.minecraft.speed}. */
    static String builtInKey(String registryName) {
        return "statusworks.builtin_description." + registryName.replace(':', '.');
    }

    /** The description text, or null when the setting is off, the table holds none of the keys, or the text is empty. */
    @Nullable
    static String text(boolean enabled, String registryName, String potionName, Table table) {
        if (!enabled) {
            return null;
        }
        for (String key : new String[] {statusworksKey(registryName), sharedKey(potionName), builtInKey(registryName)}) {
            if (table.has(key)) {
                String text = table.text(key);
                return text == null || text.isEmpty() ? null : text;
            }
        }
        return null;
    }
}
