package com.mahghuuuls.statusworks.api.client;

import net.minecraft.potion.PotionEffect;

import java.util.List;

/**
 * Adds detail lines to the Statusworks HUD tooltip of one of the player's own active potion effects: the tooltip the
 * player sees when pointing at a potion entry with the inventory open. Use it to show values your mod computes for
 * the effect, such as a damage reduction that depends on its level. Register it with
 * {@link StatusworksClient#registerPotionDetailProvider(PotionDetailProvider)}.
 *
 * <p>Statusworks calls it on the client thread every frame the player points at a potion entry, so keep it quick
 * and only read the game. Providers run in the order they were registered, each on the list the previous one left.
 * The list may already hold the effect description (from the language table) and earlier providers' lines; a
 * provider may add lines, change them or remove them. The lines are drawn after the effect's name (and its
 * "Harmful" line) and before its remaining time.</p>
 *
 * <p>A line that starts with a formatting code (the section sign and one of {@code 0-9}, {@code a-f}, {@code k-o} or
 * {@code r}, for example a color) is drawn as written; any other line is drawn gray, like Statusworks descriptions. A provider that throws loses the changes
 * of that call, its first error is logged, and after 10 failures in a row it is switched off until the game
 * restarts; the tooltip is still drawn.</p>
 *
 * @since 1.5.0
 */
@FunctionalInterface
public interface PotionDetailProvider {

    /**
     * Adds, changes or removes detail lines for this effect.
     *
     * @param effect the active effect: {@code effect.getPotion()} and {@code effect.getAmplifier()} give the potion and
     *               its level (0 for level I)
     * @param lines  the detail lines so far, in drawing order; change this list
     */
    void addLines(PotionEffect effect, List<String> lines);
}
