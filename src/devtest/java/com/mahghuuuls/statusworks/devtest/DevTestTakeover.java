package com.mahghuuuls.statusworks.devtest;

import com.mahghuuuls.statusworks.api.client.EntryDefinition;
import com.mahghuuuls.statusworks.api.client.EntryRef;
import com.mahghuuuls.statusworks.api.client.PlayerEntries;
import com.mahghuuuls.statusworks.api.client.PlayerEntry;
import com.mahghuuuls.statusworks.api.client.StatusworksClient;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.CRC32;

/**
 * Stands in for another HUD mod that uses the player entries API. It does nothing until it gets an order as chat text
 * that starts with {@code stwhud}, so {@code /tellraw} drives it from any server, also a dedicated one:
 *
 * <ul>
 *   <li>{@code stwhud take pool/phud mark/mone}: take these over every frame and list them at the top left</li>
 *   <li>{@code stwhud second pool/phud}: a second mod asks after the first one, in the same frame</li>
 *   <li>{@code stwhud watch pool/phud mark/nope}: log the answer and the values of these whenever they change</li>
 *   <li>{@code stwhud fail before}: throw before asking, each frame; {@code fail draw}: take and then draw nothing</li>
 *   <li>{@code stwhud probe}: until the next client tick, ask at every other moment too, log what each one got, and
 *   say whether the pixels of the native HUD's corner changed between the first and the last drawing moment;
 *   {@code probe cancel} also cancels the overlay after asking, as a HUD mod that replaces it does</li>
 *   <li>{@code stwhud list}: log every definition the player may select</li>
 *   <li>{@code stwhud messages}: log how many own-entry messages came since the last such order</li>
 *   <li>{@code stwhud stop}: back to doing nothing; {@code stop leave}: the same at the next disconnect</li>
 * </ul>
 *
 * An id without a namespace is one of this test addon.
 */
final class DevTestTakeover {

    private static final String ORDER = "stwhud ";
    private static final String FIRST = "stwtest_first";
    private static final String SECOND = "stwtest_second";

