package com.mahghuuuls.statusworks.api.client;

import javax.annotation.Nullable;

/**
 * One instance the local player has now, with its values at the moment it was read; read it again for later values.
 * Statusworks implements it; addons only read it.
 *
 * @since 1.6.0
 */
public interface PlayerEntry {

    /** {@link #maxCount()} of a status whose total has no maximum. */
    int NO_MAXIMUM = -1;
    /** {@link #remaining()} of an entry without a timer. */
    int NO_TIMER = -1;
    /** {@link #total()} of an entry without a timer, or whose full length is not known. */
    int UNKNOWN_TOTAL = -1;

    EntryRef ref();

    /** This instance among the others of its definition, during this connection. */
    EntryHandle handle();

    /** Whether it is harmful (a debuff) on the player's side. */
    boolean harmful();

    /** A status's stacks, over all sources; 0 for the other kinds. It does not depend on the timer. */
    int count();

    /**
     * The most stacks {@link #count()} can reach, or {@link #NO_MAXIMUM} for a status that counts each source
     * separately; 0 for the other kinds.
     */
    int maxCount();

    /** The most stacks of one source for a status that counts each source separately; otherwise 0. */
    int maxCountPerSource();

    /** A pool's amount, rounded to its author's decimals, so 0 can be a smaller amount; 0 for the other kinds. */
    double amount();

    /** A pool's capacity, always above 0; 0 for the other kinds. */
    double capacity();

    /** Remaining ticks, or {@link #NO_TIMER}. With several timers it is the one that ends first. */
    int remaining();

    /**
     * The full length in ticks of the timer that {@link #remaining()} gives, so {@code remaining / total} is the part
     * that is left; never below the remaining time. It is {@link #UNKNOWN_TOTAL} without a timer, for a status whose
     * stacks each have their own time ({@link TimerMeaning#NEXT_STACKS_EXPIRE}), for a timer that Statusworks
     * 1.5.0 or older saved, and for a timer kept while the definition's expiration changed from {@code independent}.
     * The last two last until the timer starts again. Show only the countdown then.
     */
    int total();

    /** Whether the timer stands still now: the player is dead, or the mark is inactive. */
    boolean paused();

    /** What {@link #remaining()} counts down to. */
    TimerMeaning timerMeaning();

    /** For a mark, the player's side; otherwise null. */
    @Nullable
    MarkRole markRole();

    /** For a mark, the other participant's name as the Statusworks tooltip shows it; otherwise null. */
    @Nullable
    String otherName();
}
