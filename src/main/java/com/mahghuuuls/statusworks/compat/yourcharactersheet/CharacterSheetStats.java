package com.mahghuuuls.statusworks.compat.yourcharactersheet;

import com.mahghuuuls.statusworks.api.StatusworksApi;
import com.mahghuuuls.statusworks.api.definition.ExpirationMode;
import com.mahghuuuls.statusworks.network.HudDefinition;
import com.mahghuuuls.yourcharactersheet.api.CharacterSheetApi;
import com.mahghuuuls.yourcharactersheet.api.StatDefinition;
import com.mahghuuuls.yourcharactersheet.api.StatReader;
import com.mahghuuuls.yourcharactersheet.api.StatSource;
import com.mahghuuuls.yourcharactersheet.api.StatText;
import com.mahghuuuls.yourcharactersheet.api.StatVisibility;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Offers the player's statuses, pools and cooldowns to the mod Your Character Sheet, one stat for each row of the
 * presentation table and one more for its remaining time. A definition without a row (author-hidden or invalid) is
 * never named here, so the sheet cannot show that it exists.
 *
 * <p>The stat ids are stored in pack layouts and in players' favorites: never change them. This package is the only
 * one that uses the sheet's classes, and it loads only when that mod is installed.</p>
 */
public final class CharacterSheetStats implements StatSource {

    /** The sheet's own category for what is active on a player now. */
    private static final String CATEGORY = "status";

    private final Supplier<List<HudDefinition>> rows;
    private final Logger logger;
    /** Whether the warning about a sheet that does not fit was logged. */
    private boolean warned;

    CharacterSheetStats(Supplier<List<HudDefinition>> rows, Logger logger) {
        this.rows = rows;
        this.logger = logger;
    }

    /**
     * Registers the stats. Call it during initialization, only when the mod {@code yourcharactersheet} is loaded.
     *
     * @param rows the presentation table's rows, read each time the sheet asks for the list
     * @return to run each time the rows changed
     */
    public static Runnable register(Supplier<List<HudDefinition>> rows, Logger logger) {
        CharacterSheetStats source = new CharacterSheetStats(rows, logger);
        CharacterSheetApi.registerSource(source);
        return () -> CharacterSheetApi.sourceChanged(source);
    }

    /**
     * The stats in the HUD's order: priority, then registration. None, with one warning, when the sheet no
     * longer has what a stat is made of.
     */
    @Override
    public List<StatDefinition> stats() {
        try {
            return build();
        } catch (LinkageError e) {
            if (!warned) {
                warned = true;
                logger.warn("Statusworks: the installed Your Character Sheet does not fit this version of "
                        + "Statusworks. Statuses, pools and cooldowns are not on the sheet; everything else works.", e);
            }
            return Collections.emptyList();
        }
    }

    private List<StatDefinition> build() {
        List<HudDefinition> ordered = new ArrayList<>(rows.get());
        ordered.sort(Comparator.<HudDefinition>comparingInt(row -> row.priority).thenComparingInt(row -> row.index));
        List<StatDefinition> stats = new ArrayList<>();
        for (HudDefinition row : ordered) {
            try {
                addRow(stats, row);
            } catch (IllegalArgumentException e) {
                // The sheet refuses what it cannot use, for example a too long id. The other definitions stay.
                logger.warn("Statusworks: Your Character Sheet refused a stat of {}: {}", row.id, e.getMessage());
            }
        }
        return stats;
    }

    private static void addRow(List<StatDefinition> stats, HudDefinition row) {
        String id = row.id;
        switch (row.kind) {
            case HudDefinition.STATUS:
                stats.add(entry("status/", row, player -> SheetValues.status(row,
                        StatusworksApi.statuses().count(player, id),
                        StatusworksApi.statuses().remainingTicks(player, id))));
                if (row.showTime && !ExpirationMode.NONE.text().equals(row.timerMode)) {
                    stats.add(time("status_time/", row, player -> SheetValues.time(
                            StatusworksApi.statuses().remainingTicks(player, id))));
                }
                break;
            case HudDefinition.POOL:
                stats.add(entry("pool/", row, player -> SheetValues.pool(row,
                        StatusworksApi.pools().get(player, id))));
                if (row.showTime) {
                    stats.add(time("pool_time/", row, player -> SheetValues.poolTime(
                            StatusworksApi.pools().get(player, id))));
                }
                break;
            case HudDefinition.COOLDOWN:
                stats.add(entry("cooldown/", row, player -> SheetValues.cooldown(row,
                        StatusworksApi.cooldowns().remaining(player, id))));
                break;
            default:
                // Marks join two creatures and have no place on one player's sheet.
                break;
        }
    }

    /** The entry itself. It suggests a category, so it is on the sheet while it is active. */
    private static StatDefinition entry(String prefix, HudDefinition row, StatReader reader) {
        StatDefinition.Builder stat = stat(prefix, row, reader).name(authorText(row.name, row.nameIsKey))
                .category(CATEGORY);
        if (row.description != null) {
            stat.description(authorText(row.description, row.descriptionIsKey));
        }
        return stat.build();
    }

    /** The remaining time alone. It suggests no category, so it is on the sheet only when the pack places it. */
    private static StatDefinition time(String prefix, HudDefinition row, StatReader reader) {
        return stat(prefix, row, reader).name(StatText.translated("statusworks.sheet.time", "%s Time",
                authorText(row.name, row.nameIsKey))).description(SheetValues.timerMeaning(row)).build();
    }

    private static StatDefinition.Builder stat(String prefix, HudDefinition row, StatReader reader) {
        StatDefinition.Builder stat = StatDefinition.builder("statusworks:" + prefix + row.id, reader)
                .decimals(row.decimals).visibility(StatVisibility.APPLICABLE);
        String icon = row.iconTexture != null ? row.iconTexture
                : row.iconItem != null ? row.iconItem + "@" + row.iconMeta : null;
        if (icon != null) {
            try {
                stat.icon(icon);
            } catch (IllegalArgumentException e) {
                // Longer than the sheet takes: the row stays, without an icon.
            }
        }
        return stat;
    }

    /**
     * A text as the definition gives it. A player without the translation key sees the key, as on the HUD. An empty
     * key is an empty text, also as on the HUD; the sheet refuses it as a key.
     */
    private static StatText authorText(String text, boolean isKey) {
        return isKey && !text.isEmpty() ? StatText.translated(text, text.replace("%", "%%")) : StatText.plain(text);
    }
}
