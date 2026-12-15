package com.mahghuuuls.statusworks.core.rule;

/**
 * The data of one running cooldown, in plain Java: its active-tick age and the age at which it ends. A cooldown
 * that is not running has no state. {@link CooldownRules} owns every change.
 */
public final class CooldownState {

    long age;
    long end;
    /** The full length of the timer, or {@link TimerTotals#UNKNOWN}. */
    int timerTotal = TimerTotals.UNKNOWN;

    public long age() {
        return age;
    }

    public long end() {
        return end;
    }

    public int timerTotal() {
        return timerTotal;
    }

    /** Restores saved data; used by the save format only. */
    public void restore(long age, long end, int timerTotal) {
        this.age = age;
        this.end = end;
        this.timerTotal = TimerTotals.restored(timerTotal, age, end);
    }
}
