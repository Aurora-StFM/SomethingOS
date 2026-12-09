# Lock screen widgets

The most important property is **customisability**: users pick, arrange,
resize and remove widgets freely. Long term we want three kinds of widget
side by side:

1. Our own SomethingOS widgets (the catalogue below).
2. Any app's normal Android widgets.
3. Community widgets.

## Grid and editing

- A grid under the clock with four cell shapes: **circle** (1×1),
  **pill** (1×2 and 2×1) and **rounded square** (2×2).
- An edit mode: remove button on each widget, drag to rearrange,
  Cancel / Done, and a **Widgets** sheet (below).
- **Expand widget area** toggle: hides the main clock and gives its space to
  widgets.
- **Expand widget area in landscape** toggle: on tablets in landscape, uses
  the empty area under the left column for more widgets. Separate from the
  first toggle, so landscape can have extra widgets while portrait keeps the
  big clock.

## Customising the lock screen

![Tablet lock screen edit sketch, landscape and portrait](lockscreen-edit-tablet.png)

- **Entry:** long-press an empty part of the lock screen until a
  **Customise lock screen** button pops up; tap it. Android asks for the PIN
  first, so nobody can change the lock screen of a locked device.
- The lock screen stays visible while editing, with a sheet over part of
  it:
  - **landscape:** a card at the bottom right, leaving the clock and
    widgets on the left in view;
  - **portrait:** a card at the bottom centre, below the clock and widgets.
- The **Widgets** sheet has the two Expand toggles at the top, then the
  widget picker as a scrollable two-column grid of previews.
