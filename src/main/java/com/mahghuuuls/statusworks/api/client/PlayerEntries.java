package com.mahghuuuls.statusworks.api.client;

import java.util.Collection;
import java.util.List;

/**
 * The local player's own statuses, pools, marks and cooldowns for another HUD mod, and the takeover that lets it show
 * some of them instead of the Statusworks gameplay HUD. Get it from {@link StatusworksClient#playerEntries()}. Use it
 * on the client's main thread. It only reads: nothing here changes gameplay or is sent to the server.
 *
 * <p><b>Taking entries over.</b> In every frame, in {@code RenderGameOverlayEvent.Pre} of type {@code ALL} (at any
 * priority below {@code HIGHEST}), call {@link #takeOver} with the definitions the player selected, and show what it
 * returns. Statusworks leaves exactly those entries out of its gameplay HUD in that frame. There is nothing to
 * release: in a frame without the call, for any reason, Statusworks shows the entries itself. The inventory screen
 * always keeps them, with their tooltips.</p>
 *
 * <p>When drawing fails after a takeover, stop calling it for later frames, so the player sees the entries on the
 * Statusworks HUD again. An entry that is taken over and not drawn, for example a full bar the player does not want
 * to see, is shown nowhere in that frame.</p>
 *
 * <p>Statusworks implements this interface; addons do not.</p>
 *
 * @since 1.6.0
 */
public interface PlayerEntries {

    /** Whether this connection has received the player's own entries. False between connections. */
    boolean isReady();

    /**
     * Every definition the player may select, also those without an instance now, grouped by kind and then in
     * registration order; empty while not ready. A definition the author hid is never listed.
     */
    List<EntryDefinition> definitions();

    /** What is known about this definition. Never throws for an unknown kind or id. */
    EntryState state(EntryRef ref);

    /** The player's instances of this definition now: at most one, except for marks. Empty unless present. */
    List<PlayerEntry> entries(EntryRef ref);

    /**
     * Takes the present entries of these definitions over for the frame being drawn. See the class text for when to
     * call it; at any other moment it returns nothing and changes nothing.
     *
     * @param modId    the calling mod; when two mods ask for one entry in a frame, the first one gets it
     * @param selected the definitions to take over; unknown ones are ignored
     * @return the entries to show now, in the order of the Statusworks HUD
     */
    List<PlayerEntry> takeOver(String modId, Collection<EntryRef> selected);
}
