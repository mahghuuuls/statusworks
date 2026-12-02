package com.mahghuuuls.statusworks.devtest;

import net.minecraft.potion.Potion;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * A test potion effect with a title but no description key of any kind, so its HUD tooltip shows what an effect
 * without a description looks like.
 */
final class KeylessPotion extends Potion {

    private KeylessPotion() {
        super(false, 0x8899AA);
        setPotionName("effect.statusworks_devtest.keyless");
        setRegistryName("statusworks_devtest", "keyless");
    }

    /** Registers the potion when Forge asks for potions. */
    static final class Registrar {
        @SubscribeEvent
        public void register(RegistryEvent.Register<Potion> event) {
            event.getRegistry().register(new KeylessPotion());
        }
    }
}
