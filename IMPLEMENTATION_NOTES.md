# Hide Ground Items — Implementation Notes

This document records the important lessons and design decisions from building the plugin.

## Rendering limitation: item piles

RuneLite's public render callback does not provide a way to suppress one specific `TileItem`
inside an `ItemLayer`. A ground-item pile can contain several renderables, but the callback's
`drawObject` decision applies to the complete layer.

As a result, returning `false` for a pile hides every item in that pile, including items that
are not on this plugin's hidden list. This is not suitable for the plugin's intended behavior.

The current workaround is:

1. Track ground items and their containing item layers as items spawn, despawn, and are seen by
   the render callback.
2. Suppress the complete layer when it contains a hidden item.
3. Use `HideGroundItemsModelOverlay` to redraw the visible models from that layer manually.

This allows hidden and visible items in the same pile to be treated separately while retaining
the original game-world interaction behavior. The manually redrawn models are an approximation
of the client renderer, so their lighting or shading can differ slightly from ordinary models.
The overlay applies a small brightness correction to reduce the darker appearance.

The replacement models are drawn by a normal RuneLite overlay after the scene's model rendering.
`OverlayLayer.ABOVE_SCENE` is the earliest standard overlay layer; RuneLite does not expose a
public overlay layer that draws below NPCs, players, or scene objects. Moving this overlay to
`UNDER_WIDGETS` or another later layer cannot solve NPC occlusion and would make the redraw later
in the frame. Correct depth ordering would require a lower-level renderer hook that is not part
of the supported plugin API. The same limitation is visible when a redrawn ground item overlaps
objects such as dwarf multicannons, rocks, or other world decorations.

## Why the overlay is deliberately lightweight

The replacement overlay runs during rendering, so it must avoid scene-wide searches and other
expensive work each frame. Ground items are tracked in collections maintained by spawn/despawn
events and the render callback. The overlay only redraws visible items belonging to layers that
contain at least one hidden item.

The renderer still has an unavoidable cost for mixed piles because it projects model vertices
and fills model faces manually. Large numbers of mixed piles can therefore cost more than the
normal rendering path.

## Search and item data

- The item catalog is built lazily on the first search and cached for the session.
- Typing is debounced before searching to avoid starting work for every keystroke.
- Hidden-item membership uses an in-memory ID set for fast lookups.
- Search and Hidden tabs can group variants by normalized display name. Sequential IDs are shown
  as ranges, while nonsequential IDs are shown comma-separated.
- Grouping is configurable and enabled by default. Disabling it exposes each ID independently.
- Existing hidden IDs remain stored individually, even when the UI displays them as a group.

## Ground Items integration

Ground Items is an optional integration, not a required dependency for the plugin's core hiding
behavior. When enabled, the plugin:

- Detects whether Ground Items is currently active.
- Reads its configured item name patterns when available.
- Supports Ground Items wildcard matching through RuneLite's matcher.
- Clears integration state if Ground Items is unavailable or throws while being read.
- Restores label settings when the plugin is disabled or unloaded.

The plugin's own hiding behavior must continue to work if Ground Items is not installed, is
disabled, or changes its configuration format.

## Label behavior

Ground-item labels are primarily controlled by the Ground Items plugin. This plugin can request
that Ground Items suppress its labels, but doing so temporarily changes Ground Items configuration
and therefore has an explicit warning. Hidden models and labels are separate concerns; hiding a
model does not automatically guarantee that another plugin will stop drawing its label.

## UI lessons

- Search and Hidden content use separate tabs so search results do not compete visually with the
  persistent hidden-item list.
- The sidepanel uses RuneLite's dark color scheme and an orange selected-tab underline.
- A small outer margin and separator keep the controls, tabs, and lists visually distinct.
- Swing layout alignment and maximum-size defaults can cause controls to stretch vertically or
  become centered unexpectedly. Fixed row heights and explicit left alignment are intentional.
- Search results are refreshed after additions and after removals from the Hidden tab.

