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

- Long-press the lock screen: a **Customise lock screen** pop-up appears.
  Tap it, unlock, and an edit screen opens over the
  lock screen's wallpaper: **Cancel** and **Done** at the top, the clock in
  a frame, the grid in a frame (faint cell lines), a red **−** on each
  widget, a wallpaper thumbnail bottom left and a layers button bottom
  right, each above one of the two lock screen shortcuts.
- **Clock** (tap its frame): a **Clock face** sheet. With the small clock
  line (Expand widget area on): two placements, the line on the left or
  centred; with the big clock: the faces. Then colours: none, white, then
  colours from the wallpaper.
- **Shortcuts** (tap a bottom corner): a **Shortcuts** sheet listing
  Camera, Do Not Disturb, Torch, Glyph torch, Device controls, … with a
  radio each; the one in the other corner says "Already in use".
- **Wallpaper** (the thumbnail): a **Wallpaper gallery** sheet with a
  close button: Current, My photos, Wallpaper Studio (AI), Nothing's
  wallpapers and plain colours.
- **Layers button:** a pop-up with **Depth (Beta)** and **No effect**
  (Depth cuts the wallpaper's subject out to show it over the clock).
- While a sheet is open the rest of the screen is dimmed.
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
   the long-press "Customise lock screen" pop-up, after unlocking.
5. **Expand widget area** and, on tablets, **Expand widget area in
   landscape**.
6. Phones, after tablets.

**Built (steps 1 to 5, tablets):** in the `frameworks_base` fork's SystemUI,
`somethingos/`:

- `SomethingLockscreenWidgets.kt`: the layout, app widget hosting and
  tiles; `SomethingLockscreenWidgetGrid.kt`: drawing it, placed by
  `LockscreenUpperRegionElementProvider`. With no widgets placed nothing is
  drawn.
- `SomethingLockscreenEditorActivity.kt`, `…EditorModel.kt` (the draft,
  saved on Done), `…Editor.kt` (the screen) and `…EditorSheets.kt`.
  Android's long-press "Customise lock screen" pop-up opens it, after
  unlocking, instead of Wallpaper & style (`KeyguardSettingsViewBinder`).
- **Widgets:** tap the widget area for the Widgets sheet (the Expand
  toggles, then our widgets and the Quick settings widget), tap one for its
  sizes (swipe between them), then drag a size into the grid or tap it to
  add it at the first free spot. A new Quick settings widget then asks for
  its tile (every system tile and every app's tile service); tapping a
  Quick settings widget in the editor changes its tile. Long-press and drag
  moves a widget; the red − removes it. No room: "Not enough space, please
  remove a widget first."
- **Expand widget area** is Android's own small-clock setting
  (`lockscreen_use_double_line_clock` = 0), so the rest of SystemUI agrees
  on the clock size; the grid gets 4 rows. The clock becomes NothingOS's
  plain "14:09  Thu 24 Dec" line, drawn by SystemUI (`SmallClockLine`), not
  the clock face's small clock. **Expand widget area in
  landscape** (`somethingos_lockscreen_expand_landscape`, tablets) does the
  same in landscape only.
- **Clock face:** the faces (thumbnails from the clock plugins) for the big
  clock, left or centred (`somethingos_lockscreen_small_clock_centred`) for
  the small clock line, and colours (default, white, then light and deep
  shades of the wallpaper's main colours). Saved in Android's clock setting
  through the clock registry, as Wallpaper & style does.
- **Shortcuts:** Android's lock screen shortcuts (keyguard quick
  affordances); choosing the one in the other corner moves it.
- **Wallpaper gallery:** Current, My photos (the system photo picker) and
  plain colours; set as the lock screen wallpaper on Done. SomethingOS has
  no wallpapers of its own yet; they'll go here.
- **Layers button:** Depth (Beta) is shown greyed out (we have no subject
  cut-out); No effect is the only choice.
- **AOD:** widgets are drawn as white outlines on black: Quick Settings
  widgets as a dashed outline (solid when on), app widgets turned white on
  black with an outline in their shape.
  SystemUI also sets the app widget option `org.somethingos.widget.AOD`
  while dozing, so widgets can draw an AOD look of their own (the Battery
  widget's pies become rings as long as the charge).
- **Tapping an app widget** asks to unlock first, then runs its action
  (`dismissKeyguardThenExecute`).
- Our widgets declare their sizes and shape in their manifest meta-data
  (`org.somethingos.widget.sizes`, `org.somethingos.widget.shape`).

Phones: the editor opens, but the phone lock screen doesn't draw the grid
yet (step 6).

The layout is kept in the secure setting `somethingos_lockscreen_widgets`:
entries `kind:target@column,row,width,height` separated by `;`, where kind
is `app` (a provider from `org.somethingos.widgets`; SystemUI adds `#id`
once bound) or `tile` (a Quick Settings tile spec). It can also be set by
hand:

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

Built so far, in `apps/SomethingWidgets`, on the home screen and the lock screen:

- **Digital clock** (2 × 2 square or 1 × 2 pill): hours over minutes in Doto
  (`somethingos-dot`); opens the clock app.
- **Analogue clock** (2 × 2 circle): two thick, rounded hands (the minute hand
  lighter in dark theme) and a small red dot going round the edge for the
  seconds, in NothingOS's proportions; opens the clock app.
- **Date** (2 × 2): the day of the week, small and red in the serif font, top
  right; the day of the month large below; opens the calendar app.
- **Battery** (2 × 2): this device and up to three connected Bluetooth
  devices (watch, earbuds, …), each a pie of its charge with the device's icon
  in the middle and a red bolt when charging; alone, this device's pie top
  left and its percentage bottom right. SystemUI sends the levels
  (`SomethingWidgetData` in the `frameworks_base` fork, an explicit broadcast
  only senders with `BATTERY_STATS` can deliver): a widget app can't follow
  the battery in the background, and Bluetooth battery levels need system
  APIs. Opens battery settings.
- **Sunrise and sunset** (2 × 1 pill): a fixed wave (the same everywhere, as on
  NothingOS) with the horizon dotted through it; the sun is a red dot placed by
  the real sunrise and sunset (left crossing at sunrise, peak at midday, right
  crossing at sunset), and the times are above the curve; no times and no dot
  in polar night or midnight sun. Worked out on the device from the location. Opens the
  widget settings.
- **Weather** (1 × 1 circle, NothingOS's "multichoice"): the condition
  (original dot-matrix icons), the temperature, or the chance of rain or snow
  (icon of the kind and percentage), chosen on its set-up screen when it's
  added (the lock screen editor opens it too, and tapping the widget in the
  editor opens it again). Weather from **Open-Meteo** (free, no account,
  CC BY 4.0, credited in the settings); only the location is sent.

Added to match NothingOS's set (`MoreWidgets.kt`), all fixed sizes:

- **Battery > Single** (1 × 1 circle): this device's pie.
- **Weather > Circle, Square** (2 × 2), **Forecast** (4 × 2: now and the next
  six days, Open-Meteo's daily forecast), **Air quality** (2 × 1 pill: the
  European air quality index and its band, from Open-Meteo's air quality API).
- **Clock > World** (2 × 2): a city's name top left and its time bottom left;
  the city is picked on a set-up screen (Open-Meteo's place search gives its
  time zone).
- **Countdown** (2 × 2): days to or since a date, with an optional name, set on
  the set-up screen.
- **Photos > Square, Round** (2 × 2): a photo picked with Android's photo
  picker, kept scaled down in the app's own storage.
- **Camera > Shortcut** (2 × 2) opens the camera for a photo; **Recorder >
  Quick record** (2 × 1) opens the sound recorder.
- **Quick Look** (2 × 2 or 4 × 1): the day and date, the next calendar event in
  the next 24 hours (calendar permission granted by default) and the weather.

The set-up screen is `WidgetSetupActivity` (the widgets' `configure`
activity, opened again by tapping them). Code-drawn widgets hand Android a
generated preview (`WidgetPreviews`, after a boot or an update of the app),
which the launcher's picker shows.

**Families.** Each widget's receiver names its family, kind and order in
meta-data (`org.somethingos.widget.family`, `.kind`, `.order`); the launcher's
picker shows one tile per family and the kinds as pages of its sheet, like
NothingOS (Clock: Analogue, Digital, World; Battery: Single, Multiple;
Weather: Conditions, Circle, Square, Forecast, Sunrise and sunset, Air
quality; Photos: Square, Round).

Still to build: Away Time and Screen Time (usage stats, a privileged
permission), Pedometer (the step sensor sampled in the background), Compass
(needs updates faster than widgets get), Media Player (media controls need a
privileged permission), Quick Settings tiles on the home screen, Weather
Combo and Collector (Android has no on-device subject cut-out, so it needs
another approach).

Sun and weather use the device's location (permission granted by default,
`etc/default-permissions-org.somethingos.widgets.xml`), or, as a Wi-Fi tablet
without Google services often has none, a place searched for in the widget
settings (Open-Meteo's place search). `WidgetUpdateJob` redraws them every half
hour and fetches the weather when it's older than 25 minutes.

Widgets drawn in code (`CanvasWidget`) draw three white layers that the layout
tints with theme colours, so they follow light and dark theme without being
drawn again.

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
