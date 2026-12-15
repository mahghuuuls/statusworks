package com.mahghuuuls.statusworks.devtest;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelPipeline;
import net.minecraft.network.play.server.SPacketCustomPayload;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Counts the own-entry messages of Statusworks that reach this client from a dedicated server, before Forge reads
 * them. A card reads the count around a wait to see that a running timer sends nothing by itself.
 */
final class OwnMessageCount extends ChannelInboundHandlerAdapter {

    /** The first byte of the player's own entries on the Statusworks channel. */
    private static final int OWN_ENTRIES = 1;
    static final AtomicInteger COUNT = new AtomicInteger();

    static void attach(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        ChannelPipeline pipeline = event.getManager().channel().pipeline();
        String before = pipeline.get("fml:packet_handler") == null ? "packet_handler" : "fml:packet_handler";
        pipeline.addBefore(before, "stwtest_count", new OwnMessageCount());
        DevTestMod.LOGGER.info("[stw-devtest] own message count attached before {}", before);
    }

    @Override
    public void channelRead(ChannelHandlerContext context, Object message) throws Exception {
        if (message instanceof SPacketCustomPayload) {
            SPacketCustomPayload payload = (SPacketCustomPayload) message;
            if ("statusworks".equals(payload.getChannelName())
                    && payload.getBufferData().getByte(payload.getBufferData().readerIndex()) == OWN_ENTRIES) {
                COUNT.incrementAndGet();
            }
        }
        super.channelRead(context, message);
    }
}