## Configuration and persistence

Runtime toggles are persisted through RuneLite's configuration system. The hidden ID list is
preserved when plugin configuration is reset because it is user data rather than a display
preference. Configuration keys are not silently renamed; legacy label configuration is handled
explicitly where migration is needed.

### Regression lessons from grouped-item work

Two implementation mistakes caused a particularly confusing failure: an item disappeared from
Search, but the Hidden tab appeared empty.

1. The grouped Hidden-row renderer performed extra item metadata lookups while rebuilding Swing
   rows. A lookup that was not ready during client initialization could abort the refresh before
   any rows were displayed. A sidepanel refresh must not depend on optional or not-yet-loaded
   metadata. Use the stored ID as a safe fallback, check nullable results, and never allow one
   row's icon or metadata to prevent the rest of the list from rendering.
2. Hidden IDs are written asynchronously. A configuration-change event can arrive while an
   older persisted value is still visible to the reader. Applying that stale value directly can
   erase the newer in-memory list. Local add/remove operations must update the in-memory set
   first, and persisted configuration events must not replace it until the matching value has
   arrived. Startup and genuine external configuration changes can still load the saved list.

The safer pattern is:

- Keep the authoritative hidden IDs in an immutable in-memory set.
- Update that set synchronously when the user adds or removes an item.
- Rebuild the Hidden tab from that set, not from a delayed configuration read.
- Persist the serialized set asynchronously.
- Treat matching configuration events as confirmation; ignore stale events while a local write
  is pending.
- Keep Swing refreshes on the EDT and revalidate the list's content container after changing
  row visibility or children.
- Test all mutation paths, not just name search: numeric ID search, name search, grouped mode,
  individual mode, right-click add, removal, tab switching, and restarting the client.

### Further search and panel lessons

- Search results must always be filtered against the current in-memory hidden-ID set when
  they are rendered. A previously completed asynchronous search can otherwise put an item
  back into the visible results after a right-click add or removal.
- In grouped mode, one displayed name represents every matching variant ID. Adding one
  variant intentionally hides the whole displayed-name group, and the group must disappear
  from Search immediately. Removing a group must refresh Search so it can return without a
  client restart.
- Search can optionally retain hidden entries and show a red `-` action for removal through
  `removeHiddenItemsFromSearch`. The option defaults to enabled, preserving the simpler list
  for users who only want to add items. When disabled, Search becomes an add/remove manager and
  the two modes must share the same grouping and ID semantics.
- Numeric searches are exact ID lookups first, then use the matching item's display name to
  resolve the configured grouping behavior. The ID remains authoritative even when the UI
  hides IDs or chooses an unnoted variant as the representative icon/name.
- Item definitions and icons are not guaranteed to be ready at every lifecycle point. A null
  item image or unavailable metadata must be handled per row; it must never abort construction
  of the entire Hidden tab. The stored ID is the reliable fallback.
- Keep the Search field and controls outside the results scroll pane. The Hidden tab can have
  its own scroll pane, but adding or removing rows requires revalidate and repaint on the
  Swing event dispatch thread to prevent transient oversized scrollbars and stretched rows.

### Icon assets

- RuneLite Plugin Hub uses a repository-root `icon.png`; the runtime sidepanel uses a
  plugin-specific classpath resource. Both use the same optimized 48x48 PNG so the icon remains
  consistent between the two surfaces.
- Runtime icons must not use a generic classpath filename such as `icon.png`, because resource
  names can collide with other plugins. Load the packaged asset with
  `Class.getResourceAsStream()` and retain a small startup-safe fallback if the resource is
  missing.
- The icon should use one bold silhouette and tight transparent padding. Fine details that look
  good at 48x48 become unreadable at sidepanel size; a bright gold ground item, strong outline,
  and vivid red concealment slash provide enough contrast against RuneLite's charcoal toolbar
  without resembling a generic visibility toggle.

### Portability and backup

