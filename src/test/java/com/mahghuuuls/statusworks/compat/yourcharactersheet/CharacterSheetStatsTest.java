package com.mahghuuuls.statusworks.compat.yourcharactersheet;

import com.mahghuuuls.statusworks.api.PoolSnapshot;
import com.mahghuuuls.statusworks.api.definition.Contribution;
import com.mahghuuuls.statusworks.api.definition.AttributeOperation;
import com.mahghuuuls.statusworks.api.definition.CooldownDefinition;
import com.mahghuuuls.statusworks.api.definition.ExpirationMode;
import com.mahghuuuls.statusworks.api.definition.MarkDefinition;
import com.mahghuuuls.statusworks.api.definition.PoolDefinition;
import com.mahghuuuls.statusworks.api.definition.Presentation;
import com.mahghuuuls.statusworks.api.definition.ProgressionState;
import com.mahghuuuls.statusworks.api.definition.StatusDefinition;
import com.mahghuuuls.statusworks.api.definition.ValueForm;
import com.mahghuuuls.statusworks.core.definition.DefinitionRegistry;
import com.mahghuuuls.statusworks.network.HudDefinition;
import com.mahghuuuls.statusworks.network.PresentationTable;
import com.mahghuuuls.yourcharactersheet.api.StatDefinition;
import com.mahghuuuls.yourcharactersheet.api.StatText;
import com.mahghuuuls.yourcharactersheet.api.StatValue;
import com.mahghuuuls.yourcharactersheet.api.StatVisibility;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/** What Your Character Sheet is offered, and what each row shows. */
class CharacterSheetStatsTest {

