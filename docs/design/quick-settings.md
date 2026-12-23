# Quick Settings and notification shade

![Tablet Quick Settings sketch, landscape and portrait](quick-settings-tablet.png)

## Separate or combined

Like NothingOS 5, the user can choose how the shade works:

- **Separate:** swipe down from the top right for Quick Settings, from the
  top left for notifications. Two independent panels.
- **Combined (classic):** one swipe opens a single panel with both.

Behaviour per orientation:

- **Portrait:** follows the user's choice. In Separate mode, a sideways
  swipe swaps between the two panels, as in NothingOS; the arrow at the left
  edge of Quick Settings hints at this. Swiping down from the top left still
  opens notifications directly.
- **Landscape:** both panels open together, side by side, regardless of the
  setting. Notifications on the left, Quick Settings on the right.

In NothingOS the choice is in **Settings → Notifications → Notifications
and Quick Settings** (summary shows the current style): two illustrations
of the shade above two radio buttons, **Separate** ("Swipe down from the top
right to open Quick Settings. Swipe down from the top left to open
notifications.") and **Combined (classic)** ("Swipe down from the top of
your screen to access the classic panel that combines notifications and
Quick Settings."), then a "Looking for other settings?" card linking to
Quick Settings.

The two styles have **different Quick Settings layouts**:

- **Separate:** the layout below (tall volume and brightness sliders).
- **Combined (classic):** notifications open with a compact row of large
  tiles and the device card above them; expanding shows round small tiles,
  a **horizontal brightness bar** and a large media card, with the active
  apps pill, settings and power at the bottom. No tall sliders.

## Layout (Quick Settings panel, Separate)

From top to bottom:

1. **Media card:** album art, title, artist, output and play buttons.
2. **Large tiles:** pill-shaped 2×1 tiles with label and status (Wi-Fi,
   Caffeine), next to a 2×2 **device card** showing a Bluetooth device and
   its status, with page dots to swipe between devices.
3. **Small tiles and sliders:** round 1×1 tiles (airplane mode, hotspot,
   alarm, rotation) next to two tall vertical sliders: **media volume** and
   **brightness**.
4. **More tiles:** in portrait, the extra height shows more rows of tiles.

When there are more tiles than fit, the panel **scrolls**, as in NothingOS:
the header row (edit, active apps, settings, power) stays fixed at the top,
and everything below it, media card included, scrolls under it. Same in
both orientations.

The notification panel (left in landscape) has notification cards, with
round buttons at the bottom for notification history and notification
settings on the left, and Clear all on the right.

In **portrait Separate mode**, the notification panel on its own is a
**centred column**, the same width as the Quick Settings column: media
card, notification cards, then the history, settings and Clear all buttons,
as on NothingOS phones.

## How to build it

### What LineageOS 24.0 runs today

Checked on the Phone (1) with
`adb shell dumpsys activity service com.android.systemui | grep -i scene`:
`SceneContainerFlag enabled:false`, and `dual_shade` is disabled (it depends
on `scene_container`). So SystemUI runs the **legacy shade**
(`shade/NotificationPanelViewController.java`, header in
`shade/ShadeHeaderController.kt`) with the **Compose Quick Settings**
(`qs/composefragment/QSFragmentCompose.kt`; the old view-based QS is gone).

- Tiles, the brightness slider and the media card are Compose code in
  `qs/panels/` and friends, **shared** with the scene container. Restyling
  them carries over if we turn the scene container on later.
- The shade background and header are **specific to the legacy shade**; the
  scene container has its own (Compose) header. Work there would need
  redoing after a switch.

### Separate / combined: Android's dual shade

Separate needs the scene container. Both flags are read-only (set at build
time). LineageOS sets its own flag values for the `cp2a` release in
`vendor/lineage/release/` (an `aconfig_value_set` added to `cp2a`); the
build finds any `vendor/*/release/release_config_map.textproto`, so
SomethingOS can contribute its own values the same way. Tested on the Phone (1)
with both flags on: SystemUI works, and Android 17's own **Notifications &
Quick Settings** page appears under Notifications (Panels: Separate /
Combined (classic)), so the setting needs restyling, not building. Both
flags are now on in `release/aconfig/cp2a/com.android.systemui/`.

In the scene container, Quick Settings isn't `QSFragmentCompose`: the
single shade (Combined) uses the Quick Settings scene, Separate uses
`compose/features/.../qs/ui/composable/QuickSettingsShadeOverlay.kt`. The
tall sliders are provided there (Separate only); Combined keeps the
horizontal brightness bar, like NothingOS's classic style. The provider in
`QSFragmentCompose` only matters if the scene container is turned off.

LineageOS 24.0's SystemUI already has a **dual shade** mode
(`ShadeMode.Dual`): notifications and Quick Settings as independent panels,
opened depending on where you swipe down. It also has the user setting
(`Settings.Secure.DUAL_SHADE`) and a config value for whether that setting is
offered (`config_useDualShadeSetting`).

- It's gated behind build-time feature flags: `dual_shade` and the
  "scene container" SystemUI architecture it depends on. Turning these on is
  the first thing to test on the tab, since the scene container is a big
  internal change.
- The Separate / Combined page in Settings is a front end for the existing
  setting.
- **Landscape "both at once" is not built in.** Google deprecated the old
  side-by-side split shade under the scene container; only single and dual
  remain. We keep dual shade and change landscape so one swipe opens both
  panels side by side. The two panels already exist separately, so this is
  a contained SystemUI change.
- **Horizontal swipe between panels** in portrait: new gesture, SystemUI
  change.

### Tiles

- **Round 1×1 and pill 2×1 tiles:** Android 16+ already has icon-only small
  tiles and wide large tiles, resizable in edit mode. These are restyling.
- **Bluetooth card** (built, not yet tested: `SomethingBluetoothCard`):
  not a separate tile but the Bluetooth tile at card
  size. At 1×1 and 2×1 it's an ordinary tile; at 2×2 it pages through
  connected devices (name and battery, the same data as the Battery lock
  screen widget), Bluetooth status, then paired devices, in that order.
  Pages are changed by swiping up and down, with a vertical page
  indicator on the right edge (three dots, the current one a short pill).
  Device pages show the device's picture top left, its name (scrolling
  sideways when too long) and "53% battery" or "Saved" underneath; the
  status page shows the Bluetooth icon in a white circle and "On". Tapping
  any page opens the Bluetooth panel; holding a device page opens that
  device's details, holding the status page opens Connected devices.
  NothingOS only gave a "Saved" page to the Nothing Ear (a), not to the
  other paired devices (Sony WH-1000XM4, a speaker, a car), so it seems to
  pick Nothing's own accessories. SomethingOS can't do that; planned: saved
  devices that have a picture in their Bluetooth metadata (Fast Pair);
  connected devices without one show the icon for their kind of device.
