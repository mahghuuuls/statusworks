package com.mahghuuuls.statusworks.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DetailLinesTest {

    private static final String BLUE = "§9";
    private static final String GRAY = DetailLines.GRAY;

    /** A test provider: the effect is its level, the provider changes the lines it is given. */
    private interface Provider {
        void apply(Integer level, List<String> lines);
    }

    private static final DetailLines.Call<Provider, Integer> CALL = new DetailLines.Call<Provider, Integer>() {
        @Override
        public void call(Provider provider, Integer level, List<String> lines) {
            provider.apply(level, lines);
        }
    };

    private static final class Recorder implements DetailLines.Report {
        final List<Object> first = new ArrayList<>();
        final List<Throwable> errors = new ArrayList<>();
        final List<Object> off = new ArrayList<>();

        @Override
        public void firstFailure(Object provider, Throwable error) {
            first.add(provider);
            errors.add(error);
        }

        @Override
        public void switchedOff(Object provider) {
            off.add(provider);
        }
    }

    private static Provider adding(final String... added) {
        return new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                lines.addAll(Arrays.asList(added));
            }
        };
    }

    private static Provider throwing() {
        return new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                lines.add("half-done");
                throw new IllegalStateException("broken provider");
            }
        };
    }

    @Test
    void providersRunInRegistrationOrderAndSeeEarlierLines() {
        final List<List<String>> seen = new ArrayList<>();
        Provider first = adding(BLUE + "21.4% Fire Damage Resistance");
        Provider second = new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                seen.add(new ArrayList<>(lines));
                lines.add(BLUE + "33.3% Lava Damage Resistance");
            }
        };
        List<String> out = new DetailLines(new Recorder()).run(0, Collections.singletonList("Description"),
                Arrays.asList(first, second), CALL);
        assertEquals(Arrays.asList("Description", BLUE + "21.4% Fire Damage Resistance"), seen.get(0));
        assertEquals(Arrays.asList(GRAY + "Description", BLUE + "21.4% Fire Damage Resistance",
                BLUE + "33.3% Lava Damage Resistance"), out);
    }

    @Test
    void theLevelReachesTheProvider() {
        Provider byLevel = new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                lines.add("level " + (level + 1));
            }
        };
        DetailLines runner = new DetailLines(new Recorder());
        assertEquals(Collections.singletonList(GRAY + "level 1"),
                runner.run(0, Collections.<String>emptyList(), Collections.singletonList(byLevel), CALL));
        assertEquals(Collections.singletonList(GRAY + "level 2"),
                runner.run(1, Collections.<String>emptyList(), Collections.singletonList(byLevel), CALL));
    }

    @Test
    void aProviderMayChangeOrRemoveLines() {
        Provider replacing = new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                lines.clear();
                lines.add("Grants partial fire resistance.");
            }
        };
        List<String> out = new DetailLines(new Recorder()).run(0,
                Collections.singletonList("Grants immunity to fire and lava."), Collections.singletonList(replacing),
                CALL);
        assertEquals(Collections.singletonList(GRAY + "Grants partial fire resistance."), out);
    }

    @Test
    void noProviderAndNoLinesGivesNoLines() {
        assertTrue(new DetailLines(new Recorder()).run(0, Collections.<String>emptyList(),
                Collections.<Provider>emptyList(), CALL).isEmpty());
        assertTrue(new DetailLines(new Recorder()).run(0, Collections.<String>emptyList(),
                Collections.singletonList(adding()), CALL).isEmpty());
    }

    @Test
    void aThrowingProviderLosesItsChangesAndTheOthersStillRun() {
        Recorder report = new Recorder();
        Provider broken = throwing();
        List<String> out = new DetailLines(report).run(0, Collections.singletonList("Description"),
                Arrays.asList(adding("before"), broken, adding("after")), CALL);
        assertEquals(Arrays.asList(GRAY + "Description", GRAY + "before", GRAY + "after"), out);
        assertEquals(Collections.<Object>singletonList(broken), report.first);
        assertEquals("broken provider", report.errors.get(0).getMessage());
        assertTrue(report.off.isEmpty());
    }

    @Test
    void theFirstErrorIsReportedOnceAndTheProviderIsSwitchedOffAfterTenInARow() {
        assertEquals(10, DetailLines.SWITCH_OFF_AFTER);
        Recorder report = new Recorder();
        final int[] calls = {0};
        Provider broken = new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                calls[0]++;
                throw new IllegalStateException("broken provider");
            }
        };
        DetailLines runner = new DetailLines(report);
        List<Provider> providers = Arrays.asList(broken, adding("ok"));
        for (int frame = 1; frame <= DetailLines.SWITCH_OFF_AFTER - 1; frame++) {
            runner.run(0, Collections.<String>emptyList(), providers, CALL);
            assertTrue(report.off.isEmpty(), "still on after frame " + frame);
        }
        runner.run(0, Collections.<String>emptyList(), providers, CALL);
        assertEquals(1, report.first.size());
        assertEquals(Collections.<Object>singletonList(broken), report.off);
        assertEquals(10, calls[0]);
        // Switched off: not called again, nothing more reported, the others still run.
        for (int frame = 1; frame <= 2 * DetailLines.SWITCH_OFF_AFTER; frame++) {
            List<String> out = runner.run(0, Collections.<String>emptyList(), providers, CALL);
            assertEquals(Collections.singletonList(GRAY + "ok"), out);
        }
        assertEquals(10, calls[0]);
        assertEquals(1, report.off.size());
        assertEquals(1, report.first.size());
    }

    @Test
    void aSuccessResetsTheCount() {
        Recorder report = new Recorder();
        final boolean[] fail = {true};
        Provider flaky = new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                if (fail[0]) {
                    throw new IllegalStateException("sometimes");
                }
                lines.add("fine");
            }
        };
        DetailLines runner = new DetailLines(report);
        List<Provider> providers = Collections.singletonList(flaky);
        for (int i = 0; i < DetailLines.SWITCH_OFF_AFTER - 1; i++) {
            runner.run(0, Collections.<String>emptyList(), providers, CALL);
        }
        fail[0] = false;
        runner.run(0, Collections.<String>emptyList(), providers, CALL);
        fail[0] = true;
        for (int i = 0; i < DetailLines.SWITCH_OFF_AFTER - 1; i++) {
            runner.run(0, Collections.<String>emptyList(), providers, CALL);
        }
        assertTrue(report.off.isEmpty(), "nine failures after a success do not switch it off");
        runner.run(0, Collections.<String>emptyList(), providers, CALL);
        assertEquals(Collections.<Object>singletonList(flaky), report.off);
    }

    @Test
    void aLineStartingWithACodeKeepsItAndOthersBecomeGray() {
        List<String> out = DetailLines.colored(Arrays.asList(BLUE + "blue", "plain", "inside " + BLUE + "blue",
                "§", null, ""));
        assertEquals(Arrays.asList(BLUE + "blue", GRAY + "plain", GRAY + "inside " + BLUE + "blue", GRAY + "§",
                GRAY), out);
        assertTrue(DetailLines.startsWithCode("§l"));
        assertTrue(DetailLines.startsWithCode("§A"));
        assertFalse(DetailLines.startsWithCode("§z"));
        assertEquals(Collections.singletonList(GRAY + "§zunknown"),
                DetailLines.colored(Collections.singletonList("§zunknown")));
        assertFalse(DetailLines.startsWithCode("§"));
        assertFalse(DetailLines.startsWithCode("x§9"));
    }

    @Test
    void plainLinesUseTheGrayOfStatusworksDescriptions() {
        assertEquals("\u00a77", DetailLines.GRAY);
    }

    @Test
    void aListKeptByAnEarlierProviderCannotCarryTheChangesOfAThrowingOne() {
        final List<List<String>> kept = new ArrayList<>();
        Provider keeping = new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                lines.add("kept");
                kept.add(lines);
            }
        };
        Provider breaking = new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                kept.get(0).add("late change");
                throw new IllegalStateException("broken provider");
            }
        };
        List<String> out = new DetailLines(new Recorder()).run(0, Collections.<String>emptyList(),
                Arrays.asList(keeping, breaking), CALL);
        assertEquals(Collections.singletonList(GRAY + "kept"), out);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void aProviderThatAddsANonTextValueFailsAndTheTooltipIsStillBuilt() {
        Recorder report = new Recorder();
        Provider raw = new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                ((List) lines).add(Integer.valueOf(7));
            }
        };
        List<String> out = new DetailLines(report).run(0, Collections.singletonList("Description"),
                Arrays.asList(raw, adding("after")), CALL);
        assertEquals(Arrays.asList(GRAY + "Description", GRAY + "after"), out);
        assertEquals(Collections.<Object>singletonList(raw), report.first);
    }

    @Test
    void theStartListIsNotChanged() {
        List<String> start = new ArrayList<>(Collections.singletonList("Description"));
        new DetailLines(new Recorder()).run(0, start, Arrays.asList(adding("more"), throwing()), CALL);
        assertEquals(Collections.singletonList("Description"), start);
    }

    @Test
    void eachProviderGetsItsOwnList() {
        final List<List<String>> lists = new ArrayList<>();
        Provider keeper = new Provider() {
            @Override
            public void apply(Integer level, List<String> lines) {
                lists.add(lines);
                lines.add("x");
            }
        };
        new DetailLines(new Recorder()).run(0, Collections.<String>emptyList(), Arrays.asList(keeper, keeper), CALL);
        assertEquals(2, lists.size());
        assertFalse(lists.get(0) == lists.get(1), "a later provider does not share a list with an earlier one");
        assertEquals(Collections.singletonList("x"), lists.get(0), "the first list is not changed by the second call");
    }
}
