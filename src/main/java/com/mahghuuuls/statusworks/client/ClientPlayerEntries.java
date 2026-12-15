package com.mahghuuuls.statusworks.client;

import com.mahghuuuls.statusworks.api.client.EntryDefinition;
import com.mahghuuuls.statusworks.api.client.EntryHandle;
import com.mahghuuuls.statusworks.api.client.EntryRef;
import com.mahghuuuls.statusworks.api.client.EntryState;
import com.mahghuuuls.statusworks.api.client.MarkRole;
import com.mahghuuuls.statusworks.api.client.PlayerEntries;
import com.mahghuuuls.statusworks.api.client.PlayerEntry;
import com.mahghuuuls.statusworks.api.client.TimerMeaning;
import com.mahghuuuls.statusworks.network.HudDefinition;
import com.mahghuuuls.statusworks.network.HudEntry;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** The player entries API over what the server sent. It names no Minecraft type, so it is unit-tested. */
final class ClientPlayerEntries implements PlayerEntries {

    /** What it reads; {@link ClientStore} in the game. */
    interface Source {
        boolean isReady();

        /** The server's table in its order. */
        Collection<HudDefinition> rows();

        /** Whether the player has an instance of this row now. */
        boolean hasEntry(HudDefinition row);

        /** Every own entry in HUD order, also the ones the player hid. */
        List<ClientStore.Shown> allOwn();

        boolean hiddenByPlayer(String id);
    }

    private final Source source;
    private final Takeovers takeovers;

    ClientPlayerEntries(Source source, Takeovers takeovers) {
        this.source = source;
        this.takeovers = takeovers;
    }

    @Override
    public boolean isReady() {
        return source.isReady();
    }

    @Override
    public List<EntryDefinition> definitions() {
        if (!source.isReady()) {
            return Collections.emptyList();
        }
        List<EntryDefinition> out = new ArrayList<>();
        for (HudDefinition row : source.rows()) {
            if (selectable(row)) {
                out.add(new Definition(row, source.hiddenByPlayer(row.id)));
            }
        }
        return Collections.unmodifiableList(out);
    }

    @Override
    public EntryState state(EntryRef ref) {
        Objects.requireNonNull(ref, "ref");
        if (!source.isReady()) {
            return EntryState.PENDING;
        }
        for (HudDefinition row : source.rows()) {
            if (selectable(row) && ref.equals(ref(row))) {
                return source.hasEntry(row) ? EntryState.PRESENT : EntryState.ABSENT;
            }
        }
        return EntryState.UNAVAILABLE;
    }

    @Override
    public List<PlayerEntry> entries(EntryRef ref) {
        Objects.requireNonNull(ref, "ref");
        return present(Collections.singleton(ref), null);
    }

    @Override
    public List<PlayerEntry> takeOver(String modId, Collection<EntryRef> selected) {
        Objects.requireNonNull(modId, "modId");
        Objects.requireNonNull(selected, "selected");
        if (!takeovers.isOpen() || selected.isEmpty()) {
            return Collections.emptyList();
        }
        return present(new HashSet<>(selected), modId);
    }