    private final DefinitionRegistry registry = new DefinitionRegistry();
    /** The arguments of each line the source logged. */
    private final List<Object> logged = new ArrayList<>();
    private final Logger logger = (Logger) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{Logger.class}, (proxy, method, arguments) -> {
                assertEquals("warn", method.getName());
                logged.add(Arrays.asList(arguments).get(1));
                return null;
            });

    private List<StatDefinition> offered() {
        registry.freeze();
        return new CharacterSheetStats(() -> PresentationTable.build(registry).rows(), logger).stats();
    }

    private List<String> offeredIds() {
        List<String> ids = new ArrayList<>();
        for (StatDefinition stat : offered()) {
            ids.add(stat.id());
        }
        return ids;
    }

    private void status(String id, Presentation look) {
        registry.registerStatus(StatusDefinition.builder(id).presentation(look).build(), "test");
    }

    private void pool(String id, Presentation look) {
        registry.registerPool(PoolDefinition.builder(id).capacity(100).presentation(look).build(), "test");
    }

    private void cooldown(String id, Presentation look) {
        registry.registerCooldown(CooldownDefinition.builder(id).presentation(look).build(), "test");
    }

    private static HudDefinition row(byte kind, int limit, ExpirationMode mode, boolean count, boolean amount,
                                     boolean time) {
        return new HudDefinition(0, "t:x", kind, "x", false, null, false, null, 0, null, count, amount, time, 0, 0,
                limit, mode == null ? "lifetime" : mode.text());
    }

    private static HudDefinition status(int limit, ExpirationMode mode) {
        return row(HudDefinition.STATUS, limit, mode, true, true, true);
    }

    private static PoolSnapshot pool(double amount, int lifetime) {
        return new PoolSnapshot(amount, 100, lifetime, ProgressionState.values()[0], Double.NaN, -1);
    }

    private static StatText active() {
        return StatText.translated("statusworks.sheet.active", "Active");
    }

    private static List<StatText> timeLeft(String time) {
        return Collections.singletonList(StatText.translated("statusworks.sheet.time_left", "Time left: %s", time));
    }

    @Test
    void eachVisibleEntryIsOfferedUnderItsKindAndIdAndNothingElseIs() {
        Presentation hidden = Presentation.builder().hidden().build();
        status("p:Rage-1.x", Presentation.DEFAULT);
        status("p:hidden_status", hidden);
        pool("p:shield", Presentation.DEFAULT);
        pool("p:hidden_pool", hidden);
        cooldown("p:dash", Presentation.DEFAULT);
        cooldown("p:hidden_cooldown", hidden);
        registry.registerMark(MarkDefinition.builder("p:mark").build(), "test");
        registry.registerStatus(StatusDefinition.builder("p:invalid").limit(0).build(), "test");
        assertEquals(Arrays.asList("statusworks:status/p:Rage-1.x", "statusworks:status_time/p:Rage-1.x",
                "statusworks:pool/p:shield", "statusworks:pool_time/p:shield", "statusworks:cooldown/p:dash"),
                offeredIds());
    }

    @Test
    void aDefinitionTheServerStartCheckDisablesIsNoLongerOffered() {
        registry.registerStatus(StatusDefinition.builder("p:modded").contribute(Contribution.attribute(
                "othermod.power", AttributeOperation.ADD, ValueForm.FIXED, 1)).build(), "test");
        assertFalse(offeredIds().isEmpty());
        registry.checkLateAttributes(attribute -> false);
        assertEquals(Collections.emptyList(), offeredIds());
    }

    @Test
    void theOrderIsTheHudOrder() {
        cooldown("p:late", Presentation.builder().showTime(false).priority(5).build());
        cooldown("p:second", Presentation.builder().showTime(false).build());
        cooldown("p:third", Presentation.builder().showTime(false).build());
        cooldown("p:first", Presentation.builder().showTime(false).priority(-1).build());
        assertEquals(Arrays.asList("statusworks:cooldown/p:first", "statusworks:cooldown/p:second",
                "statusworks:cooldown/p:third", "statusworks:cooldown/p:late"), offeredIds());
    }

    @Test
    void theEntryHasTheAuthorsLookAndACategoryAndTheTimeHasNone() {
        pool("p:shield", Presentation.builder().nameKey("p.shield").description("Blocks 50% of hits.").decimals(1)
                .iconItem("minecraft:dye", 4).build());
        pool("p:plain", Presentation.builder().iconTexture("p:textures/x.png").build());
        List<StatDefinition> stats = offered();
        StatDefinition shield = stats.get(0);
        assertEquals(StatText.translated("p.shield", "p.shield"), shield.name());
        assertEquals(StatText.plain("Blocks 50% of hits."), shield.description());
        assertEquals("status", shield.category());
        assertEquals(StatVisibility.APPLICABLE, shield.visibility());
        assertEquals(Integer.valueOf(1), shield.decimals());
        assertEquals("minecraft:dye@4", shield.icon());
        StatDefinition time = stats.get(1);
        assertEquals(StatText.translated("statusworks.sheet.time", "%s Time",
                StatText.translated("p.shield", "p.shield")), time.name());
        assertEquals("statusworks.sheet.time_left.text", time.description().key());
        assertNull(time.category());
        assertEquals(StatVisibility.APPLICABLE, time.visibility());
        StatDefinition plain = stats.get(2);
        assertEquals(StatText.plain("plain"), plain.name());
        assertNull(plain.description());
        assertEquals("p:textures/x.png", plain.icon());
    }

    @Test
    void aTimeStatNeedsATimerThatTheAuthorShows() {
        registry.registerStatus(StatusDefinition.builder("p:lasting").expiration(ExpirationMode.NONE).build(), "test");
        status("p:secret_time", Presentation.builder().showTime(false).build());
        pool("p:secret_time", Presentation.builder().showTime(false).build());
        assertEquals(Arrays.asList("statusworks:status/p:lasting", "statusworks:status/p:secret_time",
                "statusworks:pool/p:secret_time"), offeredIds());
    }

    @Test
    void anIdThatIsTooLongIsLeftOutAloneAndTheOthersStay() {
        String tooLong = "p:" + letters(StatDefinition.MAX_ID_LENGTH);
        pool(tooLong, Presentation.DEFAULT);
        cooldown("p:dash", Presentation.DEFAULT);
        assertEquals(Collections.singletonList("statusworks:cooldown/p:dash"), offeredIds());
        assertEquals(Collections.singletonList(tooLong), logged);
    }

    @Test
    void anEmptyKeyIsAnEmptyTextAndTakesNoOtherStatAway() {
        cooldown("p:nameless", Presentation.builder().nameKey("").descriptionKey("").build());
        cooldown("p:dash", Presentation.DEFAULT);
        List<StatDefinition> stats = offered();
        assertEquals(2, stats.size());
        assertEquals(StatText.plain(""), stats.get(0).name());
        assertEquals("statusworks:cooldown/p:dash", stats.get(1).id());
        assertEquals(Collections.emptyList(), logged);
    }

    @Test
    void anIconThatTheSheetRefusesIsLeftOutAndTheStatStays() {
        cooldown("p:dash", Presentation.builder().iconTexture("p:" + letters(300) + ".png").build());
        assertNull(offered().get(0).icon());
        assertEquals(Collections.emptyList(), logged);
    }

    private static String letters(int count) {
        return String.join("", Collections.nCopies(count, "x"));
    }

    @Test
    void aStatusShowsItsStacksThenItsTimeThenActive() {
        HudDefinition stacks = status(5, ExpirationMode.SHARED);
        assertEquals(StatValue.number(3).withDetails(timeLeft("0:10")), SheetValues.status(stacks, 3, 200));
        assertEquals(StatValue.number(3), SheetValues.status(status(5, ExpirationMode.NONE), 3, -1));
        assertEquals(StatValue.time(200), SheetValues.status(status(1, ExpirationMode.SHARED), 1, 200));
        assertEquals(StatValue.text(active()), SheetValues.status(status(1, ExpirationMode.NONE), 1, -1));
        assertEquals(StatValue.notApplicable(), SheetValues.status(stacks, 0, -1));
    }

    @Test
    void aTimerThatEndsOneStackSaysSo() {
        for (ExpirationMode mode : Arrays.asList(ExpirationMode.GRADUAL, ExpirationMode.INDEPENDENT)) {
            assertEquals(StatValue.number(2).withDetails(StatText.translated("statusworks.sheet.next_stack",
                    "Next stack ends in: %s", "0:01")), SheetValues.status(status(5, mode), 2, 1));
            assertEquals("statusworks.sheet.next_stack.text", SheetValues.timerMeaning(status(5, mode)).key());
        }
        assertEquals("statusworks.sheet.time_left.text",
                SheetValues.timerMeaning(status(5, ExpirationMode.SHARED)).key());
        assertEquals("statusworks.sheet.time_left.text",
                SheetValues.timerMeaning(row(HudDefinition.POOL, 1, null, true, true, true)).key());
    }

    @Test
    void aPoolShowsItsAmountAlsoWhenItIsEmptyAndNothingWhenItEnded() {
        HudDefinition row = row(HudDefinition.POOL, 1, null, true, true, true);
        assertEquals(StatValue.ofMaximum(64, 100).withDetails(timeLeft("0:30")), SheetValues.pool(row, pool(64, 600)));
        assertEquals(StatValue.ofMaximum(0, 100), SheetValues.pool(row, pool(0, -1)));
        assertEquals(StatValue.notApplicable(), SheetValues.pool(row, null));
        assertEquals(StatValue.time(600), SheetValues.poolTime(pool(64, 600)));
        assertEquals(StatValue.notApplicable(), SheetValues.poolTime(pool(64, -1)));
        assertEquals(StatValue.notApplicable(), SheetValues.poolTime(null));
    }

    @Test
    void aCooldownShowsItsTimeWhileItRuns() {
        HudDefinition row = row(HudDefinition.COOLDOWN, 1, null, true, true, true);
        assertEquals(StatValue.time(100), SheetValues.cooldown(row, 100));
        assertEquals(StatValue.notApplicable(), SheetValues.cooldown(row, 0));
    }

    @Test
    void whatTheAuthorKeepsOffTheHudIsNotOnTheSheet() {
        assertEquals(StatValue.text(active()),
                SheetValues.pool(row(HudDefinition.POOL, 1, null, true, false, false), pool(64, 600)));
        assertEquals(StatValue.time(600),
                SheetValues.pool(row(HudDefinition.POOL, 1, null, true, false, true), pool(64, 600)));
        assertEquals(StatValue.ofMaximum(64, 100),
                SheetValues.pool(row(HudDefinition.POOL, 1, null, true, true, false), pool(64, 600)));
        assertEquals(StatValue.text(active()), SheetValues.status(
                row(HudDefinition.STATUS, 5, ExpirationMode.SHARED, false, true, false), 3, 200));
        assertEquals(StatValue.text(active()),
                SheetValues.cooldown(row(HudDefinition.COOLDOWN, 1, null, true, true, false), 100));
    }

    @Test
    void aSheetWithoutAPartOfAStatGetsAnEmptyListAndOneWarning() {
        LinkageError missing = new NoSuchMethodError("StatDefinition$Builder.decimals");
        CharacterSheetStats source = new CharacterSheetStats(() -> {
            throw missing;
        }, logger);
        assertEquals(Collections.emptyList(), source.stats());
        assertEquals(Collections.emptyList(), source.stats());
        assertEquals(Collections.singletonList(missing), logged);
    }

    @Test
    void theClockCountsAStartedSecondAndWritesHours() {
        assertEquals("0:00", SheetValues.clock(0));
        assertEquals("0:01", SheetValues.clock(1));
        assertEquals("1:05", SheetValues.clock(1300));
        assertEquals("1:00:00", SheetValues.clock(72000));
    }

    @Test
    void theEnglishTextsAreTheOnesOfTheLanguageFile() throws IOException {
        Properties lang = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/assets/statusworks/lang/en_us.lang")) {
            lang.load(in);
        }
        HudDefinition shared = status(5, ExpirationMode.SHARED);
        HudDefinition gradual = status(5, ExpirationMode.GRADUAL);
        pool("p:shield", Presentation.DEFAULT);
        for (StatText text : Arrays.asList(SheetValues.timerMeaning(shared), SheetValues.timerMeaning(gradual),
                SheetValues.status(shared, 2, 20).details().get(0), SheetValues.status(gradual, 2, 20).details().get(0),
                SheetValues.status(status(1, ExpirationMode.NONE), 1, -1).text(), offered().get(1).name())) {
            assertEquals(lang.getProperty(text.key()), text.english(), text.key());
        }
    }
}
