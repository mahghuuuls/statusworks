package com.mahghuuuls.statusworks.client;

import com.mahghuuuls.statusworks.api.client.EntryDefinition;
import com.mahghuuuls.statusworks.api.client.EntryRef;
import com.mahghuuuls.statusworks.api.client.EntryState;
import com.mahghuuuls.statusworks.api.client.MarkRole;
import com.mahghuuuls.statusworks.api.client.PlayerEntry;
import com.mahghuuuls.statusworks.api.client.TimerMeaning;
import com.mahghuuuls.statusworks.api.definition.CooldownDefinition;
import com.mahghuuuls.statusworks.api.definition.ExpirationMode;
import com.mahghuuuls.statusworks.api.definition.MarkDefinition;
import com.mahghuuuls.statusworks.api.definition.PoolDefinition;
import com.mahghuuuls.statusworks.api.definition.StatusDefinition;
import com.mahghuuuls.statusworks.core.definition.DefinitionRegistry;
import com.mahghuuuls.statusworks.network.HudDefinition;
import com.mahghuuuls.statusworks.network.HudEntry;
import com.mahghuuuls.statusworks.network.PresentationTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientPlayerEntriesTest {

    private static final String ZOMBIE = "00000000-0000-0001-0000-000000000002";
    private static final String HUSK = "00000000-0000-0003-0000-000000000004";

    /** A client that received this table and these entries. */
    private static final class Fake implements ClientPlayerEntries.Source {
        boolean ready = true;
        final List<HudDefinition> rows = new ArrayList<>();
        final List<ClientStore.Shown> own = new ArrayList<>();
        final Set<String> hidden = new HashSet<>();

        @Override
        public boolean isReady() {
            return ready;
        }

        @Override
        public Collection<HudDefinition> rows() {
            return rows;
        }

        @Override
        public boolean hasEntry(HudDefinition row) {
            return own.stream().anyMatch(s -> s.row.index == row.index);
        }

        @Override
        public List<ClientStore.Shown> allOwn() {
            return own;
        }

        @Override
        public boolean hiddenByPlayer(String id) {
            return hidden.contains(id);
        }

        HudDefinition row(String id, byte kind, int limit, String timerMode, boolean onSource, boolean onTarget,
                          boolean perSource) {
            HudDefinition row = new HudDefinition(rows.size(), id, kind, "N " + id, false, null, false, "minecraft:bow",
                    3, null, true, false, true, 0, 0, limit, timerMode, null, -1, 0, false, false, true, onSource,
                    onTarget, perSource);
            rows.add(row);
            return row;
        }

        void has(HudDefinition row, String keyEnd, byte side, int count, double amount, double capacity, int remaining,
                 boolean active, String other) {
            own.add(new ClientStore.Shown(row, new HudEntry(row.index + "|" + keyEnd, row.index, side, count, amount,
                    capacity, remaining, remaining < 0 ? -1 : 900, active, other,
                    Collections.<HudEntry.Group>emptyList()), remaining,
                    Collections.<Integer>emptyList()));
        }
    }

    private final Fake client = new Fake();
    private final Takeovers takeovers = new Takeovers();
    private final ClientPlayerEntries entries = new ClientPlayerEntries(client, takeovers);

    private HudDefinition rage;
    private HudDefinition poison;
    private HudDefinition shield;
    private HudDefinition mana;
    private HudDefinition hunt;
    private HudDefinition glow;
    private HudDefinition dash;

    @BeforeEach
    void table() {
        rage = client.row("t:rage", HudDefinition.STATUS, 5, "shared", false, false, false);
        poison = client.row("t:poison", HudDefinition.STATUS, 3, "independent", false, false, true);
        shield = client.row("t:shield", HudDefinition.POOL, 1, "lifetime", false, false, false);
        mana = client.row("t:mana", HudDefinition.POOL, 1, "lifetime", false, false, false);
        hunt = client.row("t:hunt", HudDefinition.MARK, 1, "mark", true, true, false);
        // Only its particles are sent: it is on neither side's HUD.
        glow = client.row("t:glow", HudDefinition.MARK, 1, "mark", false, false, false);
        // The same id as the status.
        dash = client.row("t:rage", HudDefinition.COOLDOWN, 1, "cooldown", false, false, false);
    }

    private static EntryRef pool(String id) {
        return EntryRef.of(EntryRef.POOL, id);
    }

    private static List<String> refs(List<PlayerEntry> list) {
        List<String> out = new ArrayList<>();
        for (PlayerEntry e : list) {
            out.add(e.ref().toString());
        }
        return out;
    }

    private PlayerEntry only(EntryRef ref) {
        List<PlayerEntry> list = entries.entries(ref);
        assertEquals(1, list.size());
        return list.get(0);
    }

    @Test
    void theListHoldsEveryKindWithoutAnInstanceAndLeavesOutAMarkOnNoHud() {
        client.hidden.add("t:mana");
        List<String> names = new ArrayList<>();
        for (EntryDefinition d : entries.definitions()) {
            names.add(d.ref() + (d.hiddenByPlayer() ? " hidden" : ""));
        }
        assertEquals(Arrays.asList("status t:rage", "status t:poison", "pool t:shield", "pool t:mana hidden",
                "mark t:hunt", "cooldown t:rage"), names);
        EntryDefinition d = entries.definitions().get(0);
        assertEquals("N t:rage", d.name());
        assertEquals("minecraft:bow", d.iconItem());
        assertEquals(3, d.iconMeta());
        assertTrue(d.showCount());
        assertFalse(d.showAmount());
        // The target's value means something for a mark only.
        assertFalse(d.harmfulOnTarget());
        assertTrue(entries.definitions().get(4).harmfulOnTarget());
    }

    @Test
    void everyAnswerIsPendingUntilTheClientIsReady() {
        client.has(shield, "", HudEntry.OWN, 0, 5, 10, -1, true, null);
        client.ready = false;
        assertFalse(entries.isReady());
        assertEquals(EntryState.PENDING, entries.state(pool("t:shield")));
        assertEquals(EntryState.PENDING, entries.state(pool("t:nope")));
        assertTrue(entries.definitions().isEmpty());
        assertTrue(entries.entries(pool("t:shield")).isEmpty());
        takeovers.begin();
        assertTrue(entries.takeOver("a", Collections.singleton(pool("t:shield"))).isEmpty());
        assertTrue(takeovers.end().isEmpty());
    }

    @Test
    void anEmptyPoolIsPresentAndARemovedOneAbsent() {
        assertEquals(EntryState.ABSENT, entries.state(pool("t:shield")));
        client.has(shield, "", HudEntry.OWN, 0, 0, 50, -1, true, null);
        assertEquals(EntryState.PRESENT, entries.state(pool("t:shield")));
        PlayerEntry e = only(pool("t:shield"));
        assertEquals(0, e.amount());
        assertEquals(50, e.capacity());
        assertEquals(0, e.maxCount());
        assertEquals(PlayerEntry.NO_TIMER, e.remaining());
        assertEquals(TimerMeaning.NONE, e.timerMeaning());
        assertFalse(e.paused());
    }

    @Test
    void everythingThePlayerMayNotSelectAnswersTheSame() {
        client.has(glow, "s:" + ZOMBIE, HudEntry.MARK_SOURCE, 0, 0, 0, -1, true, "Zombie");
        for (EntryRef ref : Arrays.asList(pool("t:nope"), EntryRef.of("mark", "t:glow"), EntryRef.of("spell", "t:rage"),
                EntryRef.of("", ""), EntryRef.of("pool", "not an id"), EntryRef.of("potion", "minecraft:speed"))) {
            assertEquals(EntryState.UNAVAILABLE, entries.state(ref), ref.toString());
            assertTrue(entries.entries(ref).isEmpty(), ref.toString());
            takeovers.begin();
            assertTrue(entries.takeOver("a", Collections.singleton(ref)).isEmpty(), ref.toString());
            assertTrue(takeovers.end().isEmpty(), ref.toString());
        }
    }

    @Test
    void eachKindsOwnTableRowGivesItsValuesAndTimerMeaning() {
        DefinitionRegistry r = new DefinitionRegistry();
        for (ExpirationMode mode : ExpirationMode.values()) {
            r.registerStatus(StatusDefinition.builder("t:" + mode.text()).expiration(mode).build(), "test");
        }
        r.registerPool(PoolDefinition.builder("t:pool").capacity(50).build(), "test");
        r.registerMark(MarkDefinition.builder("t:mark").build(), "test");
        r.registerCooldown(CooldownDefinition.builder("t:cooldown").build(), "test");
        assertTrue(r.freeze().isEmpty());
        client.rows.clear();
        List<String> got = new ArrayList<>();
        for (HudDefinition row : PresentationTable.build(r).rows()) {
            client.rows.add(row);
            int remaining = row.id.equals("t:none") ? -1 : 70;
            client.has(row, "", HudEntry.OWN, 0, 12.5, 50, remaining, true, null);
        }
        for (EntryDefinition d : entries.definitions()) {
            PlayerEntry e = only(d.ref());
            assertEquals(12.5, e.amount(), d.ref().toString());
            got.add(d.ref() + " " + e.remaining() + " " + e.total() + " " + e.timerMeaning());
        }
        assertEquals(new HashSet<>(Arrays.asList("status t:shared 70 900 ALL_STACKS_END",
                "status t:gradual 70 900 ONE_STACK_LOST", "status t:independent 70 900 NEXT_STACKS_EXPIRE",
                "status t:none -1 -1 NONE", "pool t:pool 70 900 POOL_ENDS", "mark t:mark 70 900 MARK_ENDS",
                "cooldown t:cooldown 70 900 COOLDOWN_ENDS")), new HashSet<>(got));
    }

    @Test
    void oneIdInTwoKindsIsTwoDefinitions() {
        client.has(rage, "", HudEntry.OWN, 3, 0, 0, 100, true, null);
        assertEquals(EntryState.PRESENT, entries.state(EntryRef.of(EntryRef.STATUS, "t:rage")));
        assertEquals(EntryState.ABSENT, entries.state(EntryRef.of(EntryRef.COOLDOWN, "t:rage")));
        client.has(dash, "", HudEntry.OWN, 0, 0, 0, 40, true, null);
        assertEquals(TimerMeaning.COOLDOWN_ENDS, only(EntryRef.of(EntryRef.COOLDOWN, "t:rage")).timerMeaning());
        assertEquals(TimerMeaning.ALL_STACKS_END, only(EntryRef.of(EntryRef.STATUS, "t:rage")).timerMeaning());
    }

    @Test
    void aStatusGivesItsLimitWithAndWithoutATimerAndASourceSplitOneHasNoMaximum() {
        client.has(rage, "", HudEntry.OWN, 3, 0, 0, -1, true, null);
        PlayerEntry shared = only(EntryRef.of(EntryRef.STATUS, "t:rage"));
        assertEquals(3, shared.count());
        assertEquals(5, shared.maxCount());
        assertEquals(0, shared.maxCountPerSource());
        client.has(poison, "", HudEntry.OWN, 5, 0, 0, 20, true, null);
        PlayerEntry split = only(EntryRef.of(EntryRef.STATUS, "t:poison"));
        assertEquals(5, split.count());
        assertEquals(PlayerEntry.NO_MAXIMUM, split.maxCount());
        assertEquals(3, split.maxCountPerSource());
        assertEquals(20, split.remaining());
        assertEquals(900, split.total());
        assertEquals(PlayerEntry.UNKNOWN_TOTAL, shared.total());
        assertEquals(TimerMeaning.NEXT_STACKS_EXPIRE, split.timerMeaning());
    }

    @Test
    void marksAreToldApartWithoutShowingTheParticipant() {
        client.has(hunt, "s:" + ZOMBIE, HudEntry.MARK_SOURCE, 0, 0, 0, 100, true, "Zombie");
        client.has(hunt, "t:" + HUSK, HudEntry.MARK_TARGET, 0, 0, 0, 60, false, "Husk");
        List<PlayerEntry> marks = entries.entries(EntryRef.of(EntryRef.MARK, "t:hunt"));
        assertEquals(2, marks.size());
        PlayerEntry mine = marks.get(0);
        PlayerEntry onMe = marks.get(1);
        assertEquals(MarkRole.SOURCE, mine.markRole());
        assertEquals("Zombie", mine.otherName());
        assertFalse(mine.paused());
        assertFalse(mine.harmful());
        assertEquals(MarkRole.TARGET, onMe.markRole());
        assertTrue(onMe.paused());
        assertTrue(onMe.harmful());
        assertNotEquals(mine.handle(), onMe.handle());
        assertEquals(mine.handle().toString(), onMe.handle().toString(), "the text tells nothing");
        assertEquals(100, mine.remaining());
        assertEquals(TimerMeaning.MARK_ENDS, mine.timerMeaning());
        client.own.remove(0);
        PlayerEntry left = only(EntryRef.of(EntryRef.MARK, "t:hunt"));
        assertEquals(onMe.handle(), left.handle());
        assertEquals(onMe.handle().hashCode(), left.handle().hashCode());
        assertNull(onlyPool().markRole());
    }

    private PlayerEntry onlyPool() {
        client.has(mana, "", HudEntry.OWN, 0, 1, 2, -1, true, null);
        return only(pool("t:mana"));
    }

    @Test
    void aTakeoverGrantsThePresentSelectedEntriesOnceAndInHudOrder() {
        client.has(hunt, "s:" + ZOMBIE, HudEntry.MARK_SOURCE, 0, 0, 0, 100, true, "Zombie");
        client.has(hunt, "s:" + HUSK, HudEntry.MARK_SOURCE, 0, 0, 0, 60, true, "Husk");
        client.has(shield, "", HudEntry.OWN, 0, 0, 50, -1, true, null);
        client.has(mana, "", HudEntry.OWN, 0, 4, 50, -1, true, null);
        client.hidden.add("t:shield");
        List<EntryRef> wanted = Arrays.asList(pool("t:shield"), EntryRef.of(EntryRef.MARK, "t:hunt"),
                EntryRef.of(EntryRef.STATUS, "t:rage"), pool("t:shield"));
        assertTrue(entries.takeOver("a", wanted).isEmpty(), "outside a pass");
        takeovers.begin();
        assertEquals(Arrays.asList("mark t:hunt", "mark t:hunt", "pool t:shield"), refs(entries.takeOver("a", wanted)));
        assertEquals(Arrays.asList("pool t:mana"),
                refs(entries.takeOver("b", Arrays.asList(pool("t:shield"), pool("t:mana")))));
        assertEquals(new HashSet<>(Arrays.asList(hunt.index + "|s:" + ZOMBIE, hunt.index + "|s:" + HUSK,
                shield.index + "|", mana.index + "|")), takeovers.end());
        assertTrue(entries.takeOver("a", wanted).isEmpty(), "after the pass");
    }
}
