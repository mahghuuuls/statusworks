package com.mahghuuuls.statusworks.core.rule;

import com.mahghuuuls.statusworks.api.definition.ExpirationMode;
import com.mahghuuuls.statusworks.api.definition.MarkDefinition;
import com.mahghuuuls.statusworks.api.definition.Ownership;
import com.mahghuuuls.statusworks.api.definition.PoolDefinition;
import com.mahghuuuls.statusworks.api.definition.RefreshRule;
import com.mahghuuuls.statusworks.api.definition.StatusDefinition;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The timer total of each kind through its own operations. */
class TimerTotalsTest {

    private static final UUID A = new UUID(1, 1);
    private static final UUID B = new UUID(2, 2);
    private static final UUID K = StatusRules.NO_SOURCE;
    private static final int UNKNOWN = TimerTotals.UNKNOWN;

    private static StatusDefinition.Builder status() {
        return StatusDefinition.builder("t:s").limit(5).defaultDuration(100);
    }

    private static void ticks(StatusDefinition d, StatusState s, int n) {
        for (int i = 0; i < n; i++) {
            StatusRules.tick(d, s);
        }
    }

    private static void check(int remaining, int total, StatusDefinition d, StatusState s) {
        assertEquals(remaining, StatusRules.remaining(d, s, null), "remaining");
        assertEquals(total, StatusRules.timerTotal(d, s), "total");
    }

    /** A cooldown of 400 ticks with 100 left. */
    private static CooldownState cooldown() {
        CooldownState s = CooldownRules.start(400);
        for (int i = 0; i < 300; i++) {
            CooldownRules.tick(s);
        }
        assertEquals(100, CooldownRules.remaining(s));
        assertEquals(400, s.timerTotal());
        return s;
    }

    @Test
    void aCooldownFollowsTheExamples() {
        CooldownState restarted = cooldown();
        CooldownRules.restart(restarted, 200);
        assertEquals(200, restarted.timerTotal());

        CooldownState extended = cooldown();
        CooldownRules.extend(extended, 50);
        assertEquals(150, CooldownRules.remaining(extended));
        assertEquals(400, extended.timerTotal());

        CooldownState longer = cooldown();
        CooldownRules.extend(longer, 500);
        assertEquals(600, CooldownRules.remaining(longer));
        assertEquals(600, longer.timerTotal());

        CooldownState reduced = cooldown();
        CooldownRules.reduce(reduced, 50);
        assertEquals(50, CooldownRules.remaining(reduced));
        assertEquals(400, reduced.timerTotal());
    }

    @Test
    void anUnknownTotalStaysUnknownUntilTheTimerStartsAgain() {
        CooldownState old = new CooldownState();
        old.restore(300, 400, 0);
        assertEquals(100, CooldownRules.remaining(old));
        assertEquals(UNKNOWN, old.timerTotal());
        CooldownRules.extend(old, 500);
        assertEquals(UNKNOWN, old.timerTotal());
        CooldownRules.reduce(old, 10);
        assertEquals(UNKNOWN, old.timerTotal());
        CooldownRules.restart(old, 60);
        assertEquals(60, old.timerTotal());
    }

    @Test
    void aLoadedTotalMustFitTheTimeLeft() {
        assertEquals(400, TimerTotals.restored(400, 50, 150));
        assertEquals(100, TimerTotals.restored(100, 50, 150));
        assertEquals(UNKNOWN, TimerTotals.restored(99, 50, 150));
        assertEquals(UNKNOWN, TimerTotals.restored(0, 50, 50));
        assertEquals(UNKNOWN, TimerTotals.restored(-5, 50, 60));
        assertEquals(UNKNOWN, TimerTotals.restored(400, 0, -1), "no timer");
        assertEquals(UNKNOWN, TimerTotals.restored(400, -10, -1), "no timer, with an edited age");
        assertEquals(Integer.MAX_VALUE, TimerTotals.extended(5, 1L << 40));
    }

