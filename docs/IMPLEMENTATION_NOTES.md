# Hide Ground Items — Implementation Notes

This document records the stable technical decisions and limitations behind the
plugin. It is intended to help maintainers understand why the implementation is
structured this way; it is not a complete user manual.

## Rendering limitation: item piles

RuneLite's public render callback does not provide a way to suppress one specific
`TileItem` inside an `ItemLayer`. A pile can contain several renderables, but the
callback's `drawObject` decision applies to the complete layer.

Returning `false` for a mixed pile would therefore hide visible items as well as
items on this plugin's list. The current workaround is:

1. Track ground items and their containing item layers as items spawn, despawn, and
   are encountered by the render callback.
2. Suppress the complete layer when it contains a hidden item.
3. Redraw the non-hidden models from that layer in `HideGroundItemsModelOverlay`.

This preserves the separate hidden/visible behavior and the normal game-world menu
interactions. The replacement models are an approximation of the client renderer,
so lighting, shading, polygon ordering, and occlusion can differ slightly. Mixed
piles cost more to render because model vertices and faces must be projected and
drawn manually.

The redraw uses the earliest public overlay layer available, `ABOVE_SCENE`. RuneLite
does not expose a supported below-NPC or below-world-object layer, so replacement
items can appear above NPCs, multicannons, rocks, or other scene decorations in
some situations. Fixing that would require a lower-level renderer hook outside the
supported plugin API.

Within that layer the models use the lowest overlay priority, so Ground Items labels and
other scene overlays draw on top of them. The boundary editor and reveal controls live in
`HideGroundItemsControlsOverlay` at the default priority so they are not pushed underneath.

The redraw must skip faces with a transparency of 254 or 255. Many item models (potions,
for example) contain an invisible black quad that enlarges their click area; drawing it
produces a black square under the item. Partially transparent faces are drawn with alpha,
and textured faces use the texture's average colour because their own colour values only
hold a light level.

## Performance

- Ground items are tracked through spawn/despawn events and maintained collections;
  the overlay does not scan the entire scene every frame.
- The model overlay only redraws visible items from layers that contain a hidden item.
- Search is debounced, the item catalog is built lazily, and search results are cached
  for the session.
- Hidden-item membership uses in-memory ID sets for fast rendering and filtering.
- Polygon rasterization happens when a boundary changes, not during every frame.
- Tile hover resolution uses RuneLite's selected scene tile and a bounded nearby search
  during mouse movement rather than projecting every tile in the scene each time. The
  exhaustive scene search is reserved for the click itself, where the actual canvas
  coordinates are used to avoid committing a stale selected tile. This is important
  because the old fallback could cause a visible client hitch when the camera pitch
  changed.

Mixed piles and large numbers of manually redrawn models are the unavoidable main
performance cost. Any future optimization should preserve the pile-specific behavior
and avoid per-frame scene scans.

## Search and item data

- Search supports item names and exact numeric IDs.
- Search results are ranked for relevance and limited to a practical result count.
- Search and Hidden/Profile lists can group noted, duplicate, and game-mode variants by
  normalized display name. Sequential IDs are represented as ranges and other IDs as
  comma-separated values when IDs are displayed.
- Grouping is enabled by default, but the underlying hidden IDs remain individually
  stored and authoritative.
- Item definitions and icons may not be ready at every lifecycle point. A missing icon
  or metadata lookup must fall back to the stored ID and must never prevent the rest of
  a list from rendering.
- Search results are always filtered against the current in-memory hidden set when
  rendered. Asynchronous searches must not reintroduce an item added by right-click or
  another tab.

## Ground Items integration and labels

Ground Items is optional and is not required for core model hiding. When available,
the plugin can read its configured name patterns, including wildcard patterns, to
identify overlapping highlighted items.

The integration is defensive: missing, disabled, or changed Ground Items behavior
must not break core hiding. Integration state is cleared when it cannot be read, and
temporary label changes are restored when this plugin shuts down or disables them.

Ground-item labels remain a separate concern because Ground Items owns their drawing.
This plugin can request label suppression only through the explicit label option and
warning. Hiding a model alone cannot guarantee that another plugin will stop drawing
its label.

