package com.mahghuuuls.statusworks;

import org.apache.logging.log4j.Logger;

import java.util.function.Supplier;

/**
 * Guards the calls to Your Character Sheet, so that an installed sheet whose API does not fit cannot stop the game.
 * After a failed call it logs one warning and stays off.
 *
 * <p>Keep this class free of the sheet's classes and of the package that uses them, so that it always loads.</p>
 */
final class CharacterSheetLink {

    private final Logger logger;
    /** Tells the sheet that the presentation table is new. Does nothing without the sheet or after a failure. */
    private Runnable tableChanged = () -> { };

    CharacterSheetLink(Logger logger) {
        this.logger = logger;
    }

    /** @param registration registers the stats and returns what to run each time the presentation table is new */
    void register(Supplier<Runnable> registration) {
        guarded(() -> tableChanged = registration.get());
    }

    void tableChanged() {
        guarded(tableChanged);
    }

    private void guarded(Runnable call) {
        try {
            call.run();
        } catch (RuntimeException | LinkageError e) {
            tableChanged = () -> { };
            logger.warn("Statusworks: the installed Your Character Sheet does not fit this version of Statusworks. "
                    + "Statuses, pools and cooldowns may be missing on the sheet; everything else works.", e);
        }
    }
}
