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

- **Wallpaper & style laid out as on NothingOS** (ThemePicker fork,
  `src/com/android/customization/picker/somethingos/`). On tablets it opens
  inside Settings; on phones it's the separate app. The title is centred and
  names the preview shown ("Lock screen" or "Home screen", following the
  preview pager; `SomethingPickerTitle`), with no labels over the previews.
  Under the previews there's a row of round buttons with two page dots, then
  the wallpaper card (`res/layout/customization_picker2_options.xml`
  overrides WallpaperPicker2's layout of the same name to put them in that
  order):
  - lock screen: Widgets (SystemUI's lock screen editor), Shortcuts, More;
  - home screen: Theme & Style, Layout. There's no Icons button, as it
    duplicated Theme & Style's Icon Pack row.
  Android's own rows are kept, as the picker's binders look them up, but
  hidden.
- **Previews show the real tablet layouts**: the lock screen preview
  (SystemUI fork, `KeyguardPreviewRenderer` with
  `somethingos/SomethingLockscreenPreview.kt`) draws the tablet column, the
  clock face or small clock line and the widget grid, instead of Android's
  phone clock and smartspace; the home screen preview (Launcher3 fork,
  `LauncherPreviewRenderer`) adds the widget area above the square grid
  (`SomethingWidgetArea.addPreview`).
- **Shortcuts sheet**: the choices as a list with icons, names and radio
  buttons (`SomethingShortcutList`), as on NothingOS; the Left / Right tabs
  pick the shortcut being changed.
- **Wallpaper gallery** (WallpaperPicker2 fork,
  `picker/category/ui/somethingos/SomethingGallerySection.kt`): More
  wallpapers opens "Wallpaper gallery", where each category with several
  wallpapers is its name and a sideways row of tall thumbnails (each opens
  its preview) ending in More (the whole category), as on NothingOS. The
  rows span the page's full width.
- **Wallpaper row** on the main page (WallpaperPicker2 fork,
  `picker/common/somethingos/SomethingTileRowLayoutManager.kt`): equal, tall
  rounded tiles, about three and a half across, that scroll freely, instead
  of Material's carousel (one large tile, the others shrunk). The gallery
  rows use the same layout manager.
- **Icon Pack page** (`SomethingIconPackPage`), from Theme & Style's Icon Pack
  row: Default and the installed packs with their icons and radio buttons,
  and a link to the app store's icon packs when a store is installed.
- **Theme & Style page**: a Translucent / Classic / Dynamic switch and one
  card of rows. Each choice applies at once, as on NothingOS (the Apply
  button is hidden):
  - Translucent: Dark theme, Colour (the wallpaper's colours, secure setting
    `somethingos_translucent_colour`), Icon Pack, Apply icons to Home screen
    only;
  - Classic: Dark theme, Apply icons to Home screen only;
  - Dynamic: Dark theme, palettes (the wallpaper's seeds, then presets,
    written to `theme_customization_overlay_packages` like the picker's
    colour sheet, keeping the font entry), Icon Pack, Apply icons to Home
    screen only.
- **Icon packs** (Launcher3 fork, `somethingos/SomethingIconPack.kt`): the
  common format most launchers read (an activity for `org.adw.launcher.THEMES`,
  `com.novalauncher.THEME` and similar, and an `appfilter.xml`). The chosen
  pack is the secure setting `somethingos_icon_pack` (its package name).
  Apps the pack has no icon for keep their own; plain pack images are made
  adaptive so they aren't shrunk into a coloured shape.
- **Apply icons to Home screen only** (`somethingos_icon_pack_home_only`,
  default on): the drawer and recents keep the apps' own icons
  (`somethingos/SomethingDrawerIcons.kt`; recents through
  `SomethingIconPack.withoutPack` in `TaskIconCache`).

- **The three styles on screen**:
  - **Widgets** (`apps/SomethingWidgets`, `WidgetStyle.kt`): Classic keeps the
    layouts' colours (solid greys, red accents). Translucent makes the shape
    see-through (a black wash at about 43%, white in light theme, over a
    light blur, matched to NothingOS with the same wallpaper) with accents (the Date
    widget's day, the analogue clock's seconds dot, battery and weather
    accents) in the picked Colour. Dynamic uses Android's wallpaper colours
    (`widget_*_dynamic`: neutral2 surfaces, accent1 accents), resolved by the
    host so they follow palette changes. The theme picker sends
    `org.somethingos.widgets.action.STYLE_CHANGED` after changing the style
    or Colour, and `WidgetStyleReceiver` sends every widget again.
  - **Launcher** (Launcher3 fork, `somethingos/SomethingStyle.kt`): the dock
    box, the drawer card and folders (icons and open folders) take the
    style's surface colour: near-black (near-white in light theme) in
    Classic, the same see-through in Translucent, neutral2 in Dynamic.
  - **Frosted blur** in Translucent: the system compositor blurs the
    wallpaper behind each see-through shape (cross-window blur,
    BackgroundBlurDrawable, as Launcher3's own folder blur does). Launcher3:
    `SomethingFrost` (made by Quickstep, `SomethingFrostQuickstep`) behind
    the dock box, folder icons and open folders, and `SomethingWidgetFrost`
    behind SomethingWidgets widgets on the workspace and in the widget area.
    SystemUI: `SomethingWidgetFrame` behind lock screen widgets (not on the
    AOD).
  - **Lock screen Quick Settings widgets** (SystemUI, drawn in
    `SomethingLockscreenWidgetGrid`): Translucent is the wash over a blur
    (`SomethingFrostView`) when off and the picked colour when on; Dynamic is
    neutral2 off and accent1 on. `SomethingStyleState` reads the settings. The drawer card needs none: the home screen behind it is already
    blurred while the drawer is open. Without blur support (or in battery
    saver) the shapes are just see-through.
  - If no Colour was picked, choosing Translucent saves the wallpaper's first
    colour, so every part uses the same one.

Not built yet:

- **Wallpaper gallery**, the rest of it: the page is still a full page, not
  a sheet; the top keeps Android's My photos section rather than Current /
  My photos tiles; there's no Colours section (LineageOS has no solid-colour
  wallpapers to list).
- On NothingOS the shortcut being changed is picked by tapping it in a full
  size preview above the sheet; ours keeps the picker's Left / Right tabs.

- Translucent and Dynamic don't change app icons or third-party widgets (those follow only Dynamic's system
  colours).
- Packs' extra parts (icon backgrounds and masks for apps the pack doesn't
  cover, calendar icons with the date) aren't read.
- Recents keeps icons it already loaded until they drop out of its cache
  after the switch changes.
