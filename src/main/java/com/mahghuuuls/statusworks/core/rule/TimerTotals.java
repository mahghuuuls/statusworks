package com.mahghuuuls.statusworks.core.rule;

/**
 * The rule of a timer's total: the full length that belongs to a running timer, so a display can show the part that
 * is left. A timer that is started, reset or restarted has its new time as total; a longer timer keeps its
 * total until more than that is left; a shorter or preserved one keeps it. The state of each kind stores the total
 * beside the timer's end, and the rules of that kind say which of these cases a change is.
 */
public final class TimerTotals {

    /** No total is known: there is no timer, several share one display, or an older version saved it. */
    public static final int UNKNOWN = -1;

    private TimerTotals() {
    }

    /** The total after an extension that leaves {@code remaining} ticks; an unknown one stays unknown. */
    public static int extended(int total, long remaining) {
        return total < 0 ? UNKNOWN : (int) Math.min(Integer.MAX_VALUE, Math.max(total, remaining));
    }

    /**
     * The total of a loaded timer that runs out at the age {@code end}: unknown without a timer (a negative end),
     * when nothing was saved, and when the saved one is smaller than the time left, so edited data cannot give a
     * part above the whole.
     */
    public static int restored(int saved, long age, long end) {
        return end < 0 || saved < 1 || age > end || end - age > saved ? UNKNOWN : saved;
    }
}
