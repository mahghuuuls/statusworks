# Statusworks

Statusworks is a Minecraft 1.12.2 Forge library that tracks custom state on players and other living entities: statuses with stacks, pools, marks, and cooldowns. Mods define that state through a Java API and modpack authors through CraftTweaker scripts. It adds no effects of its own.

- Player-facing description: [`MOD-PAGE.md`](MOD-PAGE.md)
- Release history: [`CHANGELOG.md`](CHANGELOG.md)
- Guides: [Writing Statusworks scripts](docs/crafttweaker.md) for modpack creators, [Using Statusworks from a Java mod](docs/java-api.md) for mod authors
- Example scripts and a Java example: [`examples/`](examples/)
- License: MIT ([`LICENSE`](LICENSE)); build scripts derive from CleanroomMC ForgeDevEnv ([`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md))

## Identity and install sides

- Mod id `statusworks`, version `1.7.0`, root package `com.mahghuuuls.statusworks`.
- Required on the server and on every client. The server owns all state; clients only draw the HUD and particles they are sent.
- Optional dependency: CraftTweaker, declared as `after:crafttweaker@[4.1.20,)`. Without it, everything except scripts works.
- Optional dependency: Your Character Sheet, declared as `after:yourcharactersheet@[1.0.0,)`. With it, a modpack can place statuses, pools and cooldowns on its sheet.
- Built and tested for Forge 14.23.5 and Cleanroom.

## Concepts

- **Definition:** a registered kind of tracked state, by id (by convention `modid:name`). Definitions are registered during mod loading and validated when loading completes; an invalid definition is disabled and named in the log, or stops the game in strict mode.
- **Status:** stacks up to a limit. Expiration `shared`, `gradual`, `independent`, or `none`; refresh `reset`, `extend`, or `preserve`; ownership `shared` or `per_source`.
- **Pool:** a fractional amount up to a capacity, starting `empty`, `full`, or at an amount. Progression `none`, `fixed`, `percent_of_capacity`, `percent_of_current` (each `fill` or `drain`), or `to_target`; optional lifetime and cutoff.
- **Mark:** a link from a source entity to a target entity, with a target limit and overflow (`replace_oldest` or `reject`), an optional maximum distance and inactive time.
- **Cooldown:** a timer per entity with start, extend, reduce, restart, and start-if-ready operations.
- **Contribution:** attribute modifiers (`add`, `multiply_base`, `multiply_total`) or registered custom contribution types, kept in step with the state that owns them. Value forms: `fixed` for every kind, `per_stack` for statuses, `per_amount` and `per_fill` for pools; marks take `fixed` and contribute on the source or the target side. Cooldowns carry no contributions. Attributes from other mods, such as Potion Core's, work by name when a player or a zombie has them at server start.
- **Callbacks:** run on the server when state is applied, changes, reaches a value (pool full, empty, or at its target), becomes inactive or active (marks), ends, or at an interval. A callback that throws is caught, logged once, and counted.
- **Death rule:** `clear` or `keep` for statuses and pools (default `clear`) and cooldowns (default `keep`); a mark has a keep flag for each side, and a mob's death always ends it. State is saved with the entity and survives logout, unloading, and dimension travel.
- **Presentation:** name, description, icon (item or texture), HUD visibility, beneficial (the default) or harmful (a debuff on the HUD; for marks one value per side, default beneficial on the source and harmful on the target), and particles (type, color, rate, and an audience: `nearby` for statuses and pools; `nearby`, `source`, `target`, or `both` for marks; none for cooldowns).

## Java API

`com.mahghuuuls.statusworks.api.StatusworksApi` is the entry point.

- `registerStatus`, `registerPool`, `registerMark`, `registerCooldown`, `registerContributionType` with builders from `api.definition` (`StatusDefinition.builder(id)` and so on). Register before loading completes.
- `statuses()`, `pools()`, `marks()`, `cooldowns()`, `contributions()` return the services that change and query state. Most operations return a result that says whether they succeeded and why not; a few return a boolean or a count.
- A contribution type that implements `ContributionGroupType` also gets group signals: an invalidation before its values on an entity change and a settled signal with the complete values after; `contributions().group(entity, typeId)` says whether those values are current.
- `statuses().snapshot(entity)` returns a read-only status snapshot: every status on one living entity that its author did not hide, with its name, icon, display flags, count, remaining time and per-source groups, for a mod that shows statuses its own way. Server only; it sends nothing.
- `api.client.StatusworksClient` gives client-side code a read-only view of the entries the client was sent, and `registerPotionDetailProvider(provider)` adds detail lines to the HUD tooltip of the player's own potion effects (client only; safe to call from common code).
- `StatusworksClient.playerEntries()` gives another HUD mod the local player's own statuses, pools, marks and cooldowns with their limits and timer lengths, and lets it show selected ones in place of the Statusworks HUD, one frame at a time (client only).

[`examples/JavaExample.java`](examples/JavaExample.java) registers a stacking status with a callback. The [Java guide](docs/java-api.md) covers registration, the services, the status snapshot, callbacks, custom contribution types with group signals, the client view, player entries for another HUD mod, and potion detail lines.

## CraftTweaker

Scripts use `mods.statusworks.Statuses`, `Pools`, `Marks`, `Cooldowns`, `Contributions`, and `Presentation`. Builders take the same options as the Java API, with modes as lowercase text; an unknown text makes that one definition invalid and the log names its script file. Callbacks are functions. Use the default loader: scripts under `#loader preinit` are not supported. A syntax error in one script file stops CraftTweaker from running the files loaded after it. The [scripting guide](docs/crafttweaker.md) lists every class, method, and option, with examples; see also [`examples/README.md`](examples/README.md).

## Your Character Sheet

With Your Character Sheet 1.0.0 or newer on the server and the clients, a modpack can place statuses, pools and cooldowns on the sheet, each one by its stat ID, such as `statusworks:pool/mypack:shield`. None is on the sheet until the modpack's layout names it. Marks, potion effects and entries hidden by their author are not offered. The [scripting guide](docs/crafttweaker.md#your-character-sheet) lists the stat IDs and has a layout example.

## Commands

`/statusworks` needs permission level 2.

- `inspect <entity>`: all tracked state on one entity.
- `status`, `pool`, `mark`, `cooldown`: apply, change, clear, and query state.
- `definitions`: every definition with its settings and where it was registered.
- `debug on|off [definition] [entity]`: the diagnostic log, one server-log line per change of tracked state, optionally for one definition or entity.
- `timing`: the mod's server time per tick over the last 200 ticks.
- `errors`: callback failure counts since start, and which callbacks are disabled.

## Configuration

Server, `config/statusworks.cfg`:

- `strictMode` (default `false`): stop at startup when any definition is invalid.
- `diagnosticLog` (default `false`) and `diagnosticLogLinesPerSecond` (default `20`).

Client, `config/statusworks-client.cfg`, section `hud`, read at start and at each server join:

- `enabled`, `anchor` (`top_left` to `bottom_right`, nine positions, default `top_right`), `offsetX`, `offsetY`, `entryDirection` and `rowDirection` (default `auto`), `scale`, `maxEntries`, `iconsPerRow`, `textScale`, `shortTime`, `showNames`, `hiddenEntries`.
- `potionEffects` (default `true`): show the player's own potion effects on this HUD and hide vanilla's top-right icons.
- `hideInventoryEffects` (default `true`): while this HUD and `potionEffects` are on, also hide vanilla's effect list beside the inventories.
- `separateDebuffs` (default `true`): draw harmful entries as their own group after a gap, below the others (above them at a bottom anchor); the maximum, `+N`, and icons per row apply to each group.
- `debuffBorder` (default `true`): a red border around each harmful entry's icon.
- `potionFrame` (default `true`): vanilla's potion frame behind each potion effect.
- `potionDescriptions` (default `true`): a potion effect's tooltip shows its description, from the first language key that exists: `statusworks.description.<mod>.<effect>` (Speed: `statusworks.description.minecraft.speed`), then `description.` with the effect's name key (Speed: `description.effect.moveSpeed`, the key Potion Descriptions reads, so resource packs made for it work too), then Statusworks' own English text for the 27 vanilla effects. An empty text shows no description; a modded effect with neither key shows none. Texts are formatted by the game: write `%%` for a percent sign. Statusworks adds nothing to potion item tooltips.

Section `particles`: `enabled`.

## Building

Gradle wrapper 9.7.0, run with a current JDK (the project uses Java 25); the mod compiles to Java 8 bytecode through the toolchain. `./gradlew build` builds the mod and runs the unit tests. Development runs include CraftTweaker unless Gradle is started with `-PnoCraftTweaker`.

The build also needs `yourcharactersheet-1.0.0.jar` in the folder `libs/`, which Git ignores; `gradle/scripts/dependencies.gradle` has its SHA-256. The Statusworks jar contains nothing from it. Development runs include it unless Gradle is started with `-PnoCharacterSheet`.
