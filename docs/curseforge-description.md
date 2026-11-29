# Aeronautics Locator

## Summary (the one-line field on CurseForge)

**Use this one** (110 characters, fits the field comfortably):

> A Create-style compass that saves coordinates and steers your Aeronautics Navigation Table to them.

Alternatives, if you prefer a different emphasis:

| # | Sentence | Chars | Emphasis |
|---|---|---|---|
| 2 | A Create-style locator compass: save coordinates, hand them to a Navigation Table, and pick them from Xaero waypoints. | 118 | mentions Xaero waypoints |
| 3 | Brass-and-wood compass that stores coordinates and steers Aeronautics Navigation Tables - optional Xaero waypoint support. | 122 | material look + optional integration |
| 4 | A brass compass that remembers any position and steers your Create: Aeronautics Navigation Table to it. | 103 | shortest, pure Create flavour |
| 5 | Save coordinates in a Create-style locator and let your airship's Navigation Table steer to them. | 97 | action-first wording |

---

## Full description

**Aeronautics Locator** adds a single brass-and-wood compass that lets you save a position and hand it to a *Create: Aeronautics* **Navigation Table**, so your airships can fly a fixed heading without you babysitting the wheel.

Made to feel like it belongs in Create: the case is drawn with the exact brass and wood colours of **Brass Casing**, the tooltip follows Create's own tooltip palette, and the icon set is lifted from Create's own GUI atlas.

### Features

* **Two-state locator**
  * *Unactivated* — stacks to 64, dark red needle locked to true north.
  * *Activated* — stack size 1, bright red needle that always points at the saved target.
* **In-world editing** — right-click opens a compact editor: a name field, an X/Z pair (**press `Tab` to drop in your current position**), a dimension picker and confirm / clear buttons. `Shift` + right-click wipes the locator back to its unactivated state.
* **Navigation Table support** — place an activated locator on a Create: Aeronautics Navigation Table and the table steers toward the saved coordinates, with redstone output from every face that reflects the bearing.
* **Dimension aware** — the locator stores the dimension together with the coordinates.
  * Targeting another dimension? The needle spins, the Navigation Table outputs **no redstone at all**, and a red line appears above your hotbar while you wear **Create's Engineer's Goggles**: *"This locator belongs to another dimension."* Fly back into the right dimension and everything works again.
  * A locator that only has a name (no coordinates) is intentionally **invalid**: spinning needle, no redstone output, and a goggles warning *"This locator has no coordinates!"*
* **Xaero integration (optional)**
  * **"Get Locator"** entry in the world map's right-click menu and in the waypoint right-click menu.
  * **"Get Locator" button** in the Xaero waypoint manager, at the bottom right, enabled only when a waypoint is selected and you can actually spend a locator.
  * **Waypoint autocomplete**: start typing in the name field and matching waypoints of the selected dimension are listed — each with the same colour Xaero uses on the map. Clicking one fills in the name *and* its X/Z.
  * Both the map entry and the button grey out with a *"No locator available"* tooltip when you have no unactivated locator left (survival).
* **Survival friendly** — getting a locator consumes one unactivated locator; in Creative it is free.

### How to use

1. Craft an **Unactivated Locator**:

   ```
    . B .
    B R B      B = Brass Casing      R = Redstone
    . B .
   ```

2. Get a bound locator in one of three ways:
   * Right-click a map position in **Xaero's World Map** → *Get Locator*,
   * Right-click a waypoint → *Get Locator*,
   * Open the **Xaero waypoint manager**, select a waypoint, press **Get Locator**.
3. Or right-click a locator you already own and type coordinates by hand.
4. Drop the activated locator onto a **Navigation Table** and watch your ship hold the line.

### Compatibility

| Mod | Status | Notes |
|---|---|---|
| **Create** 6.0.10+ | Recommended | Crafting recipe (Brass Casing) and the tooltip/GUI styling |
| **Create: Aeronautics** (`simulated`) 1.3+ | Recommended | Enables Navigation Table steering, redstone output and the goggles hints |
| **Xaero's World Map / Minimap** | Fully optional | Adds the map menu entries, the waypoint manager button and waypoint autocomplete; everything else works without them |
| **Engineer's Goggles** (Create) | Optional | Red warning lines above the hotbar |

Requires **NeoForge 1.21.1** (21.1.228 or newer). Nothing is required on the client that the server does not have: all gameplay logic runs server-side.

### Known limitations

* A locator bound to another dimension is deliberately unusable — that is the design, not a bug.
* Network-synced waypoint data comes from Xaero's local waypoint files, so the waypoint picker only lists dimensions that already contain waypoints.
* Without Xaero installed the waypoint autocomplete and map entries are simply absent; the locator itself is unaffected.

### Credits

* **Create** and **Create: Aeronautics** by the Creators of Create / Simulated Team — the Navigation Table API, and the visual language this addon follows.
* **Xaero's World Map / Minimap** by xaero96 — the optional map integration.
* Icons in the editor UI are taken from Create's own GUI atlas.

### Source & license

* Source: *(add your repository link)*
* License: *(add your license, e.g. MIT)*
* Found a bug? Please include your `latest.log`, the mod version and the steps to reproduce.

---

## Suggested CurseForge metadata

| Field | Value |
|---|---|
| **Name** | Aeronautics Locator |
| **Slug** | aeronautics-locator |
| **Class** | Mods |
| **Main category** | Create (falls back to Technology if unavailable) |
| **Additional categories** | Technology, Map and Information |
| **Game version** | 1.21.1 |
| **Mod loader** | NeoForge |
| **Tags** | create, aeronautics, navigation, waypoints, xaero, utility, compass |

## Changelog

### 0.2.0
* Xaero is now a fully **optional** dependency — the mod runs standalone and only loads map integration when Xaero is present.
* Waypoint autocomplete in the editor, with Xaero's own colour palette per entry.
* Dimension picker in the editor; locators remember their dimension.
* Cross-dimension locators: no needle, no Navigation Table redstone, Engineer's Goggles warning.
* "Get Locator" button in the Xaero waypoint manager, plus a greyed-out state and tooltip when you have no locator.

### 0.1.1
* The name field, X and Z fields now pre-show your current position, and `Tab` fills the focused field.
* Shift-summary tooltip styled after Create's own items.

### 0.1.0
* First release: two-state locator, editor GUI, Navigation Table support, Xaero map menu entries.
