# Mansion Plugin

A Paper/Spigot plugin that procedurally generates the 3-floor mansion you spec'd, targeting
**Minecraft Java Edition 26.1.2**.

## Building the plugin

You'll need Java 21+ and Maven, with network access to PaperMC's repo:

```
mvn clean package
```

The jar lands at `target/MansionPlugin.jar`. Drop it in your server's `plugins/` folder and restart.

> **Version note:** Minecraft switched to the `YY.drop.hotfix` scheme in 2026, and 26.1.2 is the
> version you asked for. Paper's Maven artifact string for that build may differ slightly from
> `26.1.2-R0.1-SNAPSHOT` (which is what's in `pom.xml` now) depending on exactly which Paper build
> you're running — check https://repo.papermc.io/repository/maven-public/io/papermc/paper/paper-api/
> and swap the `<paper.version>` property in `pom.xml` if Maven can't resolve it. The Bukkit API
> calls used here (block data, ArmorStand/ItemFrame spawning, etc.) have been stable for many
> versions, so this should compile against any recent Paper build with only that one line changed.

## Usage

```
/buildmansion              -> builds at your current location
/buildmansion <x> <y> <z>  -> builds with that block as the NW ground corner of Floor 1
/cancelmansion              -> stops an in-progress build
```

Requires op / the `mansion.build` permission. The chosen coordinate is the **north-west corner of
Floor 1's walking surface** — the mansion extends +X (160 blocks) and +Z (100 blocks) from there,
5 blocks down into a basement, and up through the roof. Pick an origin with a big flat/clear area:
roughly 160 x 100 blocks, and ideally over open sky (the courtyard and atrium skylight are open-air).

Because this places on the order of half a million blocks, the plugin queues every block
placement and applies ~15,000/tick, so the server keeps ticking normally — a full build takes
somewhere around 10-40 seconds of real time depending on server hardware, with progress messages
in chat. Chests, item frames, and armor stands are spawned as a final pass after the blocks settle.

## What's implemented per your layout

**Floor 1** — grand foyer with double-height (12-block) atrium, gold trim ring, glass skylight,
and a split staircase (straight run to a landing, then two flights curving left/right up to Floor 2);
west wing ballroom/dining hall with a pillar colonnade, and a kitchen/pantry/walk-in cold storage
block (furnaces, barrel shelving, packed-ice cold room); east wing multi-level indoor pool with a
glass ceiling under the guest suites above, plus a 3-bay garage with piston roller doors and a
redstone repair bay; and an open-to-sky courtyard with an infinity-edge pool, lounge seating, and
five procedurally placed trees.

**Floor 2** — a mezzanine balcony ring around the open atrium void (so you can look straight down
into the foyer); a master suite with a raised bed platform behind floor-to-ceiling glass, plus a
walk-in armor closet (armor stands) and en-suite; three 16x30-footprint guest suites off a shared
hallway, each with its own outward-facing balcony; and a home theater (black wool/concrete,
redstone-lamp house lights, tiered stair seating) joined to a two-tier library with bookshelves
and lecterns.

**Basement** — a central storage silo with chests stacked 4 high, hopper sorting lines, and
item-frame labels; a super-smelter array (multi-row hopper-fed furnace bank with output collection);
and a netherite vault lined in obsidian with a lever-triggered sticky-piston door and armor stands
displaying full netherite sets.

## Honest simplifications

A handful of details are stylized rather than literal, since the brief describes a building at a
level of detail beyond what any block game can fully automate:
- The staircase, garage doors, and vault door are working representations of the mechanic (real
  stairs blocks, a real piston+lever door) rather than fully wired redstone contraptions — you can
  extend the redstone yourself if you want the piston door properly hidden/timed.
- The "3-car garage" bays and "16x30" guest suites are built to fit the given footprint rather
  than to those exact literal cubic dimensions, since the outer footprint doesn't perfectly divide
  into the labeled sizes.
- Furniture (beds, bookshelves, counters, bathroom fixtures) uses close block equivalents since
  vanilla Minecraft doesn't have literal "sofa" or "sink" blocks.

If you want any section built out in more literal, load-bearing detail (a real hidden redstone
vault door, a working roller garage door, water elevators, etc.), let me know which room and I'll
extend that method specifically.