The **Reveal hidden items hotkey** uses RuneLite's `Keybind`/`HotkeyListener` pattern
and defaults to `Ctrl+Shift+Z`. While held, the plugin bypasses its hiding predicate so all
tracked ground-item models and labels are rendered, including items hidden by Hide All,
the global list, or active profiles. The model overlay also draws a per-item `+` or `-`
control. Only those controls are consumed by the mouse listener; `+` and `-` update the
global hidden-item list through the existing persistence path. Profile-specific lists
are intentionally excluded because an item click does not identify which active profile
or boundary the user intends to edit. Setting the hotkey to Not set disables this mode.

## Profiles and persistence

- Global hidden items and profile-specific hidden items are separate data sets.
- The effective hidden set is the union of the global list and every active profile's
  list. Multiple profiles may be active at the same time.
- A newly created or imported profile is enabled after a successful save/import.
- Editing an existing profile preserves its current active state.
- Profile edits autosave after roughly 900 ms of inactivity. Name, region, item, and
  completed boundary changes share the same debounce timer, so rapid typing or tile
  work does not produce one configuration write per event. The editor keeps a `Done`
  action only for leaving edit mode; it is not a second save operation.
- Profiles are stored as JSON through RuneLite's account/profile-aware configuration
  path. Profile names are validated and duplicate names require explicit handling.
- The Profiles tab supports clipboard JSON import/export, profile editing, item
  grouping, boundary editing, confirmation before deletion, and moving the global
  Hidden list into the current draft.
- While editing an active profile, the editor's **Show profile hidden items** toggle can
  temporarily show items that profile would hide. It is enabled by default, applies only
  to the edit session, is not persisted, and does not override global hiding or any other
  active profiles.
- Configuration reset restores preference defaults but intentionally does not erase the
  user-owned hidden-item list.

The stored configuration remains local to the RuneLite data/profile environment. A
reinstall on the same machine normally retains settings if the RuneLite profile is
preserved, but a new computer or reformat requires migrating the `.runelite` directory
or using a supported profile/cloud migration. JSON export is the portable backup path.

## Boundary selection

Profiles can be unrestricted, limited by packed 64x64 Region IDs, or limited by saved
world-tile boundaries. Region IDs are packed with:

```text
((x >> 6) << 8) | (y >> 6)
```

The editor has two explicit drawing modes:

- **Tiles**: click to toggle individual tiles; Shift-click two tiles to fill a rectangle.
- **Polygons**: click vertices and click the first vertex to close the polygon. A live
  line follows the cursor from the last vertex so the next click target is visible before
  it is committed.

Enter or the active mode's Finish button commits selection. Escape or Cancel abandons
the in-progress selection. Clicking a selected tile again toggles it off. Right-click
is intentionally left to RuneLite's normal camera/menu handling instead of being
intercepted by the editor. Left-button press, drag, release, and completed-click events
are consumed while drawing so a tile gesture cannot also become normal game-world input.
The other drawing mode is disabled while one mode is active so tile clicks and vertex
clicks cannot be confused.

The in-game overlay uses compact mode-specific instructions and translucent yellow
previews. The overlay is deliberately above the scene because the public API does not
provide a supported below-NPC depth layer.

Interactive polygons are rasterized into concrete tile coordinates when successfully
finished, so normal saved selections do not depend on retaining vertex-only editing
state. Imported or legacy polygon data may remain in the portable format until it is
edited and successfully flattened. Rasterization includes polygon interiors, vertices,
and tiles touched by polygon edges so diagonal boundaries do not leave gaps.

This is manual marking/editing only. It does not choose locations, predict mechanics,
send game actions, or resize game-world click zones outside the user's explicit edit
session.

### Boundary input and camera regression lessons

The boundary editor had several tempting approaches that proved unsafe or unreliable:

- Reading `Scene`, `Tile`, `WorldView`, or projection data directly from AWT mouse
  callbacks races the RuneLite client thread. It can produce pitch-sensitive visual
  hitches and apparent camera movement.
- Projecting every scene tile on every mouse move is too expensive and can make the
  client appear to jump when the cursor enters the game canvas.
- `getSelectedSceneTile()` can lag behind the actual mouse press, so using it alone can
  commit a vertex on the previous tile.