- **Ringer tile** (built, not yet tested: `SomethingRingerTile` with spec
  `ringer`, wide face `SomethingRingerSelector`): new tile (LineageOS 24.0
  has none). 2×1: a pill with
  three positions, left to right silent, vibrate, ring; the current one is
  a white circle with its icon, the others dots. Tapping a dot or dragging
  the circle slides it there. 1×1: one circle; a tap cycles ring → silent →
  vibrate → ring, white for ring and dark for the other two. Each change
  briefly shows "Ring mode On" / "Vibrate mode On" / "Mute mode On" under
  the header. Holding either size opens Sound and vibration settings.
- **State text under the toolbar:** not just the ringer: most tiles (Battery
  Saver, Torch, Glyph torch…) briefly show "<tile> On/Off"
  when tapped, centred in small grey text in the gap under the toolbar
  (edit / active apps / settings / power) for about a second. Built
  (`SomethingTileFeedback`), not yet tested.
- **Header, toolbar, media card** (built, not yet tested): header without
  chips (larger clock, status icons and battery; then date and carrier);
  toolbar with an outlined edit pill, a grey "N apps are active" pill,
  security info, settings, power; media card in the tile colour with
  artwork, title, artist, output switcher and a plain play/pause icon.
  Modes already matched NothingOS.
