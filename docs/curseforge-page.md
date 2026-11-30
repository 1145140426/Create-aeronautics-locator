# Aeronautics Locator

![Aeronautics Locator](https://raw.githubusercontent.com/1145140426/Create-aeronautics-locator/main/docs/curseforge-icon-400.png)

A Create-flavoured locator compass for **Create: Aeronautics** navigation tables — save a position, drop the compass on a Navigation Table, and your airship holds the heading.

**[Source code](https://github.com/1145140426/Create-aeronautics-locator)** · **[Downloads](https://github.com/1145140426/Create-aeronautics-locator/releases)** · **[Report an issue](https://github.com/1145140426/Create-aeronautics-locator/issues)**

> **AI-generated project notice** — this mod was designed and written entirely by an AI (code, textures, GUI, tooltips and documentation), under human direction and human in-game testing. Nothing is obfuscated and every file is public, so you can read exactly what it does before installing it.

---

## Features

**Two-state locator**
* *Unactivated* — stacks to 64, dark red needle locked to true north.
* *Activated* — stack size 1, bright red needle that always points at the saved target.

**In-world editor** — right-click opens a compact editor: name field, X/Z fields (**press `Tab` to insert your current position** into the focused field), a dimension picker and confirm / clear buttons. `Shift` + right-click wipes a locator back to its unactivated state.

**Navigation Table support** — place an activated locator on a Create: Aeronautics Navigation Table and the table steers toward the saved coordinates, with redstone output reflecting the bearing.

**Dimension aware** — a locator stores its dimension together with the coordinates:
* targeting another dimension → the needle spins, the Navigation Table emits **no redstone at all**, and Engineer's Goggles show a red warning above the hotbar;
* a locator that only has a name (no coordinates) is intentionally invalid — spinning needle, no redstone, goggles warning.

**Optional Xaero integration**
* *Get Locator* entry in the world map's right-click menu and in the waypoint submenu.
* *Get Locator* button in the Xaero waypoint manager — greyed out with a "no locator available" tooltip when you have none to spend.
* Waypoint autocomplete while typing a name, using the same colours Xaero draws on the map.

**Survival friendly** — obtaining a bound locator consumes one unactivated locator; free in Creative.

---

## Crafting

```
 . B .
 B R B      B = Create: Brass Casing
 . R .      R = Redstone
```

---

## How to use

1. Craft an **Unactivated Locator** (4 Brass Casings + 1 Redstone, compass shape).
2. Get a bound locator in one of three ways:
   * right-click a position in **Xaero's World Map** → *Get Locator*;
   * right-click a **waypoint** → *Get Locator*;
   * open the **Xaero waypoint manager**, select a waypoint, press **Get Locator**.
3. Or right-click a locator you own and type the coordinates by hand.
4. Drop the activated locator onto a **Navigation Table** and your ship holds the line.

---

## Screenshots

![Editor](https://raw.githubusercontent.com/1145140426/Create-aeronautics-locator/main/docs/locator-ui-preview.png)

![Item textures](https://raw.githubusercontent.com/1145140426/Create-aeronautics-locator/main/docs/locator-textures-preview.png)

---

## Requirements

**Required**
- Create 6.0.0+
- Create: Aeronautics (simulated) 1.2+

**Optional**
- Xaero's World Map 1.38+
- Xaero's Minimap 23.9+
- Sable 2.0.0+ (Create: Aeronautics depends on it)

**Minecraft 1.21.1 · NeoForge 21.1.228 or newer.** Tested with Create 6.0.10, Create: Aeronautics 1.3.2 / 1.3.3, Sable 2.0.6, Xaero's World Map 1.46.0 and Xaero's Minimap 26.5.0.

## Version compatibility

Version drift is absorbed rather than fatal:

* **Create: Aeronautics** — every Navigation Table call is guarded, so a renamed method or changed signature means "this table has no target" instead of a server crash.
* **Xaero's World Map / Minimap** — the map injections are optional; a map update that moves a method only costs you the *Get Locator* entry.
* **Engineer's Goggles** — recognised by item id list plus a name fallback, so registry renames keep the HUD warnings working.

Run `/aerolocator compat` in game to print the detected version of every companion mod and whether each integration is actually active — please include that output when reporting an incompatibility.

All gameplay logic runs on the server; the client only adds tooltips, the editor screen and the goggles overlay.

---

## Known limitations

* A locator bound to another dimension is deliberately unusable — this is the design, not a bug.
* Waypoint data is read from Xaero's local waypoint files, so the picker only lists dimensions that already contain waypoints.
* Without Xaero the waypoint picker and map entries are simply absent; the locator itself is unaffected.

---

## Credits

* **Create** and **Create: Aeronautics** by the Creators of Create and the Simulated Team — the Navigation Table API and the visual language this addon follows.
* **Xaero's World Map / Minimap** by xaero96 — the optional map integration.
* The two icons used in the editor are taken from Create's own GUI atlas.

## License

MIT. Third-party mods keep their own licenses; nothing from them is redistributed here.

## Changelog

### 1.1.1
* Fixed the needle pointing 180° the wrong way on Navigation Tables (angle 0.5 selected the needle-down frame; now uses the needle-up frame, 0.0).

### 1.1.0
* Fixed the needle pointing the wrong way once a Navigation Table was rotated on a moving ship: the locator now uses Simulated's `rotate_with_nav_arrow` item tag and is turned by the table itself, so the bearing stays correct in the table's own frame.

### 1.0.2
* Waypoint autocomplete now understands every Xaero layout: `dim%0/waypoints.txt`, the multi-world files `dim%0/mw$<worldId>_<subId>.txt`, and both server folder schemes (`mp/<server>/` and the older `xaero/minimap/Multiplayer_<server>/`). Verified against the real layout found on a live server.

### 1.0.1
* Fixed waypoint autocomplete being empty on multiplayer servers — Xaero keeps server waypoints in `xaero/minimap/mp/<server>/dim%N/`, which the scanner now finds (also covers Xaero multi-world subfolders, with a newest-world fallback).

### 1.0.0
* **Compatibility hardening** — the mod now tolerates older and newer versions of Create, Create: Aeronautics, Sable and Xaero's World Map / Minimap instead of failing on a mismatch:
  * every Navigation Table call is guarded — an API change degrades to "no target" rather than a crash;
  * the three Xaero injections are optional (`require = 0`) — a map update at worst removes the *Get Locator* entry;
  * Engineer's Goggles are detected by a list of item ids plus a name fallback;
  * declared dependency ranges widened (Create 6.0.0+, Aeronautics 1.2+, Xaero's World Map 1.38+, Xaero's Minimap 23.9+, Sable 2.0.0+).
* New command `/aerolocator compat` — prints detected versions of every companion mod and whether each integration is active.

### 0.2.0
* Xaero is now a fully optional dependency.
* Waypoint autocomplete in the editor, using Xaero's own colours.
* Dimension picker; locators remember their dimension.
* Cross-dimension safety: no needle, no redstone, goggles warning.
* Get Locator button in the Xaero waypoint manager.