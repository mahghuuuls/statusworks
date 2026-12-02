package com.mahghuuuls.statusworks.devtest;

import com.mahghuuuls.statusworks.api.client.StatusworksClient;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;

import java.util.List;

/**
 * Test potion detail providers (1.5.0), registered from common code on both sides: one adds two Fire Resistance lines
 * whose text names the level (the first blue, the second without a code), one throws while switched on by
 * {@code /stwdev potiondetail throw on|off}, and one logs the effect and level it is given each time they change, so
 * a logged tooltip can be tied to its entry.
 */
final class PotionDetailProbe {

    /** Read on the client thread; set by the command, which in single player runs in the same game. */
    static volatile boolean throwing;

    /** The last effect and level logged; client thread only. */
    private static String lastCall = "";

    private PotionDetailProbe() {
    }

    static void register(String side) {
        StatusworksClient.registerPotionDetailProvider(PotionDetailProbe::logCall);
        StatusworksClient.registerPotionDetailProvider(PotionDetailProbe::fireLines);
        StatusworksClient.registerPotionDetailProvider(PotionDetailProbe::maybeThrow);
        DevTestMod.LOGGER.info("[stw-devtest] potion detail providers registered side={} count={}", side,
                StatusworksClient.potionDetailProviders().size());
    }

    /** Called by the tooltip log after a quiet time, so the same entry pointed at again is logged again. */
    static void forgetLastCall() {
        lastCall = "";
    }

    private static void logCall(PotionEffect effect, List<String> lines) {
        String call = effect.getPotion().getRegistryName() + " amplifier=" + effect.getAmplifier();
        if (!call.equals(lastCall)) {
            lastCall = call;
            DevTestMod.LOGGER.info("[stw-devtest] potion detail call effect={} lines={}", call, lines.size());
        }
    }

    private static void fireLines(PotionEffect effect, List<String> lines) {
        if (effect.getPotion() != MobEffects.FIRE_RESISTANCE) {
            return;
        }
        int level = effect.getAmplifier() + 1;
        lines.add("§9" + (level * 20) + "% Fire Damage Resistance (test, level " + level + ")");
        lines.add("Lava test line, level " + level);
    }

    private static void maybeThrow(PotionEffect effect, List<String> lines) {
        if (throwing) {
            lines.add("must not show");
            throw new IllegalStateException("devtest throwing potion detail provider");
        }
    }
}
