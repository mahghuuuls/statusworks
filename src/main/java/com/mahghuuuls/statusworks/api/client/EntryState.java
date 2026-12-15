package com.mahghuuuls.statusworks.api.client;

/**
 * What the client knows about one {@link EntryRef}.
 *
 * @since 1.6.0
 */
public enum EntryState {
    /** This connection has not received the player's own entries yet; ask again later. */
    PENDING,
    /**
     * Not a definition this player may select. The answer is the same for an id that does not exist and for one the
     * player may not know about, on purpose: do not tell the player that an entry is hidden.
     */
    UNAVAILABLE,
    /** Selectable, and the player has no instance now. */
    ABSENT,
    /** The player has at least one instance; a pool at amount 0 is present. */
    PRESENT
}
