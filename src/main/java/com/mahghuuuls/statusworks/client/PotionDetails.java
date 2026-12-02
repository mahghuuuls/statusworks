package com.mahghuuuls.statusworks.client;

import com.mahghuuuls.statusworks.api.client.PotionDetailProvider;
import com.mahghuuuls.statusworks.api.client.StatusworksClient;
import net.minecraft.client.resources.I18n;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * The detail lines of a potion entry's tooltip: the effect description from the language table
 * ({@link EffectDescriptions}), then what the registered {@link PotionDetailProvider}s leave, colored by
 * {@link DetailLines}. {@link DetailView} places them where a description goes.
 */
final class PotionDetails {

    /** The game's language table on the client. */
    private static final EffectDescriptions.Table LANGUAGE = new EffectDescriptions.Table() {
        @Override
        public boolean has(String key) {
            return I18n.hasKey(key);
        }

        @Override
        public String text(String key) {
            return I18n.format(key);
        }
    };

    private static final DetailLines.Call<PotionDetailProvider, PotionEffect> CALL =
            new DetailLines.Call<PotionDetailProvider, PotionEffect>() {
                @Override
                public void call(PotionDetailProvider provider, PotionEffect effect, List<String> lines) {
                    provider.addLines(effect, lines);
                }
            };

    private final ClientSettings settings;
    private final DetailLines runner;

    PotionDetails(ClientSettings settings, final Logger logger) {
        this.settings = settings;
        this.runner = new DetailLines(new DetailLines.Report() {
            @Override
            public void firstFailure(Object provider, Throwable error) {
                logger.error("Statusworks: potion detail provider {} failed; it is switched off after "
                        + DetailLines.SWITCH_OFF_AFTER + " failures in a row", provider.getClass().getName(), error);
            }

            @Override
            public void switchedOff(Object provider) {
                logger.warn("Statusworks: potion detail provider {} failed " + DetailLines.SWITCH_OFF_AFTER
                        + " times in a row and is switched off until restart", provider.getClass().getName());
            }
        });
    }

    List<String> lines(PotionEffect effect) {
        List<String> start = new ArrayList<>();
        Potion potion = effect.getPotion();
        ResourceLocation id = potion.getRegistryName();
        if (id != null) {
            String description = EffectDescriptions.text(settings.potionDescriptions, id.toString(),
                    potion.getName(), LANGUAGE);
            if (description != null) {
                start.add(description);
            }
        }
        return runner.run(effect, start, StatusworksClient.potionDetailProviders(), CALL);
    }
}
