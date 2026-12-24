# Lock screen widgets

The most important property is **customisability**: users pick, arrange,
resize and remove widgets freely. Long term we want three kinds of widget
side by side (on the lock screen, like NothingOS, only our chosen widgets
at first):

1. Our own SomethingOS widgets (the catalogue below).
2. Any app's normal Android widgets.
3. Community widgets.

## How NothingOS does it

From screen recordings of NothingOS on the Phone (4a) Pro (December 2026):

- **Grid:** 4 columns. Widgets sit at fixed cells; empty cells are allowed.
  Sizes are 1 × 1, 2 × 1, 1 × 2 and 2 × 2, as circles / pills or rounded
  squares depending on the widget; each widget offers its own set of sizes.
- **Normal:** the big clock, then a 4 × 2 grid (for example two 2 × 2
  widgets side by side).
- **Expand widget area** (toggle): the big clock is replaced by a small
  "23:51 Wed 23 Dec" line and the grid gets more rows.
- **Notifications** go below the grid; the clock and widgets don't move or
  resize when they arrive.
- **Look:** the same as the home screen widgets (translucent, tinted by the
  wallpaper on NothingOS).
- **Only Nothing's chosen widgets** can be added, not other apps'.
- **Tapping:** widgets that open an app ask to unlock first; Quick Settings
  widgets work without unlocking.
- **Quick Settings widget:** 1 × 1 (circle, icon), 2 × 1 (pill, icon and
  label) or 2 × 2 (big circle, icon and label). Adding one opens a "Quick
  settings widget" list of every Quick Settings tile, system and apps'
  (Wi-Fi, Bluetooth, Torch, Auto-rotate, … and third-party tiles), and the
  widget then works as that tile.

### Editing

- Long-press the lock screen, unlock, and an edit screen opens over the
  lock screen's wallpaper: **Cancel** and **Done** at the top, the date line
  in a frame, the grid in a frame, a red **−** on each widget, a wallpaper
  button bottom left and a style button bottom right.
- A **Widgets** sheet at the bottom: the Expand widget area toggle, then a
  two-column, scrolling picker (icon top left, cropped preview, name).
- Tapping a widget in the picker opens its sheet: one page per size
  (swipe, page dots), each with its size and a one-line description, and
  the preview at real proportions. Drag the size you want into the grid.
- No room: "Not enough space, please remove a widget first."

### Tablets

![Tablet lock screen edit sketch, landscape and portrait](lockscreen-edit-tablet.png)

- For now the same as NothingOS: the big clock, then a 4 × 2 grid, in the
  column from [lockscreen.md](lockscreen.md) (portrait: under the clock;
  landscape: the left column).
- The edit sheet is a card: bottom right in landscape, bottom centre in
  portrait, leaving the clock and widgets in view.
- **Expand widget area in landscape** (second toggle): uses the empty space
  under the left column for more widgets, so landscape can have extra
  widgets while portrait keeps the big clock. Exact behaviour to be decided.

## How to build it

Android's own "Widgets on lock screen" setting (the glanceable hub) is hidden
in the Settings fork (`WidgetsOnLockscreenPreferenceController`), as
NothingOS has no such setting.

Our own widget grid in the `frameworks_base` fork, not Android's glanceable
hub. The hub (`packages/SystemUI/src/com/android/systemui/communal`, its
flags already on in LineageOS 24.0, off through `config_communalServiceEnabled`)
stores widgets as an ordered list with a height each, so it can't leave gaps
or place widgets at fixed cells; it's built around any app's widgets and
free resizing, and it shows on a separate page with its own edit screen.

1. **Grid on the lock screen:** a `somethingos` lock screen element under
   the clock (where the 32dp gap is in the tablet layout), 4 columns,
   storing each widget's cell and size (for example as JSON in a secure
   setting).
2. **App widgets** (clocks, date, battery, …) stay ordinary Android widgets
   in `apps/SomethingWidgets`, so the home screen uses the same ones.
   SystemUI hosts them on the lock screen (an `AppWidgetHost`), and only
   offers SomethingOS's catalogue. Tapping one asks to unlock, then runs its
   action.
3. **Quick Settings widgets** are drawn by SystemUI itself from a Quick
   Settings tile (any tile, system or app), so they work without unlocking.
4. **Edit screen:** a SystemUI activity in the NothingOS style, opened by
   the long-press "Customise lock screen" button after unlocking, reusing
   the drag-into-a-grid code from the Quick Settings edit mode.
5. **Expand widget area** and, on tablets, **Expand widget area in
   landscape**.
6. Phones, after tablets.

**Built (steps 1 to 3, tablets):** `somethingos/SomethingLockscreenWidgets.kt`
(layout, hosting, tiles) and `SomethingLockscreenWidgetGrid.kt` (drawing) in
the fork's SystemUI, placed by `LockscreenUpperRegionElementProvider`. With
no widgets placed nothing is drawn. Until the edit screen exists, the layout
is set by hand in the secure setting `somethingos_lockscreen_widgets`:
entries `kind:target@column,row,width,height` separated by `;`, where kind
is `app` (a provider from `org.somethingos.widgets`; SystemUI adds `#id`
once bound) or `tile` (a Quick Settings tile spec). For example:

```bash
adb shell "settings put secure somethingos_lockscreen_widgets 'app:org.somethingos.widgets/.DotClockWidget@0,0,2,2;tile:flashlight@2,0,1,1;tile:rotation@3,0,1,1;tile:internet@2,1,2,1'"
adb shell settings delete secure somethingos_lockscreen_widgets   # back to no widgets
```

### SomethingOS widgets are ordinary Android widgets

Our widgets ship as standard AppWidgets in their own app (working name
**SomethingWidgets**). This means:

- they work on the lock screen *and* the home screen with the same code;
- other apps' widgets could be allowed later without a new system (the
  lock screen offers only our catalogue, as NothingOS does);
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
