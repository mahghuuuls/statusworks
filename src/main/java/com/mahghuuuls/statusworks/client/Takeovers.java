package com.mahghuuuls.statusworks.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Which entries other mods took over in the overlay pass being drawn. A pass starts empty, accepts requests
 * until the Statusworks HUD's turn, and then forgets everything, so no takeover outlives its frame. Plain Java;
 * {@link HudRenderer} starts and ends each pass.
 */
final class Takeovers {

    private boolean open;
    /** Entry key to the mod that took it, in this pass. */
    private final Map<String, String> taken = new HashMap<>();

    void begin() {
        taken.clear();
        open = true;
    }

    /** Whether a request counts now. */
    boolean isOpen() {
        return open;
    }

    /** Whether this mod has the entry now: it is the first to ask for it in this pass, or asks again. */
    boolean take(String modId, String entryKey) {
        if (!open) {
            return false;
        }
        String first = taken.putIfAbsent(entryKey, modId);
        return first == null || first.equals(modId);
    }

    /** Ends the pass and returns the keys of the entries that were taken in it. */
    Set<String> end() {
        Set<String> out = new HashSet<>(taken.keySet());
        taken.clear();
        open = false;
        return out;
    }
}
