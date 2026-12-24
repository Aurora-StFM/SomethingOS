# Theme and style

The user picks one of three styles in a **Theme & Style** page, with a live
preview of the home screen above the options.

| Style | Look | Colour options |
| --- | --- | --- |
| **Translucent** | frosted, wallpaper-tinted surfaces for widgets, icons and folders | a few accent colours taken from the wallpaper |
| **Classic** | solid black surfaces, fixed accents (e.g. blue Away Time bar, yellow clock dot) | none |
| **Dynamic** | Android's wallpaper-based colour system (Material You) | preset palettes |

Also on the page:

- **Dark theme** toggle.
- **Icon pack** picker.
- **Apply icons to Home screen only.**

## How to build it

- **Dynamic** is mostly free: Android and the Wallpaper & style app already
  generate these palettes.
- **Translucent and Classic** are one SomethingOS setting that the launcher,
  folders and our own widgets read. Third-party widgets only follow the
  Dynamic colours, since they don't know about our setting.
- **Icon packs** and **Apply icons to Home screen only** are launcher
  features and come with the launcher fork.
- **System colours** (`frameworks_base`, `somethingos/SomethingPalette.java`,
  hooked into `theme/ThemeOverlayController.java`): Android normally builds
  the system palette from the wallpaper. Classic and Translucent keep the
  system in NothingOS's fixed greys instead, so `ThemeOverlayController`
  builds Android's monochrome scheme (grey tonal palettes) and replaces the
  Material colour roles (`system_surface_dark`, `system_primary_light`…)
  with the values measured for the Settings restyle. Dynamic leaves Android's
  palette alone. Every app that uses the system colours follows this.
- The style is the secure setting `somethingos_theme_style`: `classic`
  (default when unset), `translucent` or `dynamic`.

## Built

- **Theme & Style sheet** (ThemePicker fork,
  `src/com/android/customization/picker/somethingos/`): the first entry on
  Wallpaper & style's home screen tab, under its live preview. On tablets
  Wallpaper & style opens inside Settings, so the page is there; on phones
  it's the separate Wallpaper & style app. The sheet has the style (Classic,
  Translucent, Dynamic), Dark theme and the icon pack; nothing changes until
  Apply, like the picker's other sheets. Android's Colours entry only shows
  for Dynamic.
- **Icon packs** (Launcher3 fork, `somethingos/SomethingIconPack.kt`): the
  common format most launchers read (an activity for `org.adw.launcher.THEMES`,
  `com.novalauncher.THEME` and similar, and an `appfilter.xml`). The chosen
  pack is the secure setting `somethingos_icon_pack` (its package name).
  Apps the pack has no icon for keep their own; plain pack images are made
  adaptive so they aren't shrunk into a coloured shape.

Not built yet:

- **Translucent's look**: the launcher, folders and our widgets don't read
  the style yet, so Translucent looks like Classic for now (both keep the
  system greys).
- **Apply icons to Home screen only**: the launcher has one icon cache for
  the home screen, drawer and recents, so a pack applies to all of them.
- Packs' extra parts (icon backgrounds and masks for apps the pack doesn't
  cover, calendar icons with the date) aren't read.

## Open questions

- The Settings fork still hard-codes the same greys (`res-somethingos/`),
  so Settings stays grey under Dynamic. Remove those overrides once the
  system palette is confirmed, so Settings follows the system.
- The palette's roles were measured in Settings; Quick Settings, the lock
  screen and other apps may use some roles differently (e.g. surface
  container as a card colour rather than the page). Check while restyling
  them.
