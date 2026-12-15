package com.mahghuuuls.statusworks.core.mark;

import java.util.UUID;

/** One mark as one of its participants sees it, for display: the side it takes, the other one, time, activity. */
public final class MarkView {

    public final String id;
    /** Whether the viewer is the mark's source; otherwise its target. */
    public final boolean asSource;
    public final UUID other;
    public final String otherName;
    /** Remaining active ticks, or -1 for a mark without a duration. */
    public final int remaining;
    /** The full length of the timer, or -1 when there is none or it is not known. */
    public final int timerTotal;
    public final boolean active;

    public MarkView(String id, boolean asSource, UUID other, String otherName, int remaining, int timerTotal,
                    boolean active) {
        this.id = id;
        this.asSource = asSource;
        this.other = other;
        this.otherName = otherName;
        this.remaining = remaining;
        this.timerTotal = timerTotal;
        this.active = active;
    }
}
