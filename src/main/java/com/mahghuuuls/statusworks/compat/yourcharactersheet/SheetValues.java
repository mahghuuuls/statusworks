package com.mahghuuuls.statusworks.compat.yourcharactersheet;

import com.mahghuuuls.statusworks.api.PoolSnapshot;
import com.mahghuuuls.statusworks.api.definition.ExpirationMode;
import com.mahghuuuls.statusworks.network.HudDefinition;
import com.mahghuuuls.yourcharactersheet.api.StatText;
import com.mahghuuuls.yourcharactersheet.api.StatValue;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * What a row of the sheet shows, from a table row and the player's values. It shows the first of these that the
 * author lets the HUD show: the stack count or the pool amount, the remaining time, the word "Active". The time of
 * a row with a count or an amount is a detail line. An entry the player does not have does not apply; it is never 0.
 */
final class SheetValues {

    private SheetValues() {
    }

    /** @param remaining ticks, or -1 for no timer */
    static StatValue status(HudDefinition row, int count, int remaining) {
        if (count <= 0) {
            return StatValue.notApplicable();
        }
        return row.limit > 1 && row.showCount ? withTime(StatValue.number(count), row, remaining)
                : timeOrActive(row, remaining);
    }

    /** An empty pool still exists, so its 0 is a real value. */
    static StatValue pool(HudDefinition row, @Nullable PoolSnapshot pool) {
        if (pool == null) {
            return StatValue.notApplicable();
        }
        return row.showAmount
                ? withTime(StatValue.ofMaximum(pool.amount(), pool.capacity()), row, pool.remainingLifetime())
                : timeOrActive(row, pool.remainingLifetime());
    }

    /** @param remaining ticks, or 0 when the cooldown is not running */
    static StatValue cooldown(HudDefinition row, int remaining) {
        return remaining <= 0 ? StatValue.notApplicable() : timeOrActive(row, remaining);
    }

    static StatValue poolTime(@Nullable PoolSnapshot pool) {
        return time(pool == null ? -1 : pool.remainingLifetime());
    }

    /** @param remaining ticks, or -1 for no timer */
    static StatValue time(int remaining) {
        return remaining < 0 ? StatValue.notApplicable() : StatValue.time(remaining);
    }

    /** What the end of the timer means. */
    static StatText timerMeaning(HudDefinition row) {
        return endsOneStack(row) ? StatText.translated("statusworks.sheet.next_stack.text",
                "Time until the next stack ends.")
                : StatText.translated("statusworks.sheet.time_left.text", "Time until it ends.");
    }

    private static StatValue timeOrActive(HudDefinition row, int remaining) {
        return row.showTime && remaining >= 0 ? StatValue.time(remaining)
                : StatValue.text(StatText.translated("statusworks.sheet.active", "Active"));
    }

    private static StatValue withTime(StatValue value, HudDefinition row, int remaining) {
        if (!row.showTime || remaining < 0) {
            return value;
        }
        return value.withDetails(endsOneStack(row)
                ? StatText.translated("statusworks.sheet.next_stack", "Next stack ends in: %s", clock(remaining))
                : StatText.translated("statusworks.sheet.time_left", "Time left: %s", clock(remaining)));
    }

    private static boolean endsOneStack(HudDefinition row) {
        return ExpirationMode.GRADUAL.text().equals(row.timerMode)
                || ExpirationMode.INDEPENDENT.text().equals(row.timerMode);
    }

    /** A time as the sheet writes one: {@code 0:45}, {@code 1:05}, {@code 1:00:00}; a started second counts. */
    static String clock(int ticks) {
        int seconds = (int) ((ticks + 19L) / 20);
        int hours = seconds / 3600;
        return hours > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, seconds / 60 % 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}
