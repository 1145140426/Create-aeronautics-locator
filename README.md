# Aeronautics Locator

A Create-flavoured locator compass for **Create: Aeronautics** navigation tables — save a position, drop the compass on a Navigation Table, and your airship holds the heading.

> **AI-generated project notice** — this mod was **designed and written entirely by an AI** (code, textures, GUI, tooltips and documentation), under human direction and human in-game testing. See [AI-generated project](#ai-generated-project) for what that means.

[中文说明](README.zh-CN.md) · [Building from source](#building-from-source) · [Compatibility](#compatibility)

![Aeronautics Locator](docs/curseforge-icon-400.png)

---

## What it does

|  |  |
|---|---|
| **Platform** | NeoForge **1.21.1** (`neo_version >= 21.1.228`) |
| **Mod id / item** | `aerolocator` / `aerolocator:locator` |
| **Requires** | Create (recipe + styling). Create: Aeronautics for Navigation Table steering. |
| **Optional** | Xaero's World Map / Minimap (map menu entries, waypoint picker), Create's Engineer's Goggles (HUD hints) |

### Features

* **Two-state locator**
  * Unactivated: stacks to 64, dark red needle locked to north.
  * Activated: stack size 1, bright red needle always pointing at the saved target.
* **Right-click editor** — name field, X/Z fields (`Tab` inserts your current position into the focused field), dimension picker, waypoint autocomplete when Xaero is installed, confirm / clear buttons. `Shift` + right-click resets a locator back to unactivated.
* **Navigation Table support** — an activated locator placed on a Create: Aeronautics Navigation Table steers the table toward the saved coordinates and drives redstone output.
* **Dimension aware** — coordinates are stored together with their dimension:
  * wrong dimension → needle spins, the Navigation Table emits **no redstone**, and Engineer's Goggles show a red warning above the hotbar;
  * name-only locator → intentionally invalid: spinning needle, no redstone, goggles warning.
* **Optional Xaero integration** — *Get Locator* in the world map context menu and in the waypoint submenu, a *Get Locator* button in the waypoint manager (greyed out with a tooltip when you have no spare locator), and waypoint autocomplete that uses Xaero's own colour palette per entry.
* **Survival friendly** — obtaining a bound locator consumes one unactivated locator; free in Creative.

### Crafting

```
 . B .
 B R B      B = Create: Brass Casing
 . R .      R = Redstone
```

(Compass shape: brass casing on the four sides, redstone in the centre. Place a locator on a Navigation Table to steer with it.)

## Screenshots

| Editor | Item textures |
|---|---|
| ![Editor](docs/screenshots/01-editor.png) | ![Textures](docs/locator-textures-preview.png) |

| Get Locator in the map menu | Get Locator in the waypoint manager |
|---|---|
| ![Map menu](docs/screenshots/02-map-menu.png) | ![Waypoint manager](docs/screenshots/03-waypoint-manager.png) |

| An activated locator on a Navigation Table | Close-up |
|---|---|
| ![Navigation table](docs/screenshots/04-navigation-table.png) | ![Navigation table close-up](docs/screenshots/04b-navigation-table-closeup.png) |

## Compatibility

| Mod | Status | Notes |
|---|---|---|
| **Create** 6.0.10+ | Recommended | Recipe (Brass Casing), tooltip and GUI styling |
| **Create: Aeronautics** (`simulated`) 1.3+ | Recommended | Navigation Table steering, redstone output, goggles hints |
| **Xaero's World Map / Minimap** | Optional | Map menu entries, waypoint manager button, waypoint autocomplete |
| **Engineer's Goggles** (Create) | Optional | Red warning lines above the hotbar |

All gameplay logic runs on the server; the client only adds tooltips, the editor screen and the goggles overlay. Nothing breaks when the optional mods are missing — those features simply do not appear.

## Version compatibility

1.0.0 is about **tolerating version drift instead of failing on it**. Nothing here has been tested against every release — that is impossible for a one-person AI project — but the integration points are written so a mismatch degrades a feature instead of breaking the game.

| Companion | Tested with | Accepted (declared) range |
|---|---|---|
| **Create** | 6.0.10 | 6.0.0 and newer |
| **Create: Aeronautics** (`simulated`) | 1.3.2 / 1.3.3 | 1.2 and newer |
| **Sable** | 2.0.6 | 2.0.0 and newer |
| **Xaero's World Map** | 1.46.0 | 1.38 and newer |
| **Xaero's Minimap** | 26.5.0 | 23.9 and newer |
| **NeoForge** | 21.1.228 – 21.1.268 | 21.1.228 and newer |
| **Minecraft** | 1.21.1 | 1.21.1 |

How drift is absorbed:

* **Create: Aeronautics** — every call into their Navigation Table API is wrapped in guards. If a future version renames a method or changes a signature, the table simply reports *no target* instead of throwing on the server thread. Registration failures are logged once and the rest of the mod keeps working.
* **Xaero's World Map / Minimap** — the three injections are declared optional (`require = 0`). A map update that renames or moves a method costs you the *Get Locator* entry, nothing else; the game still boots and the locator still works.
* **Create's Engineer's Goggles** — recognised by a list of known item ids plus a name-based fallback, so a registry rename keeps the HUD warnings alive.
* **Without any companion mod** — the locator is still fully usable: two states, editor screen, dimension rules, tooltips.

### Diagnosing a mismatch

```
/aerolocator compat
```

prints the detected version of every companion mod and whether each integration is actually active (Navigation Table registration, Xaero entries, goggles hints). Paste that output when reporting an incompatibility — it answers most "feature X does not appear" questions immediately.

## Building from source

1. Install **JDK 21**.
2. Put the third-party mod jars this project compiles against into `libs/` (they are **not** redistributed in this repository):

   ```
   libs/create-1.21.1-6.0.10.jar
   libs/create-aeronautics-bundled-1.21.1-1.3.2.jar
   libs/sable-neoforge-1.21.1-2.0.6.jar
   libs/xaeroworldmap-neoforge-1.21.1-1.46.0.jar
   libs/xaerominimap-neoforge-1.21.1-26.5.0.jar
   libs/ponder-neoforge-1.0.82+mc1.21.1.jar
   libs/flywheel-neoforge-1.21.1-1.0.6.jar
   ```

   Grab the matching versions from CurseForge / Modrinth. Anything not present is simply skipped as a compile-only dependency.
3. Build:

   ```bash
   ./gradlew build          # Windows: gradlew.bat build
   ```

   The jar lands in `build/libs/aerolocator-<version>.jar`.

While developing you can run the game straight from Gradle:

```bash
./gradlew runClient        # needs the jars from libs/ deployed to runs/client/mods
./gradlew runClient -PskipXaero   # verify the mod still works without Xaero
```

## Project layout

```
src/main/java/com/example/aerolocator/
  LocatorItem.java        item behaviour, tooltips, two states
  LocatorData.java        data components (lodestone tracker + custom data)
  Net.java                payloads: create locator, edit locator
  compat/                 Create: Aeronautics Navigation Table bridge
  client/                 editor screen, needle angles, Xaero integration, goggles HUD
  mixin/                  optional Xaero injections (skipped when Xaero is absent)
src/main/resources/       models, textures, recipes, lang, mixin configs
docs/                     CurseForge copy, preview images, verification notes
README.zh-CN.md           Chinese technical documentation
```

## AI-generated project

**This mod was designed and written entirely by an AI** — the Java source, the item/block textures, the GUI artwork, the tooltips and this documentation were all produced by an AI assistant, working from natural-language requirements and iterative human feedback. A human supplied the direction, the design decisions, the reference art and the in-game testing.

What this means in practice:

* **Human-directed, AI-authored.** Every feature was requested and reviewed by the author; the implementation, assets and text were generated by AI.
* **It is tested, but treat it accordingly.** The gameplay logic is covered by a headless dedicated-server self-test (22 assertions: item states, tooltip behaviour, Navigation Table targets, cross-dimension redstone, dimension handling) and was verified in-game, but AI-authored code can still contain mistakes or edge cases no one has hit yet. For servers, review the source before deploying and back up your world.
* **No warranty.** Released under MIT, as-is, without any warranty — see [LICENSE](LICENSE).
* **Reviewable by design.** Nothing is obfuscated and every file is in this repository, so you can read exactly what the mod does before installing it.
* **Assets are original or generated.** The item textures were generated programmatically from vanilla/Create colour palettes; the two button icons are cropped from Create's own GUI atlas; no third-party code or art is redistributed here.

If you would rather not run AI-authored mods, that is a perfectly reasonable choice — this notice is here so you can make it knowingly.

## Credits

* **Create** and **Create: Aeronautics** — the Navigation Table API and the visual language this addon follows.
* **Xaero's World Map / Minimap** — the optional map integration.
* The two icons used in the editor are taken from Create's own GUI atlas.

## Changelog

### 1.1.1
* Fixed the needle being drawn 180° backwards on Navigation Tables. The angle property maps to frames as `frame = (16 + angle * 32) % 32`, so `0.5` selected the needle-down frame; the table-facing value is now `0.0` (needle-up frame 16).

### 1.1.0
* **The needle now points correctly on Navigation Tables attached to moving ships.** The locator is registered in Simulated's item tag `simulated:rotate_with_nav_arrow`, so the Navigation Table itself rotates the item like a dial needle; the texture needle is drawn pointing up and the table aims it at the target in its own local frame. This replaces the previous world-axis fallback (and its east/west mirror workaround), so rotating or moving the table no longer breaks the bearing.

### 1.0.2
* **Waypoint autocomplete now reads every Xaero waypoint file layout**: some Xaero versions store waypoints as `dim%0/mw$<worldId>_<subId>.txt` (multi-world detection) instead of `dim%0/waypoints.txt`, and older ones keep server worlds in `xaero/minimap/Multiplayer_<server>/` instead of `mp/<server>/`. Both are handled now, so the waypoint list and the dimension picker are populated again on servers using those layouts.

### 1.0.1
* **Fixed: waypoint autocomplete was empty on multiplayer servers.** Xaero stores server waypoints under `xaero/minimap/mp/<server>/dim%N/waypoints.txt`; the scanner only looked one level deep. It now finds singleplayer worlds, multiplayer servers and Xaero multi-world subfolders, matching the server address or world name first and falling back to the most recently used world. Verified with an offline test suite (11 assertions: singleplayer, multiplayer, multi-world, fallback, empty folder).

### 1.0.0
* Compatibility hardening — guarded Navigation Table calls, optional Xaero injections, wider dependency ranges (Create 6.0.0+, Aeronautics 1.2+, Sable 2.0.0+, Xaero's World Map 1.38+, Minimap 23.9+).
* New `/aerolocator compat` command.
## License

MIT — see [LICENSE](LICENSE). Third-party mods keep their own licenses; nothing from them is redistributed here.