- Consuming only `mousePressed` is insufficient. RuneLite dispatches separate pressed,
  dragged, released, and completed-click events; an unconsumed event can still become
  normal game-world input.
- Diagnostic logging must not call client-thread-only methods such as an actor's
  `getWorldLocation()` from the AWT thread. The logger itself can throw and interrupt
  input handling.

The stable pattern is:

1. The AWT listener captures only the mouse coordinates and immediately consumes
   left-button press, drag, release, and completed-click events while editing.
2. All scene/tile resolution and boundary mutation runs through `ClientThread`.
3. Hover coordinates are coalesced so only the latest mouse position is resolved on
   the client thread instead of building an unbounded queue.
4. A click resolves from its actual canvas coordinates. The selected tile and bounded
   nearby search are used first; the exhaustive fallback is click-only and never runs
   for ordinary mouse movement.
5. Camera diagnostics are sampled only on the client thread and compare camera X/Y/Z,
   pitch, yaw, and their targets. A Z-only change is not evidence of a north/south
   camera pan; X/Y or yaw changes are the relevant horizontal-camera indicators.

This threading and event-consumption arrangement should be preserved when changing the
tile or polygon editor. Any future input refactor must retest both drawing modes at
different camera pitches, including the first click after the mode button is pressed.

## UI lessons

- Search, Hidden, and Profiles are separate tabs so persistent lists do not compete with
  search results.
- The global Search and Hidden lists stay in separate tabs even though a profile's item
  list is usually smaller. Global lists can grow substantially and stacking both would
  waste panel height and introduce competing scroll areas. Profile editing is the
  exception: search results and the current profile items are shown together because
  the user is actively transferring items between those two lists. The two sections
  share the editor space with independent scroll containers.
- The primary Search and Hidden tabs represent the permanent global list. Profiles are
  named, optional presets; a profile without regions or tile boundaries is explicitly a
  Global profile, while bounded profiles are scoped to their configured regions, tiles,
  or polygons.
- Profile scope is communicated with a subtle underline: dark blue for Global and green
  for any scoped profile, including profiles combining regions with tile or polygon
  boundaries. Exact boundary details remain available in the tooltip.
- Profile editing may remain available after the user has logged in once and later
  returns to the login screen, because RuneLite retains the account configuration key.
  Before the first login, account-specific profiles cannot be loaded reliably. Boundary
  drawing remains disabled until the game is logged in.
- The global Hidden list and active profile IDs must remain separate. The effective
  runtime set is their union, but only global IDs may be persisted as the global list;
  never use the effective union as pending global configuration data.
- Hide-all and hide-listed modes are mutually exclusive. Adding an item to either the
  global list or a profile enables hide-listed mode so newly added items do not appear
  ineffective because the selective mode was left off.
- Empty search fields show a small, non-persistent set of popular item suggestions in
  both the main Search tab and profile editor. Suggestions are not defaults and should
  use RuneLite `ItemID` constants rather than hardcoded IDs.
- The panel follows the shared RuneLite dark palette, compact spacing, white primary
  button text, semantic blue/green/red actions, and an orange active-tab underline.
- Buttons use concise labels that must remain fully visible; tooltips carry detail.
- Fixed row heights, explicit left alignment, and controlled scroll containers prevent
  empty searches and asynchronous list changes from stretching rows or creating
  unnecessary scrollbars.
- Long warnings wrap within the panel width. Horizontal scrolling is not used as a
  substitute for a responsive layout.
- Destructive actions such as clearing boundaries and deleting profiles require
  confirmation. Routine successful deletions do not need a redundant status message.

## Public-plugin maintenance

Keep this document focused on stable implementation facts, public limitations, and
maintainer guidance. Temporary debugging history, personal test data, private profile
JSON, and speculative ideas belong outside the public repository. Update this file when
behavior or an important architectural limitation changes, and keep user-facing setup
instructions in `README.md`.

## RuneLite and Plugin Hub constraints

The implementation must remain Java 11 compatible and follow the shared RuneLite and
Plugin Hub rules. In particular, avoid reflection, native access, injected input,
external processes, unsupported file/network behavior, and forbidden gameplay helpers.
Rendering and UI changes must not move or resize game-world click zones. A successful
Gradle build verifies compilation and tests only; in-game rendering and interaction must
be confirmed manually by the user.