- The hidden-item IDs are stored through RuneLite's configuration manager under the plugin's
  config group; they are not stored in the plugin JAR or a separate project file.
- Removing and reinstalling the plugin on the same machine normally preserves the setting as
  long as the local RuneLite profile remains intact. Resetting the plugin configuration is a
  separate operation and intentionally does not clear the hidden-item list.
- A reformat or new computer removes the local copy. Signing into the same RuneLite account by
  itself is not a guarantee that third-party plugin settings will be restored. RuneLite's
  documented reliable migration is copying the complete `.runelite` directory with the client
  closed; profile cloud sync can be used, but its coverage should be confirmed rather than
  assumed for Plugin Hub settings.
- If the list becomes important to a user, provide or document a backup/export path before
  treating cloud sync as the only copy. Any future export must use a user-initiated file chooser
  or a file inside RuneLite's allowed data directory.
- Paint Overlays is the model for account-specific data: it scopes its larger paint payloads
  beneath `ConfigManager.getRSProfileKey()` and reloads them on RuneScape-profile changes. The
  hidden-item list now follows the same pattern. A legacy global list is read once and migrated
  into the active RuneScape profile, while additions made before login remain in the temporary
  global location until a profile becomes available.
- The Barrows Sarcophagus Memory and Barrows Tunnels Kill Tracker plugins also use
  `getRSProfileConfiguration()` and `setRSProfileConfiguration()`, so their remembered state is
  profile-aware. Face Swap's ordinary selections and settings use standard config keys, while
  its custom head image store is local under `.runelite/face-swap`; those values should not be
  described as fully portable without migrating the files or adding profile-aware storage.
- For future plugins, classify data before choosing storage: UI preferences may be global, but
  account-specific memories, lists, drawings, and history should use RuneLite's RS-profile
  configuration APIs and reload on `RuneScapeProfileChanged`.
- Reset handlers should explicitly write non-false defaults for boolean options when the Config
  panel must update immediately. Unsetting a key correctly restores the Java default at read
  time, but can leave a visible checkbox stale during a pre-login reset.

### Saved hidden-item profiles

- Saved profiles are a named map of hidden-item ID sets stored as one JSON value under the
  active RuneScape profile. They intentionally do not include hide/label/third-party toggles.
- The Profiles tab is usable for save, load, and delete operations. Profile names are trimmed
  and capped at 32 characters, and saving before login is blocked because no RuneScape profile
  key exists yet.
- Loading a profile updates the same in-memory hidden-ID authority used by direct additions and
  persists the active list through the normal profile-aware path. This keeps rendering, Search,
  the Hidden tab, and profile loading on one state model.
- Profiles accept optional comma-separated region IDs. They do not automatically switch profiles
  based on location, but once a profile is active its region IDs constrain where that profile's
  item IDs apply; tile and polygon boundaries use the same rule.
- Profile editing uses a draft set. Profile Search reuses the cached catalog, debounce, grouping,
  ranking, and icon rendering, but its `+` and `-` actions modify only the draft. Save commits the
  draft; Cancel discards it. Global Search continues to modify only the global hidden set.
- Profile activation is additive: the effective hidden set is the union of the global list and
  the active profile's list. Only one profile can be active at a time, and deactivating it
  restores global-only behavior.
- RuneLite region IDs are packed as `((x >> 6) << 8) | (y >> 6)`. In the Araxyte screenshot,
  the active map-region coordinate `(57, 153)` corresponds to region ID `14745`; the visible
  loaded footprint includes `14744`, `14745`, `14746`, `15000`, `15001`, and `15002`. A future
  automatic rule should use the current `WorldView` map-region set rather than assuming one ID
  covers the whole area or hardcoding a coordinate from one screenshot.
- Do not ship a developer's personal hidden-item list as a built-in profile. If demo templates are
  added later, they should be clearly opt-in, documented as examples, and based on a deliberately
  curated list rather than whatever happens to be in the author's current profile.