    private final Set<EntryRef> selected = new LinkedHashSet<>();
    private final Set<EntryRef> second = new LinkedHashSet<>();
    private final Set<EntryRef> watched = new LinkedHashSet<>();
    private boolean failBefore;
    private boolean failDraw;
    private boolean stopAtLeave;
    /** Whether the probe asks at every moment now, whether a frame of it is complete, and whether it cancels. */
    private boolean probe;
    private boolean probedFrame;
    private boolean probeCancels;
    private long cornerBefore;
    private long frame;
    private List<PlayerEntry> granted = Collections.emptyList();
    private String lastGrant = "";
    private String lastWatch = "";
    private int failures;

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        String text = event.getMessage().getUnformattedText();
        if (!text.startsWith(ORDER)) {
            return;
        }
        event.setCanceled(true);
        String[] words = text.substring(ORDER.length()).trim().split(" ");
        DevTestMod.LOGGER.info("[stw-devtest] hud order frame={} {}", frame, String.join(" ", words));
        switch (words[0]) {
            case "take":
                read(words, selected);
                break;
            case "second":
                read(words, second);
                break;
            case "watch":
                read(words, watched);
                lastWatch = "";
                break;
            case "fail":
                failBefore = words.length > 1 && "before".equals(words[1]);
                failDraw = words.length > 1 && "draw".equals(words[1]);
                failures = 0;
                break;
            case "probe":
                probe = true;
                probedFrame = false;
                probeCancels = words.length > 1 && "cancel".equals(words[1]);
                break;
            case "list":
                list();
                break;
            case "messages":
                DevTestMod.LOGGER.info("[stw-devtest] hud own-entry messages since the last count={}",
                        OwnMessageCount.COUNT.getAndSet(0));
                break;
            case "stop":
                stopAtLeave = words.length > 1 && "leave".equals(words[1]);
                if (!stopAtLeave) {
                    stop();
                }
                break;
            default:
                DevTestMod.LOGGER.warn("[stw-devtest] hud order not known: {}", words[0]);
        }
    }

    private void stop() {
        selected.clear();
        second.clear();
        watched.clear();
        failBefore = false;
        failDraw = false;
    }

    @SubscribeEvent
    public void onConnect(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        OwnMessageCount.attach(event);
    }

    /** On the network thread, so the stop itself waits for the client thread. */
    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            DevTestMod.LOGGER.info("[stw-devtest] hud disconnect frame={} stop={}", frame, stopAtLeave);
            if (stopAtLeave) {
                stop();
                stopAtLeave = false;
            }
        });
    }

    private static void read(String[] words, Set<EntryRef> into) {
        into.clear();
        for (int i = 1; i < words.length; i++) {
            int slash = words[i].indexOf('/');
            String id = words[i].substring(slash + 1);
            into.add(EntryRef.of(words[i].substring(0, Math.max(0, slash)),
                    id.indexOf(':') < 0 ? DevTestMod.id(id) : id));
        }
    }

    private static void list() {
        for (EntryDefinition d : StatusworksClient.playerEntries().definitions()) {
            DevTestMod.LOGGER.info("[stw-devtest] hud list {} name={} key={} icon={}/{} texture={} harmful={}/{}"
                            + " hiddenByPlayer={} show={}/{}/{}", d.ref(), d.name(), d.nameIsKey(), d.iconItem(),
                    d.iconMeta(), d.iconTexture(), d.harmful(), d.harmfulOnTarget(), d.hiddenByPlayer(),
                    d.showCount(), d.showAmount(), d.showTime());
        }
    }

    /** Where Just Some Bars asks. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onOverlayPre(RenderGameOverlayEvent.Pre event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        frame++;
        granted = Collections.emptyList();
        PlayerEntries entries = StatusworksClient.playerEntries();
        watch(entries);
        String log = "";
        try {
            if (failBefore) {
                throw new IllegalStateException("devtest: this HUD mod fails before it asks");
            }
            if (!selected.isEmpty()) {
                granted = entries.takeOver(FIRST, selected);
                log = "first=" + names(granted);
            }
            if (!second.isEmpty()) {
                log += " second=" + names(entries.takeOver(SECOND, second));
            }
        } catch (RuntimeException e) {
            if (failures++ == 0) {
                DevTestMod.LOGGER.info("[stw-devtest] hud failure frame={} {}", frame, e.getMessage());
            }
            log = "failed";
        }
        if (!log.equals(lastGrant)) {
            lastGrant = log;
            DevTestMod.LOGGER.info("[stw-devtest] hud grant frame={} {}", frame, log.isEmpty() ? "none" : log);
        }
        if (probe) {
            probe("pre-lowest");
            if (probeCancels) {
                event.setCanceled(true);
            }
        }
    }

    /** Before the Statusworks HUD draws, in the same frame. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onOverlayPostFirst(RenderGameOverlayEvent.Post event) {
        if (event.getType() == RenderGameOverlayEvent.ElementType.ALL && probe) {
            probe("post-highest");
            cornerBefore = corner();
        }
    }

    /** Where Just Some Bars draws: after the Statusworks HUD. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onOverlayPost(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        if (probe) {
            DevTestMod.LOGGER.info("[stw-devtest] hud probe frame={} native HUD corner drawn between={}", frame,
                    corner() != cornerBefore);
            probe("post-lowest");
        }
        if (failDraw) {
            return;
        }
        int y = 60;
        for (PlayerEntry e : granted) {
            Minecraft.getMinecraft().fontRenderer.drawStringWithShadow("[other HUD] " + values(e), 4, y, 0xFFFF55);
            y += 10;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (probe && event.phase == TickEvent.Phase.END) {
            probe("render-end");
            probedFrame = true;
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (probe && event.phase == TickEvent.Phase.END) {
            probe("client-tick");
            probe = !probedFrame;
        }
    }

    /** A checksum of the screen's top right corner, where the native HUD is by default. */
    private static long corner() {
        int width = 300;
        int height = 60;
        ByteBuffer pixels = BufferUtils.createByteBuffer(width * height * 4);
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glReadPixels(mc.displayWidth - width, mc.displayHeight - height, width, height, GL11.GL_RGBA,
                GL11.GL_UNSIGNED_BYTE, pixels);
        byte[] bytes = new byte[pixels.remaining()];
        pixels.get(bytes);
        CRC32 sum = new CRC32();
        sum.update(bytes, 0, bytes.length);
        return sum.getValue();
    }

    private void probe(String moment) {
        DevTestMod.LOGGER.info("[stw-devtest] hud probe frame={} {} got={}", frame, moment,
                names(StatusworksClient.playerEntries().takeOver(FIRST, selected)));
    }

    /** Logs each watched definition's answer and values when they change; a running countdown is not a change. */
    private void watch(PlayerEntries entries) {
        if (watched.isEmpty()) {
            return;
        }
        StringBuilder now = new StringBuilder();
        StringBuilder full = new StringBuilder();
        for (EntryRef ref : watched) {
            now.append(ref).append('=').append(entries.state(ref));
            full.append(ref).append('=').append(entries.state(ref));
            for (PlayerEntry e : entries.entries(ref)) {
                now.append(fixed(e));
                full.append('{').append(values(e)).append('}');
            }
            now.append("; ");
            full.append("; ");
        }
        if (!now.toString().equals(lastWatch)) {
            lastWatch = now.toString();
            DevTestMod.LOGGER.info("[stw-devtest] hud watch frame={} ready={} {}", frame, entries.isReady(), full);
        }
    }

    private static List<String> names(List<PlayerEntry> entries) {
        List<String> out = new ArrayList<>();
        for (PlayerEntry e : entries) {
            out.add(e.ref() + (e.otherName() == null ? "" : "@" + e.otherName()));
        }
        return out;
    }

    /** Everything but the countdown. */
    private static String fixed(PlayerEntry e) {
        return "{count=" + e.count() + "/" + e.maxCount() + "/" + e.maxCountPerSource() + " amount=" + e.amount() + "/"
                + e.capacity() + " total=" + e.total() + " paused=" + e.paused() + " timer=" + e.timerMeaning() + " role=" + e.markRole()
                + " other=" + e.otherName() + " harmful=" + e.harmful() + " handle=" + e.handle().hashCode() + "}";
    }

    private static String values(PlayerEntry e) {
        return e.ref() + " remaining=" + e.remaining() + " " + fixed(e);
    }
}
