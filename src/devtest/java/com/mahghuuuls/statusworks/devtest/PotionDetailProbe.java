package com.mahghuuuls.statusworks.devtest;

import com.mahghuuuls.statusworks.api.client.StatusworksClient;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test potion detail providers (1.5.0), registered from common code on both sides, in this order: one logs the effect
 * and level it is given each time they change, with the number of lines it receives, so a logged tooltip can be tied to
 * its entry; one adds two Fire Resistance lines whose text names the level (the first blue, the second without a
 * code); one throws while switched on by {@code /stwdev potiondetail throw on|off} and logs each call it throws in,
 * numbered from the first failure in a row; one removes the first line of Water Breathing, its description. The order
 * matters: the logger runs first, so it sees the description before the remover takes it out.
 *
 * <p>With this test addon loaded, Water Breathing never shows its description.
 */
final class PotionDetailProbe {

    /** Read on the client thread; set by the command, which in single player runs in the same game. */
    private static volatile boolean throwing;

    /** The failures in a row of the throwing provider; a normal return starts the count again. */
    private static final AtomicInteger THROWN = new AtomicInteger();

    /** The last effect and level logged; client thread only. */
    private static String lastCall = "";

    private PotionDetailProbe() {
    }

    static void register(String side) {
        StatusworksClient.registerPotionDetailProvider(PotionDetailProbe::logCall);
        StatusworksClient.registerPotionDetailProvider(PotionDetailProbe::fireLines);
        StatusworksClient.registerPotionDetailProvider(PotionDetailProbe::maybeThrow);
        StatusworksClient.registerPotionDetailProvider(PotionDetailProbe::removeWaterBreathingDescription);
        DevTestMod.LOGGER.info("[stw-devtest] potion detail providers registered side={} count={}", side,
                StatusworksClient.potionDetailProviders().size());
    }

    static void setThrowing(boolean on) {
        throwing = on;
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
            DevTestMod.LOGGER.info("[stw-devtest] throwing provider call n={}", THROWN.incrementAndGet());
            throw new IllegalStateException("devtest throwing potion detail provider");
        }
        THROWN.set(0);
    }

    private static void removeWaterBreathingDescription(PotionEffect effect, List<String> lines) {
        if (effect.getPotion() == MobEffects.WATER_BREATHING && !lines.isEmpty()) {
            lines.remove(0);
        }
    }
}