### Profile import and future region rules

- The current profile data is intentionally account-scoped. Profile import is provided through
  the Profiles tab's white `+` button, which opens a paste dialog rather than requiring a file
  browser. Export is shown as a copyable JSON dialog per profile; neither path uses network
  requests or arbitrary file paths.
- A portable profile should have an explicit version and contain only validated plugin data, for
  example. Format 1 remains accepted for profiles that only contain IDs and regions:

  ```json
  {
    "format": 1,
    "name": "Araxyte",
    "hiddenItemIds": [995, 21394],
    "regionIds": [14745]
  }
  ```

- Import must validate the schema, item-ID and region-ID ranges, profile-name length, and list
  sizes. Importing an existing profile should require confirmation. Export is a user-initiated
  copy/paste operation rather than an arbitrary file write.
- Imported profiles are written immediately to the active RuneScape-profile configuration, so
  the pasted JSON is not session-only. The Profiles tab also exposes an Araxytes demo button only
  when RuneLite's injected `developerMode` flag is true; it cannot appear in normal Plugin Hub
  use and it asks before overwriting an existing profile.
- `14745` is the packed region ID corresponding to the Araxyte screenshot's highlighted World
  Map Location. It is a sensible first region rule, but it should not be assumed to describe the
  entire area until the boundary is checked. If the area crosses a 64x64 region boundary, store
  multiple region IDs. A future collector can display the current `WorldPoint.getRegionID()` and
  allow adding it to the profile.
- The precise RuneLite term for `14745` is a packed Region ID. A Region is 64x64 world tiles and
  contains 8x8 chunks; Scene coordinates are local to the loaded scene, and a Chunk ID describes
  a smaller 8x8-tile unit. The Profiles editor labels the field `Region IDs` and provides a small
  `+` button that appends the current player's packed Region ID without replacing existing IDs.
- Developer Tools' `Map regions` values are region-grid coordinates, not a separate hidden zone
  identifier. Convert `(regionX, regionY)` to the packed ID with RuneLite's standard formula.
  For finer boundaries than a full region, use world-tile rectangles or polygons later; do not
  invent a second kind of zone ID.

### Global versus profile-specific hidden items

- The Araxyte list shown in the reference image is a good example of data that should remain
  separate from the global hidden list. A player may always want to hide certain clutter, while
  wanting additional drops hidden only during Araxyte tasks.
- The safest effective-list rule is a union: `globalHiddenItemIds` are always hidden, and the
  active profile's IDs are added while that profile is active. Switching profiles must never
  remove global items from the effective list.
- The UI should make the scope explicit. Global items and profile items should not silently share
  one editable list; future controls should indicate whether an add/remove affects Global or the
  active profile.
- A later advanced option could allow a profile to replace the global list, but additive profiles
  are the safer first implementation because they preserve current behavior and prevent an
  accidental profile switch from making permanent preferences visible again.

- The Hidden tab must show `globalHiddenItemIds`, not the effective union used by rendering. Items
  supplied by an active profile are controlled by that profile's toggle and boundary, so displaying
  them as ordinary global rows creates misleading `-` actions and suggests they are permanent.
- Creating a new profile from the Profiles tab starts with an empty item set and empty boundary.
  It must not copy `hiddenItemIds`, because that value is the effective rendering union and may
  include the currently active Araxytes profile. The creation controls are kept behind a green
  `+` so the profile list and editor have more room; profile editing still exposes per-item `-`
  actions for removing IDs from the draft.
- Reopening an existing tile/polygon boundary with the same selector button rehydrates its yellow
  preview. In that edit session, normal clicks toggle individual highlighted/unhighlighted tiles,
  while right-click removes a tile. Existing polygons are flattened to explicit tiles only when a
  user edits them; reopening and saving without changes preserves the compact polygon vertices.
- Profile Search `+` and Profile items `-` actions stay right-aligned like the Search and Hidden
  tabs. Profile rows use a narrower display label with the full item name in the tooltip so the
  controls remain reachable in the narrow sidepanel.
