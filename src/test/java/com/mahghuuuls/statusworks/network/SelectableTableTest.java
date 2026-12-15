package com.mahghuuuls.statusworks.network;

import com.mahghuuuls.statusworks.api.definition.CooldownDefinition;
import com.mahghuuuls.statusworks.api.definition.MarkDefinition;
import com.mahghuuuls.statusworks.api.definition.Ownership;
import com.mahghuuuls.statusworks.api.definition.Particles;
import com.mahghuuuls.statusworks.api.definition.PoolDefinition;
import com.mahghuuuls.statusworks.api.definition.Presentation;
import com.mahghuuuls.statusworks.api.definition.StatusDefinition;
import com.mahghuuuls.statusworks.core.definition.DefinitionRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a client is told about a definition's mark sides and source split, after the wire. */
class SelectableTableTest {

    private static Presentation sides(boolean source, boolean target) {
        return Presentation.builder().markHud(source, target)
                .particles(Particles.builder("mobSpell").perSecond(1).build()).build();
    }

    @Test
    void eachFlagArrivesOnItsOwnAndAHiddenDefinitionNotAtAll() {
        DefinitionRegistry r = new DefinitionRegistry();
        Presentation hidden = Presentation.builder().hidden().build();
        r.registerStatus(StatusDefinition.builder("t:plain").build(), "test");
        r.registerStatus(StatusDefinition.builder("t:split").ownership(Ownership.PER_SOURCE).limit(3).build(), "test");
        r.registerStatus(StatusDefinition.builder("t:hidden").presentation(hidden).build(), "test");
        r.registerPool(PoolDefinition.builder("t:pool").capacity(10).build(), "test");
        r.registerPool(PoolDefinition.builder("t:hidden").capacity(10).presentation(hidden).build(), "test");
        r.registerMark(MarkDefinition.builder("t:source").presentation(sides(true, false)).build(), "test");
        r.registerMark(MarkDefinition.builder("t:target").presentation(sides(false, true)).build(), "test");
        r.registerMark(MarkDefinition.builder("t:both").presentation(sides(true, true)).build(), "test");
        r.registerMark(MarkDefinition.builder("t:particles").presentation(sides(false, false)).build(), "test");
        r.registerMark(MarkDefinition.builder("t:hidden").presentation(hidden).build(), "test");
        r.registerCooldown(CooldownDefinition.builder("t:cooldown").build(), "test");
        r.registerCooldown(CooldownDefinition.builder("t:hidden").presentation(hidden).build(), "test");
        assertTrue(r.freeze().isEmpty());
        List<String> got = new ArrayList<>();
        for (HudDefinition row : PresentationTable.build(r).rows()) {
            ByteBuf buf = Unpooled.buffer();
            row.write(buf);
            HudDefinition back = HudDefinition.read(buf);
            assertEquals(0, buf.readableBytes(), row.id);
            got.add(back.id + (back.markOnSource ? " source" : "") + (back.markOnTarget ? " target" : "")
                    + (back.perSource ? " split" + back.limit : ""));
        }
        assertEquals(Arrays.asList("t:plain", "t:split split3", "t:pool", "t:source source", "t:target target",
                "t:both source target", "t:particles", "t:cooldown"), got);
    }
}