    /** The present entries of these definitions; with a mod, only those it takes over now. */
    private List<PlayerEntry> present(Set<EntryRef> refs, @Nullable String takingMod) {
        if (!source.isReady()) {
            return Collections.emptyList();
        }
        List<PlayerEntry> out = new ArrayList<>();
        for (ClientStore.Shown s : source.allOwn()) {
            EntryRef ref = ref(s.row);
            if (refs.contains(ref) && selectable(s.row)
                    && (takingMod == null || takeovers.take(takingMod, s.entry.key))) {
                out.add(new Entry(ref, s));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /** A mark sent only for its particles has a row, but it can never be on the player's HUD. */
    private static boolean selectable(HudDefinition row) {
        return row.kind != HudDefinition.MARK || row.markOnSource || row.markOnTarget;
    }

    private static EntryRef ref(HudDefinition row) {
        return EntryRef.of(ClientStatusworksView.kind(row.kind), row.id);
    }

    private static final class Definition implements EntryDefinition {

        private final HudDefinition row;
        private final boolean hiddenByPlayer;

        Definition(HudDefinition row, boolean hiddenByPlayer) {
            this.row = row;
            this.hiddenByPlayer = hiddenByPlayer;
        }

        @Override
        public EntryRef ref() {
            return ClientPlayerEntries.ref(row);
        }

        @Override
        public String name() {
            return row.name;
        }

        @Override
        public boolean nameIsKey() {
            return row.nameIsKey;
        }

        @Nullable
        @Override
        public String iconItem() {
            return row.iconItem;
        }

        @Override
        public int iconMeta() {
            return row.iconMeta;
        }

        @Nullable
        @Override
        public String iconTexture() {
            return row.iconTexture;
        }

        @Override
        public boolean harmful() {
            return row.harmful;
        }

        @Override
        public boolean harmfulOnTarget() {
            return row.kind == HudDefinition.MARK ? row.harmfulOnTarget : row.harmful;
        }

        @Override
        public boolean hiddenByPlayer() {
            return hiddenByPlayer;
        }

        @Override
        public boolean showCount() {
            return row.showCount;
        }

        @Override
        public boolean showAmount() {
            return row.showAmount;
        }

        @Override
        public boolean showTime() {
            return row.showTime;
        }
    }

    private static final class Entry implements PlayerEntry {

        private final EntryRef ref;
        private final ClientStore.Shown shown;

        Entry(EntryRef ref, ClientStore.Shown shown) {
            this.ref = ref;
            this.shown = shown;
        }

        @Override
        public EntryRef ref() {
            return ref;
        }

        @Override
        public EntryHandle handle() {
            return new Handle(shown.entry.key);
        }

        @Override
        public boolean harmful() {
            return HudGroups.harmful(shown);
        }

        @Override
        public int count() {
            return shown.entry.count;
        }

        @Override
        public int maxCount() {
            if (shown.row.kind != HudDefinition.STATUS) {
                return 0;
            }
            return shown.row.perSource ? NO_MAXIMUM : shown.row.limit;
        }

        @Override
        public int maxCountPerSource() {
            return shown.row.perSource ? shown.row.limit : 0;
        }

        @Override
        public double amount() {
            return shown.entry.amount;
        }

        @Override
        public double capacity() {
            return shown.entry.capacity;
        }

        @Override
        public int remaining() {
            return shown.remaining;
        }

        @Override
        public int total() {
            return shown.entry.timerTotal;
        }

        @Override
        public boolean paused() {
            return shown.remaining >= 0 && !shown.entry.countsDown();
        }

        @Override
        public TimerMeaning timerMeaning() {
            if (shown.remaining < 0) {
                return TimerMeaning.NONE;
            }
            switch (shown.row.timerMode) {
                case "shared":
                    return TimerMeaning.ALL_STACKS_END;
                case "gradual":
                    return TimerMeaning.ONE_STACK_LOST;
                case "independent":
                    return TimerMeaning.NEXT_STACKS_EXPIRE;
                case "lifetime":
                    return TimerMeaning.POOL_ENDS;
                case "cooldown":
                    return TimerMeaning.COOLDOWN_ENDS;
                case "mark":
                    return TimerMeaning.MARK_ENDS;
                default:
                    return TimerMeaning.NONE;
            }
        }

        @Nullable
        @Override
        public MarkRole markRole() {
            if (shown.row.kind != HudDefinition.MARK) {
                return null;
            }
            return shown.entry.side == HudEntry.MARK_TARGET ? MarkRole.TARGET : MarkRole.SOURCE;
        }

        @Nullable
        @Override
        public String otherName() {
            return shown.entry.other;
        }
    }

    /**
     * An entry key seen from outside only as equal or not: the key of a mark holds the other participant's UUID, so the
     * text tells nothing.
     */
    private static final class Handle implements EntryHandle {

        private final String key;

        Handle(String key) {
            this.key = key;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Handle && key.equals(((Handle) o).key);
        }

        @Override
        public int hashCode() {
            return key.hashCode();
        }

        @Override
        public String toString() {
            return "EntryHandle";
        }
    }
}
