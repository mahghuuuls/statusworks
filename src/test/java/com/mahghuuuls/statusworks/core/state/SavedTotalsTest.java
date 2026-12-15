package com.mahghuuuls.statusworks.core.state;

import com.mahghuuuls.statusworks.api.definition.CooldownDefinition;
import com.mahghuuuls.statusworks.api.definition.ExpirationMode;
import com.mahghuuuls.statusworks.api.definition.PoolDefinition;
import com.mahghuuuls.statusworks.api.definition.StatusDefinition;
import com.mahghuuuls.statusworks.core.definition.DefinitionRegistry;
import com.mahghuuuls.statusworks.core.rule.CooldownRules;
import com.mahghuuuls.statusworks.core.rule.PoolMath;
import com.mahghuuuls.statusworks.core.rule.StatusRules;
import com.mahghuuuls.statusworks.core.rule.TimerTotals;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Timer totals in the entity save format, with and without the field. */
class SavedTotalsTest {

    private final StatusDefinition shared = StatusDefinition.builder("t:shared").build();
    private final StatusDefinition independent = StatusDefinition.builder("t:independent")
            .expiration(ExpirationMode.INDEPENDENT).build();
    private final PoolDefinition pool = PoolDefinition.builder("t:pool").capacity(10).lifetime(400).build();
    private final CooldownDefinition dash = CooldownDefinition.builder("t:dash").build();
    private final EntityStateCodec codec;

    SavedTotalsTest() {
        DefinitionRegistry r = new DefinitionRegistry();
        r.registerStatus(shared, "test");
        r.registerStatus(independent, "test");
        r.registerPool(pool, "test");
        r.registerCooldown(dash, "test");
        r.freeze();
        codec = new EntityStateCodec(r, (id, why) -> {
            throw new AssertionError(id + ": " + why);
        });
    }

    /** Every timer runs for 400 ticks and has 100 left. */
    private NBTTagCompound saved() {
        EntityState state = new EntityState();
        StatusRules.apply(shared, state.statusOrCreate("t:shared", 0), StatusRules.NO_SOURCE, 1, 400);
        StatusRules.apply(independent, state.statusOrCreate("t:independent", 1), StatusRules.NO_SOURCE, 1, 400);
        state.putPool("t:pool", 0, PoolMath.create(pool));
        state.putCooldown("t:dash", 0, CooldownRules.start(400));
        for (int i = 0; i < 300; i++) {
            StatusRules.tick(shared, state.status("t:shared"));
            StatusRules.tick(independent, state.status("t:independent"));
            PoolMath.advance(pool, state.pool("t:pool"), 1);
            CooldownRules.tick(state.cooldown("t:dash"));
        }
        return codec.write(state);
    }

    private static NBTTagCompound first(NBTTagCompound root, String list) {
        return root.getTagList(list, 10).getCompoundTagAt(0);
    }

    private static NBTTagCompound group(NBTTagCompound root, int status) {
        return root.getTagList("statuses", 10).getCompoundTagAt(status).getTagList("groups", 10).getCompoundTagAt(0);
    }

    private void check(NBTTagCompound nbt, int total) {
        EntityState back = new EntityState();
        codec.read(back, nbt);
        assertEquals(100, StatusRules.remaining(shared, back.status("t:shared"), null));
        assertEquals(total, StatusRules.timerTotal(shared, back.status("t:shared")));
        assertEquals(100, StatusRules.remaining(independent, back.status("t:independent"), null));
        assertEquals(TimerTotals.UNKNOWN, StatusRules.timerTotal(independent, back.status("t:independent")));
        assertEquals(100, PoolMath.remainingLifetime(back.pool("t:pool")));
        assertEquals(total, back.pool("t:pool").lifetimeTotal());
        assertEquals(100, CooldownRules.remaining(back.cooldown("t:dash")));
        assertEquals(total, back.cooldown("t:dash").timerTotal());
    }

    @Test
    void totalsSurviveASaveWithoutANewFormatVersion() {
        NBTTagCompound nbt = saved();
        assertEquals(4, nbt.getInteger("v"), "1.5.0 refuses a newer version, so it must stay");
        assertEquals(400, first(nbt, "cooldowns").getInteger("total"));
        assertFalse(group(nbt, 1).hasKey("total"), "an unknown total is not written");
        check(nbt, 400);
    }

    @Test
    void dataFromBeforeTheFieldKeepsItsTimesWithUnknownTotals() {
        NBTTagCompound nbt = saved();
        group(nbt, 0).removeTag("total");
        first(nbt, "pools").removeTag("ltotal");
        first(nbt, "cooldowns").removeTag("total");
        check(nbt, TimerTotals.UNKNOWN);
        EntityState back = new EntityState();
        codec.read(back, nbt);
        assertFalse(first(codec.write(back), "cooldowns").hasKey("total"));
    }
}
