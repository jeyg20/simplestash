# Publishing Simple Stash

## Where to post (in this order)

1. **GitHub** (source + the release jar). Needed first: Modrinth and CurseForge both want a source link, and it's where bug reports go.
2. **Modrinth** (main page). Best fit: open, fast review (usually a day or two), mod pages are Markdown, server-side-only is a first-class label, and modpack authors and server owners browse it heavily. The slug `simplestash` was free when checked on 2026-12-12.
3. **CurseForge** (second). Biggest audience, and the one most modpack makers still use, so post it there too, but expect a manual review that can take days.
4. Optional: Planet Minecraft and the Forge/server-owner subreddits or Discords for a one-time announcement. Not needed.

Skip: mod "aggregator" sites. They copy your page anyway.

## Before you click publish

- [ ] Pick the real **author name** and set `mod_authors` and `mod_group_id` in `gradle.properties` (now placeholders), and the copyright line in `LICENSE`.
- [ ] Create the GitHub repo, put the repo URL in the Modrinth/CurseForge "source" and "issues" fields, then commit and push (the project is staged, not committed).
- [ ] Take 3 screenshots (see "Screenshots" below).
- [ ] Optional but wise: ask 1-2 players to try it on a real server first and tell you about modded containers that don't work.
- [ ] `./gradlew build` and upload `build/libs/simplestash-1.0.0.jar`.

## Modrinth page

| Field | Value |
|---|---|
| Name | Simple Stash |
| URL slug | `simplestash` |
| Summary (max 256) | Server-side quick stack for Forge 1.20.1. Type /stash and your items go into nearby chests that already hold them. Works with any container, vanilla or modded. Players install nothing. |
| Project type | Mod |
| Categories | Storage, Utility |
| Additional tags | Server utility (if offered) |
| Client side | **Unsupported** (not needed on the client) |
| Server side | **Required** |
| License | MIT |
| Source / Issues | your GitHub repo and its issues page |
| Icon | `assets/icon.png` |
| Version number | 1.0.0 |
| Loaders | Forge |
| Game versions | 1.20.1 |
| Dependencies | none |
| Release channel | Release (or Beta if you want to be cautious until others test it) |

### Description (paste into Modrinth)

```markdown
# Simple Stash

**Type `/stash` and everything in your inventory goes into the nearby chest that already holds it.**

Server-side only: **players install nothing.** Drop the jar in the server's `mods` folder (or a singleplayer world's) and it works.

## How it works

- `/stash` looks for containers within 10 blocks (5 up and down) and moves each item into the nearest one that **already contains that item**. It never guesses a sorting scheme and never fills a chest with something it doesn't hold.
- Your **hotbar, armour, offhand and tools/gear** are never touched.
- **Wand:** rename any item (a stick works) to `stash` on an anvil, then right-click a container with it. Any other block works as normal.

## Works with any container

Anything that exposes a standard Forge item inventory counts: chests, barrels, shulker boxes, and modded storage. Furnaces, hoppers, dispensers and brewing stands are never targets.

Pack makers can teach it about any block with a block tag (`simplestash:containers` / `simplestash:excluded`) or the config file. Auto-detect handles most storage mods on its own.

## Safe

- Skips containers **you couldn't open yourself**: spawn protection, vanilla locks, unopened loot chests, and areas protected by claim mods (FTB Chunks, Open Parties and Claims, Flan and other mods that cancel the normal right-click).
- Items are taken out before they are put in, and whatever a container refuses comes back to you. **No duplication, no loss.**
- Short per-player cooldown. Fake players (machines) can't trigger the wand.

## Commands

| Command | What it does |
|---|---|
| `/stash` | Stash your inventory. No op needed. |
| `/stash help` | In-game help. |

## Configuration

`world/serverconfig/simplestash-server.toml`: search radius, cooldown, include the hotbar, include tools, items that never move, container auto-detect and keywords, protection on/off, wand names.

## Compatibility

Minecraft **1.20.1**, Forge **47+**. Clients without the mod can join. Tested with vanilla containers, double chests, loot and locked chests, claim protection and the wand; claim protection was also checked against Open Parties and Claims on a real server. Modded storage support uses the standard item-handler capability and hasn't been tested against every mod, so **please report any container that misbehaves** on the issue tracker.

Fabric / NeoForge / other versions are not available yet.
```

### Version changelog (Modrinth "changelog" box)

```markdown
First release.
- `/stash` and the optional stash wand.
- Works with vanilla and modded containers (any Forge item handler), plus block tags and config to tune it.
- Respects spawn protection, vanilla locks, unopened loot chests and claim mods.
```

## CurseForge page

| Field | Value |
|---|---|
| Project name | Simple Stash |
| Slug | `simplestash` (check availability when you create it) |
| Category | Mc Mods: **Server Utility** (main), also **Utility & QoL** and **Inventory/Storage** if allowed |
| Summary (max 250) | Server-side quick stack for Forge 1.20.1: /stash moves your items into nearby chests that already hold them. Works with any container, vanilla or modded. No client install. |
| License | MIT |
| Source / Issues | GitHub URLs |
| Game version / loader | 1.20.1, Forge; environment: **Server** (CurseForge may offer "Server" in the file's environment settings) |
| Description | the Modrinth description above (CurseForge accepts Markdown in its editor, but check the table renders; if not, use bullet lists) |
| Logo | `assets/icon.png` |
| Release type | Release (or Beta at first) |
| Changelog | same as Modrinth |

CurseForge rules to know: you must be able to answer a review question about permissions and the licence (MIT covers it), and new projects can wait for approval before they're public.

## GitHub release

1. Create the repo `simplestash` (public).
2. Commit and push the project.
3. Create release `v1.0.0`, attach `simplestash-1.0.0.jar`, and paste the changelog.
4. GitHub issue template (optional): ask for the mod's container id, the mod version, and the server log.

## Screenshots to take (3 is enough)

1. A row of chests (wood, barrel, a modded one) with a name label each, and the player's inventory on the left; the next shot shows the chat line `Stashed 143 items into 4 containers [details]`.
2. The hover tooltip on `[details]`.
3. The wand: a stick renamed "stash" held in front of a chest. Mention it in the caption.

## FAQ (put on the page or in the wiki)

- **Do players need the mod?** No. Server only.
- **Does it work in singleplayer?** Yes, put it in the world's `mods` folder.
- **Why didn't it move something?** The item must already be in a nearby container, it must not be on the hotbar, and tools need `moveTools = true`.
- **Why was a chest skipped?** It's locked, in someone's claim, holds unopened loot, or is out of range.
- **A modded chest isn't recognised.** Add its block to the tag `simplestash:containers` (or add a word from its name to `nameKeywords`).
- **Will it dupe items?** No; see "Safe".
- **Can I use it in a modpack?** Yes, MIT licensed.
