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
  (default when unset), `translucent` or `dynamic`. Until the Theme & Style
  page exists, test with
  `adb shell settings put secure somethingos_theme_style dynamic` and
  `adb shell settings delete secure somethingos_theme_style`.

## Open questions

- The Settings fork still hard-codes the same greys (`res-somethingos/`),
  so Settings stays grey under Dynamic. Remove those overrides once the
  system palette is confirmed, so Settings follows the system.
- The palette's roles were measured in Settings; Quick Settings, the lock
  screen and other apps may use some roles differently (e.g. surface
  container as a card colour rather than the page). Check while restyling
  them.
