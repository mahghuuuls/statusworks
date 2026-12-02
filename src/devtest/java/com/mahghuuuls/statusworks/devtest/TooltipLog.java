package com.mahghuuuls.statusworks.devtest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.List;

/**
 * Logs the lines of every tooltip drawn without an item in the player's inventory screens, which is how the
 * Statusworks HUD entries draw theirs. Formatting codes are shown as {@code &} so a reader
 * sees each line's color. A tooltip is logged when its lines change, and again after 40 client ticks without one.
 */
final class TooltipLog {

    private static final int QUIET_TICKS = 40;

    private String last = "";
    private int quiet;

    @SubscribeEvent
    public void onTooltip(RenderTooltipEvent.Pre event) {
        if (!event.getStack().isEmpty()) {
            return;
        }
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (!(screen instanceof GuiInventory) && !(screen instanceof GuiContainerCreative)) {
            return;
        }
        List<String> lines = event.getLines();
        StringBuilder all = new StringBuilder();
        for (String line : lines) {
            all.append(line).append('\n');
        }
        quiet = 0;
        if (all.toString().equals(last)) {
            return;
        }
        last = all.toString();
        DevTestMod.LOGGER.info("[stw-devtest] tooltip lines={} at {},{}", lines.size(), event.getX(), event.getY());
        for (int i = 0; i < lines.size(); i++) {
            DevTestMod.LOGGER.info("[stw-devtest] tooltip line={}/{} text={}", i + 1, lines.size(),
                    lines.get(i).replace('§', '&'));
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ++quiet > QUIET_TICKS) {
            last = "";
            PotionDetailProbe.forgetLastCall();
        }
    }
}