- **Combined (classic) panel** (first pass, not yet tested): NothingOS shows
  the same free-form tiles without the tall sliders, in horizontal pages
  with dots and an edit pencil beside them, then a brightness bar, the
  large media card and the toolbar. Collapsed, the top rows of the same
  layout sit above the notifications. Done: free-form tiles without
  sliders, tiles before brightness, the brightness bar (the tall slider on
  its side); Android's page dots and pencil already match. Usable; left for
  later: the collapsed rows (still Android's quick row), the smaller
  NothingOS header in the expanded panel, and pages sized for 2x2 cards.
- **Notification expand button:** plain chevron and count, no pill (done).
- **Settings page:** both panel styles drawn side by side at the top, the
  chosen one bright (done, original drawings).
- **Small tiles are circles:** grid cells are square (row height = column
  width), so small tiles are round and wide tiles are pills.
- **Volume and brightness sliders:** brightness already exists in Quick
  Settings; both need the tall vertical style, and volume needs adding.
- **Media card:** Android's media player, restyled.

### Pop-up panels

Tapping into a tile (Bluetooth devices, Modes, Internet, audio output) opens
a pop-up card: rounded, centred title, simple rows, pill buttons at the
bottom. Android already shows these at a fixed width on large screens, so
they only need restyling. In landscape, anchor them over the Quick Settings
side rather than the centre of the screen, so they don't straddle both
panels.

## Progress

Order agreed: tiles, sliders and media card first (Compose, shared with the
scene container), then a test build with the scene container on, then the
header, background and Separate mode on whichever shade we keep.

Measured from NothingOS (Phone (4a) Pro, dark): page `#000000`, tiles
`#1B1B1B`, on `#FFFFFF` with `#111111` icons, off icons `#D0D0D0`, inactive
icon circle on wide tiles `#303030`, unavailable `#070707` with `#707070`
icons, media card `#2F302F`. Tiles 72dp tall with 22dp gaps; wide tiles
have a 56dp icon circle.

1. **Tiles** (`frameworks_base`, `somethingos/SomethingTileColors.kt`,
   hooked into `qs/panels/ui/compose/infinitegrid/Tile.kt` and
   `CommonTile.kt`; sizes in `shade_dimens.xml` and `dimens.xml`): round in
   every state, solid colours, wide tiles keep a dark pill with a round icon
   background. Confirmed on the Phone (1), dark and light.
2. **Tall sliders** (`somethingos/SomethingQsSliders.kt`, block in
   `qs/panels/ui/compose/infinitegrid/InfiniteGridLayout.kt`, provided from
   `qs/composefragment/QSFragmentCompose.kt`): media volume and brightness,
   one column wide and two tiles tall, beside the first four small tiles
   that start a row (or at the end if there are none). The grid can't span
   rows, so the four tiles and the sliders form one block four columns
   wide. The brightness bar is gone from Quick Settings (still in Quick
   Quick Settings). Confirmed on the Phone (1). Tapping the sun icon
   switches auto brightness; an "A" beside it shows auto is on.
   - While dragging brightness, NothingOS fades the whole shade except the
     slider. Android's brightness mirror does the same for its own bar but
     hides our slider and blocks touches, so it's off for now; do the fade
     with the header and background step.
3. Media card, Bluetooth device card, ringer and Modes tiles.
4. Header row (edit, active apps, settings, power) at the top.
5. **Full-screen Separate panels** (`compose/features/.../shade/ui/composable/OverlayShade.kt`):
   Android draws each Separate panel as a card over a translucent, blurred
   scrim. The scrim and the panel now share one solid colour
   (`somethingos_shade_background`: black in dark mode, `#F1F1F1` in light
   until measured), so the panels look full screen like NothingOS while
   Android's animation and gestures are unchanged. Not yet tested. Combined
   (single shade) still has Android's background.
6. **Sideways swipe between panels** (`NotificationsShadeOverlayActionsViewModel`,
   `QuickSettingsShadeOverlayActionsViewModel`): `Swipe.Start` on
   notifications opens Quick Settings, `Swipe.End` on Quick Settings goes
   back (not while editing). Confirmed working. These swipes use their own
   transition (`somethingos/SomethingShadeTransitions.kt`, registered in
   `scene/ui/composable/SceneContainerTransitions.kt`): the panels slide
   sideways with the finger. They must use `ReplaceByOverlay`: `ShowOverlay` with
   `hideCurrentOverlays` runs a closing and an opening animation instead of
   one overlay-to-overlay transition, so the slide never ran. The swipe-down split between notifications
   and Quick Settings is at the centre of the screen
   (`config_invocationGestureSplitRatio` 0.5, Android's is 0.75).
7. **Edit mode** (first step done, not yet tested:
   `SomethingEditTileGrid` in `qs/panels/ui/compose/infinitegrid/EditTile.kt`,
   used from `InfiniteGridLayout.kt`; remove badges on, no frame, our tile
   colours, add / reset / Save bar, add sheet from the bottom. Still to do:
   (sliders now done, not yet tested: `SomethingSliderCell` and
   `somethingToGridCellsWithSliders` in `qs/panels/ui/model/TileGridCell.kt`
   lay out the edit grid with the same block rule as Quick Settings; the
   top slider cell draws the whole two-row slider);
   show the tall sliders and the live tile look in edit mode, and let the
   sheet be dragged to full height). NothingOS edits Quick Settings in place:
   - The panel keeps its normal layout (media card, wide tiles, sliders,
     small tiles), dimmed slightly; each tile gets a small round badge to
     remove it. Tiles are dragged to rearrange.
   - Top bar: a round **+** button and a reset button on the left, a
     **Save** pill on the right (in place of the header row).
   - **+** opens a sheet from the bottom, "Tap or hold and drag to add,
     rearrange tiles", with the available tiles in a four-column grid of
     round icons with labels underneath; it can be dragged up to full
     height.
   Android's edit mode is a separate "Edit tiles" page (current tiles in a
   box, then available tiles grouped under Connectivity, Utilities…).
   Build on Android's edit-mode view model (`EditModeViewModel`, the
   drag-and-drop state in `qs/panels/ui/compose/`) and replace its layout.

