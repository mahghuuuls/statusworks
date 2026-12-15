package com.mahghuuuls.statusworks.api.client;

/**
 * What happens when an entry's timer reaches 0.
 *
 * @since 1.6.0
 */
public enum TimerMeaning {
    /** The entry has no timer. */
    NONE,
    /** Every stack of the status ends; for a status that counts each source, every stack of that source. */
    ALL_STACKS_END,
    /** The status loses one stack; the next stack then gets its own time. */
    ONE_STACK_LOST,
    /** The stacks that end next expire; the others have their own later times. */
    NEXT_STACKS_EXPIRE,
    /** The pool's lifetime ends. */
    POOL_ENDS,
    /** The cooldown is over. */
    COOLDOWN_ENDS,
    /** The mark ends. */
    MARK_ENDS
}