- Tapping the clock opens the **Clock face** sheet in the same card style
  (see [lockscreen.md](lockscreen.md#clock-faces)).

## How to build it

LineageOS 24.0's SystemUI already contains a full lock screen widget system
(the "glanceable hub", `packages/SystemUI/src/com/android/systemui/communal`),
switched off by default with `config_communalServiceEnabled`. It already has:

- an AppWidget host that runs widgets from any app;
- a Room database storing the layout, with per-widget spans;
- an edit activity with picker, remove, rearrange and widget configuration;
- lock screen rules: widget categories (`WIDGET_CATEGORY_KEYGUARD`) and an
  allowlist (`config_communalWidgetAllowlist`).

Plan:

1. Turn it on with an overlay in `vendor/somethingos` as a working baseline.
2. Render its grid inline under the clock instead of as a separate
   swipe-to page (`frameworks_base` fork).
3. Restyle cells to the circle / pill / square shapes and the edit mode to
   the SomethingOS look.
4. Add the two Expand widget area toggles.

### Edit mode

NothingOS does this the same way Android does: the long-press button opens
a separate customisation app ("Nothing Wallpaper"), not a screen inside
SystemUI. We follow that:

- Android's long-press "Customise lock screen" button already launches the
  wallpaper and customisation app (Wallpaper & style, the AOSP
  `ThemePicker` / `WallpaperPicker2` apps) after unlocking.
- SomethingOS forks that app into its own customisation app (working name
  **Something Wallpaper**) that holds lock screen edit mode, the Widgets and
  Clock face sheets, wallpapers, and the Theme & Style page (see
  [theme-and-style.md](theme-and-style.md)).
- It shows a live preview of the lock screen, which SystemUI already
  renders for this app, with our sheets over it. Widget changes go through
  the hub's widget storage, clock changes through the clock settings.

### SomethingOS widgets are ordinary Android widgets

Our widgets ship as standard AppWidgets in their own app (working name
**SomethingWidgets**). This means:

- they work on the lock screen *and* the home screen with the same code;
- third-party widgets work in the same grid;
- community widgets are simply apps that provide widgets. We can publish a
  small kit (shape guidelines, sizes, an open-licence dot-matrix font) so
  they fit in.

Trade-off: AppWidgets can't animate freely. Clocks are fine (Android
redraws them itself); most others update every minute or on events. Live,
fast-updating widgets such as a compass need special handling.

## Catalogue

Built so far, in `apps/SomethingWidgets` (2 × 2 each, on the home screen
now and offered for the lock screen once it hosts widgets):

- **Digital clock:** hours over minutes in Doto (`somethingos-dot`), both
  white; opens the clock app.
- **Analogue clock:** a plain circle with two thick, rounded hands (the
  minute hand lighter in dark theme) and a small red dot going round the
  edge for the seconds; opens the clock app.
- **Date:** the day of the week, small and red in the serif font, top
  right; the day of the month large below; opens the calendar app.

Each widget's shape is sized in code to the largest square that fits the
cell (`SomethingWidget`, one layout per size the launcher may use), so it
stays a square or circle even where the launcher's cells aren't square.

They use TextClock and AnalogClock, which the launcher keeps up to date
itself, so no widget code runs to tick. Colours come from the system
palette (`system_neutral1_*`), so they follow the SomethingOS style and
light / dark theme.

### NothingOS's widgets

From NothingOS on the Phone (4a) Pro. Sizes are columns × rows; shapes are a
circle (1 × 1), pill (2 × 1, 4 × 1), rounded square (2 × 2) or wide card
(4 × 2). Several widgets come in variants of one size.

| Widget | Variants (size) | Notes |
| --- | --- | --- |
| Away Time | 1×1, 2×1, 2×2, 4×2 | timeline of time away from the screen; usage stats |
| Battery | Single 1×1, Multiple 2×2 | this device; Multiple adds Bluetooth devices |
| Breathing break | For focus, For relax, For calm (2×2) | animated line art; opens a breathing exercise |
| Camera | Shortcut 2×2 | opens a preset camera mode |
| Clock | Analogue, Digital, World (2×2) | World: city name top left, time bottom left |
| Collector | 2×2 (cut-out, square or circle) | photo cut-out of an object |
| Compass | 1×1, 2×2 | needs fast updates |
| Countdown | 2×2 | countdowns and count-ups |
| Date | 2×2 | the day of the month in serif |
| Essential News, Essential Space, Fortunes, Nothing Headlines, Nothing X | 2×2, Events and tasks 4×2 | Nothing's services; skip or design our own |
| Glyph Timer | 1×1, 2×1, 2×2 | ties in with the Glyph timer |
| Media Player | 2×2 | dot-matrix note icon; controls the current media |
| Pedometer | Count, Progress, Streak (2×1), 2×2 | step counter |
| Photos | 2×2 square, 2×2 circle | |
| Quick Look | 2×2, 4×1 | day, date, weather, upcoming events |
| Quick Settings | 1×1, 2×1, 2×2 | one toggle (flashlight, auto-rotate…) |
| Recorder | Quick record 2×1 | |
| Screen Time | Face 1×1, Time 2×1, Usage 2×1, 2×2 | usage stats |
| Snake Game | 2×2 | playable |
| Soundscapes | De-stress, Concentration, Sleep (2×2) | plays ambient sound for 30 min |
| Weather | Conditions 1×1, Circle 2×2, Square 2×2, Combo 2×2, Forecast 4×2, Sunrise and sunset 2×1, Air quality 2×1 | needs a weather provider |

### Widget picker

NothingOS's launcher replaces Android's picker (part of the launcher work,
see [home-screen.md](home-screen.md)):

- A bottom sheet titled **Widgets** with a search field.
- Nothing's widgets first, as a two-column grid of tiles: a small icon top
  left, a cropped preview, the name below.
- Tapping a tile opens a sheet for that widget: its variants side by side
  as a swipeable row (page dots below), each with its name, size and a
  one-line description, and the preview at real proportions.
- Then other apps' widgets as a list of rows (icon, name, "N widgets"),
  each expanding.
- A separate page for community widgets ("Essential Apps"), with an
  **Explore more** link.
