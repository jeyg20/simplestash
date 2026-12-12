# Simple Stash

Quick-stack for Minecraft **Forge 1.20.1**, done entirely on the server.
Type `/stash` and everything in your inventory that a nearby container already holds
goes into that container. **Players install nothing**: put the jar in the server's
`mods` folder (or a singleplayer world's `mods` folder) and it works.

## How it works

- `/stash` looks for containers within 10 blocks (5 up/down) and moves each item into
  the nearest container that **already contains that item**. Nothing goes into a
  container that doesn't hold the item, so it never "invents" a sorting scheme.
- The hotbar, armour, offhand and (by default) tools and gear are never touched.
- **Wand (optional):** rename any item (a stick works) to `stash` on an anvil and
  right-click a container with it. Clicking anything else with the wand does nothing.
- Works with **any container that exposes a Forge item handler**: vanilla chests,
  barrels and shulker boxes, and modded storage (chests, drawers-style blocks, coffins,
  and so on). Furnaces, hoppers, dispensers and brewing stands are never targets.
- **Safe by default:** containers you couldn't open yourself are skipped: spawn
  protection, vanilla locks, unopened loot chests, and areas protected by claim mods
  that cancel the normal right-click (FTB Chunks, Open Parties and Claims, Flan, ...).
- Items are removed from your inventory before they are inserted, and anything a
  container refuses goes back to you, so nothing is duplicated or lost.

## Commands and permissions

| | |
|---|---|
| `/stash` | stash your inventory (no op needed) |
| `/stash help` | short in-game help |

## Configuration

`world/serverconfig/simplestash-server.toml` (per world, reloaded by Forge):

| Option | Default | |
|---|---|---|
| `radius` / `verticalRadius` | 10 / 5 | search area |
| `cooldownTicks` | 10 | per-player delay |
| `includeHotbar` | false | also stash the hotbar |
| `moveTools` | false | also stash damageable items |
| `neverMove` | [] | `modid:item` or `modid:*` |
| `autodetect` | true | guess modded storage (see below) |
| `nameKeywords` | chest, barrel, crate, ... | block entity names counted as storage |
| `excludedBlockEntities` | [] | block entity ids that are never targets |
| `respectProtection` | true | skip containers the player can't open |
| wand `enabled` / `names` | true / stash, stash wand | |

### Teaching it about a modded container

Datapack-friendly: add blocks to the block tag `simplestash:containers`
(or `simplestash:excluded` to keep a block out). Or turn `autodetect` off and use only the
tags. Auto-detect treats a block as storage if it is a vanilla chest/barrel/shulker box, is in the tag,
has a menu-opening container with 9+ slots, or has a name containing one of the keywords.

## Building

```
./gradlew build            # jar in build/libs
./gradlew runGameTestServer # runs the 10 automated game tests
```
Requires JDK 17.

Source and issues: https://github.com/jeyg20/simplestash

## Compatibility notes

- Minecraft 1.20.1, Forge 47+. Server-side only (clients without the mod can join).
- Tested with vanilla containers, double chests, loot/locked chests, claim vetoes and the wand.
  Claim checking was also verified against Open Parties and Claims 0.33.0 on a real server.
  Modded storage compatibility relies on the standard Forge item-handler capability and is
  not tested against every mod; please report anything that misbehaves.
