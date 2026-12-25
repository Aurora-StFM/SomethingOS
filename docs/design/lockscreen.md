# Lock screen

![Tablet lock screen sketch, landscape and portrait](lockscreen-tablet.png)

## Layouts

- **Tablet, landscape:** two columns. Left: large clock, widget grid under
  it, with room for an expanded widget area below. Right: notifications.
- **Tablet, portrait:** one centred column. Large clock, widget grid, then
  notifications. The large clock stays large when notifications arrive.
- **Phone:** the familiar single-column style: large clock, widget row,
  notifications.

All three layouts share the same clock and the same widget grid.

## How to build it

- **Clock:** a lock screen clock plugin (the mechanism Pixels use for their
  clock styles). Confirmed against the 24.0 source: SystemUI ships a sample
  clock plugin app (`packages/SystemUI/customization/clocks/sample`) built
  as its own APK: a `ClockProviderPlugin` service for the
  `com.android.systemui.action.PLUGIN_CLOCK_PROVIDER` action, using
  `SystemUIPluginLib` and `SystemUIClocks-CommonLib`, platform-signed and
  privileged in `system_ext`. Ours follows it as `apps/SomethingClocks`
  (`org.somethingos.clocks`). User builds only load plugins from packages in
  SystemUI's `config_pluginAllowlist`, so an overlay in `rro/` adds ours.
  Most self-contained piece, so build it first. First face built: Serif
  (`SOMETHINGOS_SERIF`, Old Standard TT); it works on the Phone (1), and is
  the default face (`lockscreen_clock_id_fallback` in
  `rro/SomethingSystemUIOverlay`). Matched against NothingOS on the 4a Pro:
  digits set tight (letter spacing -0.05 em) with the colon as two
  small dots (`SomethingColonSpan`), sized to fill two thirds of the width,
  plain white unless a clock colour is picked; above it the date and the
  next alarm ("Mon 7 Dec  ⏰ 06:20") in the system UI font.
  Second face: Dot matrix (`SOMETHINGOS_DOT_MATRIX`), drawn by
  `SomethingDotClockView` rather than with a font: our own digit shapes on
  a 5 × 5 grid of dots that overlap sideways (columns 0.68 of a dot apart)
  and touch vertically, hours white and minutes at 55 % (faded as one
  layer), no colon. As on NothingOS each digit is only as wide as its dots
  (a 1 is narrow), digits are evenly spaced (0.75 of a dot) and the dots
  are 4.5 % of the screen width, so the clock keeps its size all day.
  - **Always-on display:** NothingOS keeps the large clock full size and
    moves it down (about 12 % of the screen height), sliding it back up on
    waking; the time is drawn as outlines (rings for the dot face).
    SystemUI's large clock element applies an anti-burn-in modifier that
    shrinks the clock, so `SomethingLargeClockLayout` provides its own
    element without it, and the face moves itself from
    `ClockAnimations.doze()`, drifting up to 8 dp each minute to spread
    burn-in. The dot face draws only the outline of its merged dots
    (filled in a layer, then a slightly smaller copy of each dot cut out).
  - Long-press "Customise lock screen" and changeable shortcuts are
    switched on in `rro/SomethingSystemUIOverlay` (both off in AOSP).
  - SystemUI sizes the large clock for its own narrow digits, so our text
    view shrinks the time to fit the width (`SomethingClockTextView`).
  - With the Compose lock screen, a clock can replace a lock screen region
    by providing an element with the same key and a higher `ElementSource`
    (`DYNAMIC` beats SystemUI's `STANDARD`). Our large faces replace
    `Region.Clock.Large` (`SomethingLargeClockLayout`) to put the clock
    centred near the top. The date sits above the time inside the clock's
    own view, so they move together. SystemUI's own region centres the clock
    vertically and only shows a date if a smartspace plugin is installed,
    which LineageOS doesn't have.
- **Layouts:** the Compose lock screen picks a layout in
  `LockscreenUpperRegionElementProvider` (`frameworks_base`): a narrow one
  for phones and a wide one for tablets (dual shade and a window of at least
  Android's "medium" size). Android's wide layout puts notifications in a
  left column and moves the clock into a right one as soon as a
  notification arrives, in both orientations. SomethingOS changes the wide
  layout for tablets (not desktop mode or split shade):
  - **Portrait:** one centred column in every state
    (`SomethingClockAbove_NotifsBelow`): the clock region at its own height
    at the top, then media and notifications at the notification panel's
    width. The large clock stays large. Clock faces that fill their region
    (not ours) are capped at half the screen height.
  - **Landscape:** always two columns, the clock on the left and
    notifications on the right (Android's desktop-mode layouts), so the
    clock doesn't move when notifications arrive.
  - **Which side notifications go on** isn't part of the lock screen
    layout: SystemUI decides it once for the lock screen list, pop-up
    notifications and the pulled-down notification shade
    (`ShadeModeInteractor.notificationStackHorizontalAlignment`, Dual Shade:
    left by default). SomethingOS sets it per orientation:
    - portrait tablets: centred, via our
      `somethingos_config_notificationShadeCentered` (true from
      `values-w600dp-port` in the `frameworks_base` fork, which adds the
      centred position);
    - landscape: the pulled-down shade keeps Android's sides (notifications
      left, Quick Settings right, as in the Quick Settings tablet sketch),
      but on the lock screen with no shade open notifications go on the
      right, beside the clock: `somethingos_config_lockscreenNotificationsOnEnd`
      (true from `values-w600dp-land` in the fork), used by the
      notification container and the lock screen's pop-up placement.
  - **Sizes** (from the sketch): 8 % of the screen height above the clock
    in both orientations, 32dp between the clock and the notifications in
    portrait, where the clock is as wide as the notifications (one column).
    In landscape the lock screen notifications sit 96dp from the right edge
    (`somethingos_lockscreen_notification_margin_end`). Notifications have their own width,
    `somethingos_notification_panel_width` in `frameworks_base`: 440dp on
    portrait tablets, 560dp in landscape (also the pop-ups and the
    pulled-down notification panel); Quick Settings stays 376dp.
  - **Full list, not "compact":** Android shrinks seen lock screen
    notifications into a row of icons unless
    `lock_screen_notification_minimalism` is 0, and treats an unset value
    as on. SomethingOS shows the full list: `SomethingDefaults` in the
    `frameworks_base` fork writes 0 once if the setting was never set
    (Settings can still switch to compact).
  - Phones keep Android's narrow layout: the large clock switches to the
    small one when notifications arrive. To check against NothingOS.
  - The widget grid sits under the clock (see [widgets.md](widgets.md)).
  - **Always-on display on LCD tablets:** the Tab S6 Lite has an LCD and no
    always-on display of its own. `rro/SomethingAodLcdOverlay` (added only
    by `products/somethingos_gta4xlveu.mk`) makes Android's **Always show
    time and info** switch (Settings > Lock screen) available, off by
    default. An LCD can't switch pixels off, so the panel stays on at the
    doze brightness: black shows as very dark grey and the battery drains
    faster than with the screen off.
  - Check portrait with AOD on: the large clock moves down on the always-on
    display (about 12 % of the screen height) and the notification icons sit
    just under its normal position, so they may overlap.
- **Widgets:** see [widgets.md](widgets.md).

## Clock faces

The user picks a clock face in a **Clock face** sheet (lock screen edit
mode, Cancel / Done at the top), with the lock screen previewed above it.
Based on NothingOS 5's options.

### Faces

| Face | Description |
| --- | --- |
| Serif | large high-contrast serif digits, date above (the default) |
| Rounded bold | heavy, rounded geometric digits |
| Info line | monospace text line: day, date and month in pills, the time with a block cursor, then temperature and weather condition |
| Dot matrix | large dot-matrix digits, with some dots dimmed for depth |
| Analogue | wide, oval watch face with fine tick marks and a red second hand |
| Thin | thin sans-serif digits with a small weather line below |
| Segmented | blocky digits built from square grid segments |
| Dot info | small dot-matrix time with date and weather lines below, in the dot font |
| Extended | very wide, bold rounded digits |
| Wireframe | thin, angular outline digits |
| Pixel | chunky rounded pixel-style digits |

### Options

- **Size:** large (expanded) or small (compact).
- **Alignment:** anchor the clock and notifications to the **centre** or the
  **left** of the screen. On tablets in landscape this applies within the
  left column.
- **Colour:** "default" (no tint) or one of a row of colours taken from the
  wallpaper, scrollable for more.

### Observed on NothingOS (4a Pro recording)

- The Clock face sheet: a sideways carousel of face thumbnails, then a row
  of four buttons (large / small size, left / centre alignment), then
  colours (none, white, then colours from the wallpaper).
- Some faces (e.g. Segmented, Wireframe) have an extra row of two styles
  and a **Dynamic clock transition** on/off option.
- **Expand widget area** (in the Widgets sheet) hides the clock face and
  shows a taller widget grid instead, with only a small "time  date" line
  at the top; the maintainer uses this day to day.
- On the always-on display the widgets are drawn as white outlines on
  black, and the clock face as thin outlines.

### How to build it

- All faces ship in one SomethingOS clock plugin; SystemUI's clock registry
  supports several faces from one plugin.
- The face carousel, size and colour choices map onto what the Wallpaper &
  style app's clock picker already offers for clock plugins (face list,
  size, colour from the wallpaper palette). Restyle it as the sheet above.
- **Alignment** isn't a stock option: it's a setting read by our lock screen
  layouts (see Layouts above). Built for the small clock line
  (`somethingos_lockscreen_small_clock_centred`, in the lock screen editor's
  Clock face sheet, see [widgets.md](widgets.md)).
- **Fonts:** every face needs an open-licence font or custom-drawn digits;
  none of Nothing's fonts can be used. The Dot matrix face does **not**
  use the same dot font as the Settings titles: its dots are spaced
  differently horizontally and partly overlap, so Doto doesn't match it.
  It needs another dot font or custom-drawn dot digits. The other faces
  need suitable OFL fonts, chosen when each face is built.
- Faces showing weather use the same weather provider as the widgets (see
  [widgets.md](widgets.md)).

## PIN entry

![Tablet PIN entry sketch, landscape and portrait](pin-entry-tablet.png)

- **Landscape:** the screen splits in two.
  - **Left:** the lock screen (clock and widgets) stays where it was, and it
    and the wallpaper are blurred.
  - **Right:** a lock icon, "Enter PIN" and the number pad.
- **Portrait:** the clock and widgets slide up and out of view, the
  wallpaper is blurred, and the lock icon, "Enter PIN" and number pad sit
  centred on the screen.

Sizes and proportions in the sketch are provisional.

### How to build it

- SystemUI 24.0's PIN screen ("bouncer") already has a side-by-side layout
  for large screens in landscape (`BouncerOverlayLayout.BESIDE_USER_SWITCHER`):
  the PIN pad on one side, and the user switcher or empty space on the
  other. We show the blurred lock screen in that other half instead.
- Portrait uses the standard centred layout; the clock and widgets sliding
  up is an animation on the lock screen side as the PIN screen appears.
- **Found on the tablet:** the blur is already on (`bouncer_ui_revamp` and
  `bouncer_ui_revamp_2` are enabled, read-only, in LineageOS 24.0), and the
  landscape pad already sits on the right half. What's missing is the clock
  and widgets: the lockscreen-to-bouncer transition fades the whole lock
  screen (`lockscreenFadeOutTransition`, `LockscreenElementKeys.Root`), and
  the blur only reaches the wallpaper behind SystemUI's window, so they'd
  need a blur of their own.
- **What hid them (logging builds):** while the PIN screen is open the clock
  and widgets stay composed, laid out and drawn, and the lock screen's alpha
  doesn't change. With the transition's fades skipped they stayed visible
  during the transition and vanished once it finished: the PIN screen's
  background (`BouncerColors.surfaceColor`, the shade panel colour over its
  scrim) is nearly opaque.
- **Built (tablets, smallest width 600dp+; phones unchanged):**
  - `FromLockscreenToBouncerTransition` doesn't fade or move the lock
    screen, the clock or the widgets; only the notifications fade.
  - The PIN screen's background (`Background` in `BouncerOverlay.kt`) is 40%
    as opaque.
  - `SomethingLockscreenLayout.bouncerProgress` follows the PIN screen
    opening (0 to 1, from the scene transition state), and
    `somethingBehindPin()` in `LockscreenUpperRegionElementProvider` applies
    it to the clock and widgets: landscape blurs them in place (up to
    24dp), portrait slides them up out of view and fades them.
  - Once the PIN screen was fully open, the whole lock screen still
    vanished: `LockscreenSceneLayout` (`LockscreenRootElementProvider`)
    sets the lock screen elements to alpha 0 whenever an overlay is fully
    shown above the lock screen. On tablets the PIN screen alone no longer
    counts. Found with the scene framework's debug outlines (`adb shell
    settings put global debug_stl_show_element_borders 1`, plus
    `debug_stl_element_filter`): the root was drawn, its children weren't.
- **Inverted layout** (Settings > Lock screen, the Settings fork; secure
  setting `somethingos_lockscreen_inverted`): mirrors landscape, with the
  clock and widgets on the right and the notifications, pop-ups and PIN pad
  on the left. Built: `SomethingLockscreenLayout` in the `frameworks_base`
  fork, read by the lock screen layout, the notification container and the
  pop-ups, and it sets the PIN pad side.
- The number pad is locked to the right in landscape for now (left with
  Inverted layout). Stock
  Android lets the user double-tap the empty side to move the PIN pad there
  for one-handed use; we disable that. Built: `SomethingLockscreenLayout`
  keeps `Settings.Global.ONE_HANDED_KEYGUARD_SIDE` on the right (Android's
  default is left) and `BouncerOverlayContentViewModel.onDoubleTap` ignores
  double-taps (`frameworks_base` fork).
- The blur uses Android's window blur, which depends on the device's GPU
  support. Check that it's enabled on the Tab S6 Lite; otherwise fall back
  to a dimmed, non-blurred lock screen.
