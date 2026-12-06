# Volume panel

## Position

The panel appears **next to the physical volume rocker**, and stays on the
same side of the screen when the tablet is turned 180°:

- In each orientation (portrait or landscape), the panel sits on the edge
  where the rocker is when the device is held the normal way up.
- Turned 180°, the rocker is physically on the opposite side, but the panel
  stays where it would have been, so its position on screen never changes
  within an orientation.

## Styling

Based on NothingOS 5.

**Collapsed** (what appears when pressing the volume buttons):

- A round **ringer mode** button on top (ring / vibrate / mute); tapping it
  cycles through the modes.
- Below it, a tall dark **pill slider** for the active stream. The track is
  a column of dots; the filled part is a solid white bar. The stream's icon
  (e.g. a music note) sits at the bottom of the bar.
- A **‹** chevron at the bottom of the pill expands the panel.

**Expanded:**

- The ringer modes become a horizontal pill of three buttons (mute,
  vibrate, ring) with the active one highlighted.
- Below, a card with **one tall dot-track slider per stream** side by side
  (media, alarm, notification, ring/call), each with its icon underneath.
- **SEE MORE** at the bottom opens Sound and vibration settings.
- A separate round **Live Caption** button sits below the card.

## How to build it

- SystemUI's volume dialog, restyled. Android's dialog already has a
  ringer mode button, a main slider and an expand action showing all
  streams, so the structure matches; the dot-track sliders and pill shapes
  are new styling.
- Positioning: LineageOS already has a **Volume panel on left** setting
  (`LineageSettings.Secure.VOLUME_PANEL_ON_LEFT`), with a per-device
  default (`def_volume_panel_on_left`, overlaid on
  `LineageSettingsProvider`). The Phone (1) device tree already sets it to
  true, as its rocker is on the left. Still to do: keep the panel on the
  rocker's edge in landscape and when turned 180° (mainly for tablets).
- In Android 17 the volume dialog is the redesigned one
  (`packages/SystemUI/src/com/android/systemui/volume/dialog/`); the old
  `VolumeDialogImpl` is gone.
  - Layout: `res/layout/volume_dialog.xml` (ringer drawer on top, main
    slider, settings button at the bottom).
  - The slider is Jetpack Compose (`sliders/ui/VolumeDialogSliderViewBinder.kt`),
    so the dot track is a custom Compose track, not a drawable.
  - The ringer drawer is a `MotionLayout`
    (`ringer/ui/binder/VolumeDialogRingerViewBinder.kt`).
  - Android has no expanded state like NothingOS's: its settings button
    opens the separate Volume Panel sheet. The expanded card is new work.

## Progress

Measured from NothingOS screenshots (Phone (4a) Pro); sizes are estimates.

| | Light | Dark |
| --- | --- | --- |
| Panel | `#FFFFFF` | `#303030` |
| Dots | `#C7C7C7` | `#474747` |
| Level bar, selected ringer mode | `#303030` | `#F1F1F1` |
| Stream icon | `#747474` | `#ADADAD` |
| Chevron, ringer icons | `#292929` | `#E9E9E9` |

Sizes: panel and ringer button 56dp wide; dots 3dp every 9.5dp; level bar
11dp wide with round ends (a single dot of that size at the lowest step,
nothing at zero); stream icon 20dp.

1. **Main slider** (`frameworks_base`, `somethingos/SomethingVolumeSlider.kt`):
   dot track, level bar, icon underneath, panel colours, chevron instead of
   the settings icon. The chevron still opens Android's Volume Panel until
   step 2. Confirmed on the Phone (1). The ringer button still takes the
   wallpaper accent colour; fixed in step 2.
2. **Ringer button and expanded card** (`frameworks_base`,
   `somethingos/SomethingVolumePanelBinder.kt`, `SomethingVolumeExpansion.kt`):
   a separate round ringer button that cycles ring, vibrate and silent;
   the chevron expands the dialog, adding alarm, ring and call sliders
   beside the main one (the background stretches into a 20dp-radius card),
   turning the ringer into a mute / vibrate / ring pill and the chevron
   into **See more** (opens Sound and vibration). The selection circle in
   the ringer pill slides between modes (200ms, ease in and out). Replaces Android's
   vertical ringer drawer. Confirmed on the Phone (1). Expanding eases
   out over 250ms, uncovering the extra sliders as the edge moves. Still to do: the
   Live Caption button below the card when expanded.
3. **Position** in landscape and at 180° (tablets).