## Free-form grid (NothingOS model)

NothingOS's Quick Settings (Separate mode) is a grid of **pieces in a fixed
order**, each placed in the first free space it fits, scanning left to
right and top to bottom from just after the previous piece (CSS grid's
sparse auto-placement). Checked against the Phone (4a) Pro: the placement
reproduces its layout exactly.

- **Tiles:** 1x1 circle, 2x1 pill or 2x2 card. The resize button cycles
  small -> wide -> card -> small. Most tiles can be cards; the ringer tile
  only switches between 1x1 and 2x1.
- **Sliders:** media volume and brightness, 1x2, fixed size, movable and
  removable like tiles.
- **Edit mode** keeps the live look and spacing. Each piece has a **−**
  badge (top start) to remove it and a resize badge (bottom end); drag to
  rearrange, other pieces make room.

Built in `frameworks_base` (`packages/SystemUI/src/com/android/systemui/somethingos/`):

1. **Model** (done): `SomethingQsLayout.kt` (sizes, placement, piece order,
   default slider position), `SomethingQsLayoutRepository.kt` (secure
   setting `somethingos_qs_layout`, JSON: `cards` = tile specs shown as
   2x2, `volume` / `brightness` = index in the tile list the slider goes
   before, -1 = default, -2 = removed; `brightnessFirst` = order when both
   share an index). Android keeps saving the tile order and which
   tiles are wide; a card is a wide tile listed in `cards`.
2. **Live grid** (done, not yet tested): `SomethingQsGrid.kt` lays the
   pieces out; `InfiniteGridLayout` uses it when the sliders are provided
   (Separate mode). Cards: `Tile(cardHeight = …)` with
   `SomethingCardTileContent` (icon top, labels bottom, 28dp corners).
3. **Edit mode** (done, confirmed on the Phone (1)): `SomethingFreeFormEditGrid` in
   `qs/panels/ui/compose/infinitegrid/EditTile.kt`: same grid, live tiles
   (`SomethingStaticTile` in `Tile.kt`, live tiles provided by the
   Separate panel as `LocalSomethingLiveTiles`), **−** and resize badges,
   long-press drag for every piece, removed sliders (index -2) back from
   the add sheet, reset clears `somethingos_qs_layout`. The add sheet is a
   NothingOS-style picker (`SomethingTilePicker`): a black sheet over the
   whole panel, a flat grid of round icons with names (app icon as a badge
   on tiles from apps), removed sliders first; dragging the handle down
   closes it. Tap adds at the end; hold and drag fades the picker and drops
   the piece where the finger lets go (a placeholder shows the spot). While
   anything is dragged, faint lines and a rounded frame show the cells.
   Holding a dragged piece near the top or bottom edge scrolls the grid.
4. **Cleanup** (done): the edit-grid slider block is gone;
   `EditTileListState` and `TileGridCell` match LineageOS again.

Test without edit mode: `adb shell settings put secure somethingos_qs_layout
'{"cards":["internet"],"volume":-1,"brightness":-1}'` shows the Internet
tile as a card (it must be wide first); `adb shell settings delete secure
somethingos_qs_layout` resets.

## Tablets

- **Panel width:** the floating Quick Settings and notification panels are
  376dp wide in both orientations (`shade_panel_width` in
  `rro/SomethingSystemUIOverlay/res/values-{sw600dp,w600dp,w720dp}`).
  Android's 474dp, capped at half the screen, gave 376dp in portrait on an
  800dp tablet but 474dp in landscape, so every square tile was about a
  quarter bigger in landscape.
- **Sides:** in landscape the pulled-down notifications are on the left and
  Quick Settings on the right, as in the sketch; in portrait notifications
  are centred. The lock screen puts its notifications on the right in
  landscape (see [lockscreen.md](lockscreen.md)).