    @Test
    void aPoolLifetimeFollowsTheSameRules() {
        PoolDefinition d = PoolDefinition.builder("t:p").capacity(10).lifetime(400).build();
        PoolState s = PoolMath.create(d);
        PoolMath.advance(d, s, 300);
        assertEquals(400, s.lifetimeTotal());
        PoolMath.extendLifetime(s, 50);
        assertEquals(150, PoolMath.remainingLifetime(s));
        assertEquals(400, s.lifetimeTotal());
        PoolMath.extendLifetime(s, 500);
        assertEquals(650, s.lifetimeTotal());
        PoolMath.setLifetime(s, 80);
        assertEquals(80, s.lifetimeTotal());

        PoolDefinition endless = PoolDefinition.builder("t:e").capacity(10).build();
        PoolState e = PoolMath.create(endless);
        PoolMath.advance(endless, e, 30);
        assertEquals(UNKNOWN, e.lifetimeTotal());
        PoolMath.extendLifetime(e, 70);
        assertEquals(70, PoolMath.remainingLifetime(e));
        assertEquals(70, e.lifetimeTotal(), "with none, an extension starts one of that length");
    }

    @Test
    void aMarkFollowsItsRefreshRule() {
        assertEquals(100, MarkLimits.timerTotal(100));
        assertEquals(UNKNOWN, MarkLimits.timerTotal(0));
        // A mark of 400 ticks with 100 left, marked again with 50 or 500 ticks.
        assertEquals(50, markedAgain(RefreshRule.RESET, 400, 50));
        assertEquals(400, markedAgain(RefreshRule.EXTEND, 400, 50));
        assertEquals(600, markedAgain(RefreshRule.EXTEND, 400, 500));
        assertEquals(400, markedAgain(RefreshRule.PRESERVE, 400, 500));
        assertEquals(UNKNOWN, markedAgain(RefreshRule.EXTEND, UNKNOWN, 500));
        assertEquals(UNKNOWN, markedAgain(RefreshRule.PRESERVE, UNKNOWN, 500));
        assertEquals(500, markedAgain(RefreshRule.RESET, UNKNOWN, 500));
        assertEquals(UNKNOWN, markedAgain(RefreshRule.RESET, 400, 0), "marked again without a duration");
    }

    private static int markedAgain(RefreshRule rule, int total, int duration) {
        MarkDefinition d = MarkDefinition.builder("t:m").refresh(rule).build();
        long end = MarkLimits.refresh(d, 300, 400, duration);
        return MarkLimits.refreshedTotal(d, 300, end, total, duration);
    }

    @Test
    void aSharedStatusFollowsItsRefreshRule() {
        for (RefreshRule rule : RefreshRule.values()) {
            StatusDefinition d = status().refresh(rule).build();
            StatusState s = new StatusState();
            StatusRules.apply(d, s, K, 1, 400);
            ticks(d, s, 300);
            check(100, 400, d, s);
            StatusRules.apply(d, s, K, 1, 50);
            if (rule == RefreshRule.RESET) {
                check(50, 50, d, s);
            } else if (rule == RefreshRule.EXTEND) {
                check(150, 400, d, s);
                StatusRules.apply(d, s, K, 1, 500);
                check(650, 650, d, s);
            } else {
                check(100, 400, d, s);
            }
        }
    }

    @Test
    void aCappedExtensionTakesTheCappedTime() {
        StatusDefinition d = status().refresh(RefreshRule.EXTEND).maximumRemaining(250).build();
        StatusState s = new StatusState();
        StatusRules.apply(d, s, K, 1, 200);
        StatusRules.apply(d, s, K, 1, 200);
        check(250, 250, d, s);
    }

    @Test
    void aGradualStatusGivesEachStackItsOwnTotal() {
        StatusDefinition d = status().expiration(ExpirationMode.GRADUAL).refresh(RefreshRule.PRESERVE).build();
        StatusState s = new StatusState();
        StatusRules.apply(d, s, K, 2, 100);
        ticks(d, s, 60);
        // The refresh keeps this timer and its total; its duration is for the next stack.
        StatusRules.apply(d, s, K, 1, 30);
        check(40, 100, d, s);
        ticks(d, s, 40);
        assertEquals(2, s.total());
        check(30, 30, d, s);
    }

