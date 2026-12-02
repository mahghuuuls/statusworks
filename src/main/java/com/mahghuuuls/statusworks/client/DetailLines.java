package com.mahghuuuls.statusworks.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runs detail-line providers one after another, each on its own copy of the lines, and applies the line colors. The
 * one owner of the provider order, the isolation of a failing provider, its switch-off and the gray default.
 * Plain Java, so the rules are tested without the game; {@link PotionDetails} feeds it potion effects.
 *
 * <p>Client thread only.</p>
 */
final class DetailLines {

    /** Failures in a row after which a provider is switched off until restart; the same limit as for callbacks. */
    static final int SWITCH_OFF_AFTER = 10;
    /** The formatting code Statusworks descriptions use. */
    static final String GRAY = "§7";
    /** The characters the game's font reads after the section sign; any other one draws white. */
    private static final String CODES = "0123456789abcdefklmnor";

    /** How one provider is called. */
    interface Call<P, E> {
        void call(P provider, E effect, List<String> lines);
    }

    /** Where failures are reported. */
    interface Report {
        /** A provider failed for the first time; said once per provider. */
        void firstFailure(Object provider, Throwable error);

        /** A provider failed {@link #SWITCH_OFF_AFTER} times in a row and is switched off. */
        void switchedOff(Object provider);
    }

    private final Report report;
    private final Map<Object, Integer> failuresInRow = new IdentityHashMap<>();
    private final Set<Object> reported = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
    private final Set<Object> off = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());

    DetailLines(Report report) {
        this.report = report;
    }

    /**
     * Gives the lines to each provider in order and returns the result, colored. A provider that returns normally
     * passes its copy on; one that throws is counted and its copy is dropped.
     */
    <P, E> List<String> run(E effect, List<String> start, List<P> providers, Call<P, E> call) {
        List<String> lines = new ArrayList<>(start);
        for (P provider : providers) {
            if (off.contains(provider)) {
                continue;
            }
            List<String> copy = new ArrayList<>(lines);
            List<String> result;
            try {
                call.call(provider, effect, copy);
                result = texts(copy);
            } catch (Throwable t) {
                failed(provider, t);
                continue;
            }
            failuresInRow.remove(provider);
            lines = result;
        }
        return colored(lines);
    }

    /**
     * A new list with the provider's lines, so a provider that keeps the list it was given cannot change the result
     * later. A value that is not text fails the provider, as a throw would.
     */
    private static List<String> texts(List<String> lines) {
        List<String> out = new ArrayList<>(lines.size());
        for (Object line : lines) {
            if (line != null && !(line instanceof String)) {
                throw new ClassCastException("a detail line is not text: " + line.getClass().getName());
            }
            out.add((String) line);
        }
        return out;
    }

    private void failed(Object provider, Throwable error) {
        Integer before = failuresInRow.get(provider);
        int count = before == null ? 1 : before + 1;
        if (reported.add(provider)) {
            report.firstFailure(provider, error);
        }
        if (count >= SWITCH_OFF_AFTER) {
            failuresInRow.remove(provider);
            off.add(provider);
            report.switchedOff(provider);
        } else {
            failuresInRow.put(provider, count);
        }
    }

    /**
     * A line that starts with a formatting code the game knows stays as written; any other line becomes gray. Null
     * lines drop.
     */
    static List<String> colored(List<String> lines) {
        List<String> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            if (line == null) {
                continue;
            }
            out.add(startsWithCode(line) ? line : GRAY + line);
        }
        return out;
    }

    static boolean startsWithCode(String line) {
        return line.length() >= 2 && line.charAt(0) == '§'
                && CODES.indexOf(Character.toLowerCase(line.charAt(1))) >= 0;
    }
}
