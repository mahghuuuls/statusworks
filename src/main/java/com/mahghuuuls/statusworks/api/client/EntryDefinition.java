package com.mahghuuuls.statusworks.api.client;

import javax.annotation.Nullable;

/**
 * One definition the local player may select, whether or not the player has an instance of it now. Statusworks
 * implements it; addons only read it.
 *
 * @since 1.6.0
 */
public interface EntryDefinition {

    EntryRef ref();

    /** The display name, or a translation key when {@link #nameIsKey()}. */
    String name();

    boolean nameIsKey();

    /** The icon as an item's registry name, or null when it has none. */
    @Nullable
    String iconItem();

    /** The metadata of {@link #iconItem()}. */
    int iconMeta();

    /** The icon as a texture location, or null when it has none. */
    @Nullable
    String iconTexture();

    /** Whether it is harmful (a debuff); for a mark, on the source's side. */
    boolean harmful();

    /** For a mark, whether it is harmful on the target's side; for the other kinds the same as {@link #harmful()}. */
    boolean harmfulOnTarget();

    /** Whether the player hid it on the Statusworks HUD. It can be taken over all the same. */
    boolean hiddenByPlayer();

    /** Whether the author lets a display show the stack count. */
    boolean showCount();

    /** Whether the author lets a display show the pool amount. */
    boolean showAmount();

    /** Whether the author lets a display show the time. */
    boolean showTime();
}
