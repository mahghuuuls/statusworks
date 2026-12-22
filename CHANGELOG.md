# Changelog

All notable changes to this project are documented in this file. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

## [1.7.0] - Unreleased

Client and server must run the same Statusworks version: update both to 1.7.0.

### Added

- For modpack creators: with Your Character Sheet (1.0.0 or newer) installed, you can place statuses, pools and cooldowns on its sheet by stat ID, such as `statusworks:pool/mypack:shield`. None is on the sheet until your layout names it (see the [scripting guide](docs/crafttweaker.md#your-character-sheet)).
- A placed entry has a row while the player has it: the stack count, the pool's amount and capacity, or the time left. Pointing at a count or an amount shows the time left, if there is a timer. Separate time stats, such as `statusworks:pool_time/mypack:shield`, show only the time. Entries hidden by their author and marks are not offered.

### Fixed

- The tooltip of an entry on the Statusworks HUD (inventory open) no longer shows a time that the pack creator hid with `showTime(false)`. For a status with `per_source` ownership, the lines for each source also leave out a count hidden with `showCount(false)`. The tooltip still says what the timer means.

### Compatibility

- Scripts and worlds from 1.6.0 work as before, with or without Your Character Sheet.

## [1.6.0] - 2026-12-15

Client and server must run the same Statusworks version: update both to 1.6.0.

### Added

- For Java mod authors: player entries for another HUD mod. On the client, `StatusworksClient.playerEntries()` lists the statuses, pools, marks and cooldowns the player may select, says which ones the player has now, and gives their values. A mod can take entries over for one frame at a time, such as those the player or the pack creator picked in that mod: it shows them, and the Statusworks HUD leaves them out. The inventory view does not change, and without such a mod the HUD looks as before. Entries hidden by their author are not included. A mod that uses it should declare `required-after:statusworks@[1.6.0,)`, or `after:statusworks@[1.6.0,)` when Statusworks is optional for it (see the [Java guide](docs/java-api.md#player-entries-for-another-hud-mod)).
- The full length of a running timer is now kept beside the remaining time and given to such a mod, for example to draw how much of a cooldown is left. It is not known for a status with `independent` expiration.

### Compatibility

- Worlds saved by 1.5.0 load as before. The full length of a timer saved by 1.5.0 or older is unknown until that timer starts again; its remaining time is kept.

## [1.5.0] - 2026-12-02

Client and server must run the same Statusworks version: update both to 1.5.0.

### Added

- The HUD tooltip of one of your potion effects (with the inventory open) shows a short description of what the effect does, in gray after the effect's name and before its time. Statusworks has an English text for each of the 27 vanilla effects. The first language key that exists is used: `statusworks.description.<mod>.<effect>` (for Speed `statusworks.description.minecraft.speed`), then `description.` with the effect's name key (for Speed `description.effect.moveSpeed`, the key [Potion Descriptions](https://www.curseforge.com/minecraft/mc-mods/potion-descriptions) reads, so resource packs made for it work too), then Statusworks' own text. An empty text shows no description, and a modded effect with neither key shows none. Statusworks adds nothing to potion item tooltips, and vanilla's effect list and Statusworks' own entries are not changed.
- Client setting `potionDescriptions` (section `hud`, default `true`) turns the description off.
- For Java mod authors: potion detail providers. On the client, `StatusworksClient.registerPotionDetailProvider(provider)` adds a provider that gets the player's active potion effect and the tooltip's detail lines, and may add, change or remove lines, for example a value computed from the effect's level. Providers run in registration order; a line that starts with a formatting code keeps its color, others are gray. A provider that fails is logged and, after repeated failures, switched off; the tooltip is still drawn. Registering on a dedicated server does nothing. A mod that uses it should declare `required-after:statusworks@[1.5.0,)` (see the [Java guide](docs/java-api.md#potion-detail-lines)).

### Compatibility

- With Potion Descriptions installed, its texts are shown in Statusworks' potion effect tooltips instead of Statusworks' own. Potion Descriptions' own text on potion items stays as it is.

## [1.4.0] - 2026-11-18

Client and server must run the same Statusworks version: update both to 1.4.0.

### Added

- A status snapshot for mods that show statuses their own way. On the server, `StatusworksApi.statuses().snapshot(entity)` returns a `StatusSnapshot`: one row per status active on that living entity, with its name, icon, count, remaining time, harmful flag, priority, display flags and per-source groups (see the [Java guide](docs/java-api.md#status-snapshot)). Statuses whose author set `hidden()` are left out; a player's own HUD hiding is not applied. The snapshot is a copy: it changes nothing and sends nothing to clients.
- The snapshot is empty on the client, for an entity that is not living, for a fake player, and for an entity object that is not in a world (a mob whose chunk unloaded, the old object after a dimension change or a respawn). It already lists a mob's statuses while Forge adds it to a world, so a mod can read it in `PlayerEvent.StartTracking`. A dead mob lists none; a dead player lists the statuses it keeps until it respawns.

### Changed

- `StatusService` has a new default method, `snapshot(Entity)`. Existing implementations of `StatusService`, such as test doubles, still compile; their `snapshot` returns an empty snapshot. A mod that uses the snapshot should declare `required-after:statusworks@[1.4.0,)`.
- The mod's logo no longer shows small icons in the cauldron: only the green liquid.

## [1.3.0] - 2026-11-09

Client and server must run the same Statusworks version: update both to 1.3.0.

### Added

- A new group availability, `PENDING`. While contribution updates for an entity are still waiting (an update asked for while another one runs, or updates held back to the next server tick after 8 in a row), `ContributionService.group(entity, typeId)` answers `PENDING`, with no values, for every group type on that entity. Once the waiting updates have run, the group answers as before; when they changed nothing for a type, it reads available again with the same values and no new signal. Unavailable and failed come before pending.
- With the diagnostic log on (`diagnosticLog`), a line when an entity's contribution updates are held back to the next tick, and one when they run at the next tick.

### Changed

- A group read that answered available or updating in 1.2.0, including a read inside `settled` or another Statusworks callback, now answers `PENDING` while more updates for that entity are waiting. An addon that reads the group again before each use and uses it only when `AVAILABLE` needs no change. Code that reads it once inside a callback and then waits for the next signal can now get `PENDING` with no later signal: use the values passed to `settled`, or read again later. A `switch` over `GroupAvailability` must handle the new value; code that names `PENDING` needs Statusworks 1.3.0 or newer.

## [1.2.0] - 2026-11-08

Client and server must run the same Statusworks version: update both to 1.2.0.

### Added

- Group signals for addon contribution types. A type that implements `ContributionGroupType` is told before its group of values on an entity can change (`invalidate`, which it must confirm) and gets the complete group after the change (`settled`). `ContributionService.group(entity, typeId)` says whether that group is current: unavailable, updating, failed, or available. A failed invalidation is retried once a second, up to 60 times; then one warning is logged and the group stays failed until that type's values change or the entity joins a world again. `ContributionType` itself is unchanged; group signals are opt-in.

### Changed

- Contribution-type value and end notices now run after the change has been applied in full (attribute modifiers, saved state, health). When a notice changes state, the contribution update that change causes runs after the current one; at most 8 run in a row, then the next waits for the next server tick, with one warning in the log.
- When another mod cancels a player's join, Statusworks now still sets the player up, because Forge adds the player to the world anyway.

### Fixed

- Contribution-type notices were lost inside chains of callbacks deeper than 8, for example the end notice when such a chain removed the last state contributing to a type.

## [1.1.0] - 2026-11-06

Client and server must run the same Statusworks version: update both to 1.1.0.

### Added

- A harmful option for definitions (`harmful()`, and `markHarmful(onSource, onTarget)` for marks) in the Java API and CraftTweaker. Without it, an entry is beneficial, except that a mark is harmful on the target's side.
- The HUD draws buffs and debuffs as two groups, each with its own maximum and `+N`; debuffs come after a gap, below the buffs or above them at a bottom anchor.
- A red border around harmful entries, and vanilla's potion frame behind potion effects; potion effects are harmful when vanilla marks them as bad.
- The inventory tooltip of a harmful entry shows "Harmful".
- Client settings `separateDebuffs`, `debuffBorder`, and `potionFrame`, all on by default.
- `ClientEntry.harmful()` in the client view for addons.
- The guides now document that other mods' attributes, such as Potion Core's, work in attribute contributions.

## [1.0.0] - 2026-10-27

### Added

- Statuses with stacks: limits, four expiration modes, refresh rules, and stacks kept apart for each source.
- Pools: fractional amounts with a capacity, progression toward full, empty, or a target, lifetime, and cutoff.
- Marks between a source and a target entity, with target limits, overflow, maximum distance, and inactive time.
- Cooldowns, with start, extend, reduce, restart, and start-if-ready.
- Contributions: attribute modifiers and addon-registered contribution types that follow the state that owns them.
- Callbacks on application, change, pool values, mark activity, end, and intervals; failing callbacks are caught and counted.
- Saving of all state with players and mobs, through logout, unloading, dimension travel, and death rules.
- A Java API for registering definitions and changing and querying state, and a read-only client view for addon visuals.
- CraftTweaker scripting through `mods.statusworks`, with five example scripts and a Java example in `examples/`, and guides for scripts and the Java API in `docs/`.
- A HUD with icons, stack counts, times, and pool bars; nine anchor positions, entry and row directions, a named list, hidden entries, and an inventory view that explains each entry.
- The player's own potion effects on the HUD, with vanilla's potion icons and inventory list hidden (client settings, on by default).
- Entity particles per definition, shown to an audience the author chooses.
- `/statusworks` commands to inspect and change state, list definitions, toggle a diagnostic log, and show server time and callback errors.
- Server settings for strict startup and the diagnostic log.
