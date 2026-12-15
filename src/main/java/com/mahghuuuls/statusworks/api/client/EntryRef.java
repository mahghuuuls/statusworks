package com.mahghuuuls.statusworks.api.client;

import java.util.Objects;

/**
 * Names one definition on the local player's side: its kind and its id together, because one id can exist in two
 * kinds. This is the only part of the player entries API to store in a configuration.
 *
 * @since 1.6.0
 */
public final class EntryRef {

    public static final String STATUS = "status";
    public static final String POOL = "pool";
    public static final String MARK = "mark";
    public static final String COOLDOWN = "cooldown";

    private final String kind;
    private final String id;

    private EntryRef(String kind, String id) {
        this.kind = kind;
        this.id = id;
    }

    /**
     * Any text is accepted, so a stored selection can be read before the server is known; a kind or id that does not
     * exist answers {@link EntryState#UNAVAILABLE}.
     *
     * @param kind one of the constants of this class
     * @param id   the definition id, for example {@code mypack:shield}
     * @throws NullPointerException when either is null
     */
    public static EntryRef of(String kind, String id) {
        return new EntryRef(Objects.requireNonNull(kind, "kind"), Objects.requireNonNull(id, "id"));
    }

    public String kind() {
        return kind;
    }

    public String id() {
        return id;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof EntryRef && kind.equals(((EntryRef) o).kind) && id.equals(((EntryRef) o).id);
    }

    @Override
    public int hashCode() {
        return 31 * kind.hashCode() + id.hashCode();
    }

    @Override
    public String toString() {
        return kind + " " + id;
    }
}