    @Test
    void independentAndEndlessStacksHaveNoTotal() {
        StatusDefinition independent = status().expiration(ExpirationMode.INDEPENDENT).build();
        StatusState s = new StatusState();
        StatusRules.apply(independent, s, K, 1, 20);
        StatusRules.apply(independent, s, K, 1, 90);
        check(20, UNKNOWN, independent, s);
        StatusDefinition none = status().expiration(ExpirationMode.NONE).build();
        StatusState e = new StatusState();
        StatusRules.apply(none, e, K, 1, 20);
        check(-1, UNKNOWN, none, e);
    }

    @Test
    void severalSourcesGiveTheTotalOfTheTimerThatEndsFirstAndTheLargerOfTwo() {
        StatusDefinition d = status().ownership(Ownership.PER_SOURCE).build();
        StatusState s = new StatusState();
        StatusRules.apply(d, s, A, 1, 300);
        StatusRules.apply(d, s, B, 1, 80);
        check(80, 80, d, s);
        ticks(d, s, 50);
        StatusRules.apply(d, s, B, 1, 250);
        check(250, 300, d, s);
        StatusRules.remove(d, s, A, 1);
        check(250, 250, d, s);

        // The smaller total first: the order of the sources does not decide.
        StatusState smallerFirst = new StatusState();
        StatusRules.apply(d, smallerFirst, A, 1, 80);
        StatusRules.apply(d, smallerFirst, B, 1, 300);
        ticks(d, smallerFirst, 50);
        StatusRules.apply(d, smallerFirst, A, 1, 250);
        check(250, 300, d, smallerFirst);
    }

    @Test
    void aCountSetFromZeroStartsTheDefaultTimerAndALaterOneKeepsIt() {
        StatusDefinition d = status().build();
        StatusState s = new StatusState();
        StatusRules.setCount(d, s, K, 2);
        check(100, 100, d, s);
        ticks(d, s, 30);
        StatusRules.setCount(d, s, K, 4);
        check(70, 100, d, s);
    }

    @Test
    void aChangedDefinitionKeepsOnlyATotalThatBelongsToTheTimer() {
        StatusDefinition shared = status().build();
        StatusDefinition independent = status().expiration(ExpirationMode.INDEPENDENT).build();
        StatusDefinition none = status().expiration(ExpirationMode.NONE).build();

        StatusState s = new StatusState();
        StatusRules.apply(independent, s, K, 2, 60);
        StatusRules.fit(shared, s);
        check(60, UNKNOWN, shared, s);

        StatusState i = new StatusState();
        StatusRules.apply(shared, i, K, 2, 60);
        StatusRules.fit(independent, i);
        check(60, UNKNOWN, independent, i);

        StatusState n = new StatusState();
        StatusRules.apply(none, n, K, 2, 0);
        StatusRules.fit(shared, n);
        check(100, 100, shared, n);
        StatusRules.fit(none, n);
        check(-1, UNKNOWN, none, n);
    }

    @Test
    void mergedSourcesKeepTheTotalOfTheSoonestTimer() {
        StatusDefinition split = status().ownership(Ownership.PER_SOURCE).build();
        StatusDefinition shared = status().limit(10).build();
        StatusState s = new StatusState();
        StatusRules.apply(split, s, A, 1, 300);
        StatusRules.apply(split, s, B, 1, 80);
        StatusRules.fit(shared, s);
        check(80, 80, shared, s);

        StatusState tie = new StatusState();
        StatusRules.apply(split, tie, A, 1, 300);
        ticks(split, tie, 200);
        StatusRules.apply(split, tie, B, 1, 100);
        StatusRules.fit(shared, tie);
        check(100, 300, shared, tie);

        StatusState smallerFirst = new StatusState();
        StatusRules.apply(split, smallerFirst, A, 1, 80);
        StatusRules.apply(split, smallerFirst, B, 1, 300);
        ticks(split, smallerFirst, 50);
        StatusRules.apply(split, smallerFirst, A, 1, 250);
        StatusRules.fit(shared, smallerFirst);
        check(250, 300, shared, smallerFirst);
    }
}