- Profile Search and Profile items share the same grouping setting. Adding a grouped name may
  include several IDs, but the Profile items tab renders those IDs as one grouped row with one
  remove action. Profile scroll views track the viewport width so right-aligned actions are not
  clipped by the narrow sidepanel.
- While a profile draft is open, the Search and Hidden tabs are disabled and display a tooltip
  directing the user to Save or Cancel first. This prevents global-list actions from mutating or
  replacing a profile draft while the shared search renderer is pointed at the profile draft.
- A bounded profile must use the ground item's own `ItemLayer` world location when deciding whether
  to hide it. The render callback may encounter a `TileItem` before its layer has been tracked; if
  that case falls back to the player's location, every matching item ID in the loaded scene can be
  hidden while the player stands inside the profile region. The safe fallback for a bounded profile
  is to leave that item visible until its tile location is known.
- A built-in Araxytes example could use the screenshot's curated names, but the portable form
  should contain verified item IDs rather than relying only on display names, since names can map
  to noted, variant, or duplicate-ID entries.

### Profile boundary and tile selection

- Profiles now keep boundary data separate from their item-ID map. An active profile can be
  unrestricted, limited by one or more packed region IDs, limited to individual world tiles, or
  limited by saved polygons. These rules are additive: a tile matches when it is in any configured
  region, explicit tile, or polygon.
- The profile editor's `Select tiles` button starts an explicit in-game edit mode. Normal game
  clicks are untouched until this mode is active; while active, canvas clicks are intentionally
  consumed so an edit click cannot accidentally walk, attack, or interact with an object. Enter or
  the panel's `Finish` button commits the draft boundary, while Escape, focus loss, or the panel's
  `Cancel` path abandons the in-progress selection.
- Controls favor polygon editing because it is the most useful precise boundary: a normal left-click
  adds polygon vertices, clicking the first vertex closes a polygon, Ctrl-click toggles one tile,
  and Shift-clicking two tiles fills the rectangle between them. Enter also closes any open polygon
  before finishing. Right-click removes a selected tile. The overlay uses
  translucent yellow tile fills and a bright hover/vertex outline so the mode is visible in-game.
- The JSON import shape is format 2 and remains backward-compatible with format 1. New optional
  fields are `tiles`, containing `{ "x", "y", "plane" }` objects, and `polygons`, containing
  arrays of the same vertex objects. Imported values are range-checked and size-limited before
  they are saved to RuneLite's profile-aware configuration. Example:

  ```json
  {
    "format": 2,
    "name": "Araxyte tiles",
    "hiddenItemIds": [199, 554],
    "regionIds": [14745],
    "tiles": [{"x": 3706, "y": 9821, "plane": 0}],
    "polygons": [[
      {"x": 3700, "y": 9815, "plane": 0},
      {"x": 3710, "y": 9815, "plane": 0},
      {"x": 3710, "y": 9825, "plane": 0},
      {"x": 3700, "y": 9825, "plane": 0}
    ]]
  }
  ```
- Polygon vertices are stored as the portable source of truth. The yellow preview rasterizes
  small polygons only for display; it does not persist thousands of generated tile entries. Large
  selections are bounded to protect the client from an accidental huge edit.
- This is manual marking/editing, not an automation feature. It does not choose locations,
  predict game events, send game actions, or alter world click zones outside the user's explicit
  selection session. The selection overlay is deliberately above the scene because RuneLite's
  public overlay API does not expose a general below-NPC depth layer.

## RuneLite and Plugin Hub constraints

The implementation must remain Java 11 compatible and avoid reflection, native access,
injected input, external processes, and direct file/network behavior outside RuneLite's allowed
APIs. Rendering and UI changes must not move or resize game-world click zones. In-game behavior
must be verified manually; a successful Gradle build only verifies compilation and automated
tests, not client rendering or interaction behavior.
