# Home screen

![Tablet home screen sketch, landscape and portrait](home-screen-tablet.png)

## Layout styles

A setting lets the user choose between two layouts:

- **Square grid (SomethingOS default on tablets):** a fixed 5×5 grid of
  square cells in the centre of the screen, identical in both orientations.
- **Adaptive (standard Android):** Launcher3's normal behaviour, where cells
  stretch to fill the screen.

### Square grid

- Cells stay square, so circles, pills and rounded squares keep the right
  proportions, matching the lock screen widget grid. Community widgets can
  rely on a cell always being the same shape.
- The leftover space on the long side of the screen is used, not left empty:
  - **Dock:** along the bottom in portrait, a vertical column on the right in
    landscape. Its position is tied to the screen, not the physical edge:
    portrait is always bottom (0° and 180°), landscape is always right (both
    directions). Dock order W X Y Z left to right in portrait becomes
    W X Y Z bottom to top in landscape.
  - **Widget area:** a strip of **10 square cells**, the same size as the main
    grid's, above the grid in portrait (5 wide × 2 tall) and to the left of it
    in landscape (2 wide × 5 tall). Enough for two 2×2 widgets plus two 1×1
    items (such as a Quick Settings toggle widget). Square widgets (1×1, 2×2)
    only move when the screen rotates; a pill would turn on its side
    (2×1 ↔ 1×2), so pill widgets there need both orientations.
  - The widget area is **fixed across home screen pages**, like the dock.

### Phones

Phones don't use the square grid. They follow the NothingOS phone home
screen: the standard grid with Nothing-style widgets, folders and dock.

- **Grids:** like NothingOS, phones offer exactly two, **4 × 7** (default)
  and **5 × 8**. On tall phones their cells are close to square, so square
  and round widgets keep their shape. Built: the Launcher3 fork replaces
  every LineageOS phone grid in `res/xml/device_profiles.xml` with these
  two (icons 60dp and 54dp, estimated from NothingOS; adjust on a device).

## How to build it

- Part of the Launcher3 fork. Launcher3 already computes its layout from a
  device profile and has selectable grid options (the "App grid" choice in
  Wallpaper & style), so the square grid is a new layout mode alongside the
  stock one rather than a rewrite.
- The widget area is a separate small grid (5×2 / 2×5) that reuses the
  launcher's widget hosting. Rotation maps each cell to its rotated
  position, so placed widgets keep their size and relative arrangement.

**Built (first part, Launcher3 fork):**

- The `somethingos_5_by_5` grid option (`res/xml/device_profiles.xml`), the
  tablet default: 5 × 5, the same 24dp gap both ways, four dock icons.
  `somethingos/SomethingSquareGrid.kt` grows the workspace padding Launcher3
  works out, so the cells are square and the grid is centred with room for
  the widget area (hooked in `DeviceProfile`).
- `somethingos/SomethingWidgetArea.kt`: the widget area, placed from the
  grid's position, for any app's widgets. Long-press the empty area to add
  one (the SomethingOS widget picker below, then the widget's set-up screen
  if it has one). Editing works like widgets on the home grid: long-press a
  widget for Launcher3's pop-up (Remove, Widget settings, and Change size for
  SomethingOS's widgets or Resize for resizable ones); drag it to move it,
  with an outline where it will land and a Remove pill at the top to drop it
  on (`SomethingAreaDragOverlay`). Resize uses a frame drawn like Launcher3's
  (`SomethingAreaEditFrame`), resizing live a cell at a time. Portrait
  and landscape each have their own layout, so widgets keep their shape (a
  2 x 1 pill stays wide) and reading order when the screen turns; a
  landscape layout is first made from the portrait one in reading order. A
  new widget keeps its size or isn't added (no shrinking), and the picker
  opened from the area only offers sizes that fit it. It has its own widget
  host, because the launcher deletes ids on its own host that aren't on the
  workspace.
- **Widget picker** (`SomethingWidgetPicker.kt`, `SomethingWidgetCatalog.kt`),
  NothingOS style, for the home screen (long-press > Widgets) and the widget
  area alike: a full-height sheet titled Widgets with a search field;
  SomethingOS's own widgets as tiles with the live preview peeking from the
  lower right, then other apps as rows (icon, name, widget count). A tile or
  row opens a sheet with a carousel of sizes (SomethingOS's widgets come in
  fixed sizes, from SomethingWidgets' `org.somethingos.widget.sizes`
  meta-data, instead of being resizable) or of the app's widgets, with the
  name, size and description; tapping the centred widget adds it (home
  screen: Launcher3's tap-to-add at the chosen size).
  Not built yet: dragging a widget from the picker onto the home screen, as
  NothingOS allows; restyling the home grid's own drag bar and resize frame.
- Themed (monochrome) icons by default on the home screen and in the app
  drawer, applied once so turning them off in Wallpaper & style sticks.
- If a grid was picked before (Wallpaper & style > App grid), pick 5 × 5
  there to switch.

- The dock as a box, as in the sketch (`Hotseat.java`,
  `somethingos/SomethingDockBackground.kt`): one cell deep and as long as the
  grid, two gaps from it like the widget area on the other side, under the
  grid in portrait and a column on its right in landscape (the hotseat's own
  vertical layout, with `SomethingSquareGrid.verticalDock()`; Launcher's cell
  mapping and the model callbacks follow it). It has no gap between its
  cells, so each icon gets an equal slot and is centred in it, and a rounded
  background with the widgets' corners. `SomethingSquareGrid.squareUp`
  reserves it in both orientations, so widget area, grid and dock are
  centred together. It needs the taskbar off ([recents.md](recents.md)).

Not built yet: dragging widgets between the area and the grid, and the rest
of the app drawer card
([app-drawer.md](app-drawer.md)).
