# Settings

![Tablet Settings sketch with About device open](settings-tablet.png)

## Layout

Two panes on tablets: settings list on the left, the selected page on the
right. Android's Settings already does this on large screens, so the
layout itself is restyling.

- **Titles:** large page titles ("Settings", "About device"), as in
  NothingOS: in the serif (`somethingos-serif`, Old Standard TT, standing in
  for NType) by default, or in capitals in the dot-matrix font
  (`somethingos-dot`) when **Dot matrix title** is on (see Special features).
  Done in our Settings fork (`SomethingTitles`, applied in
  `SettingsBaseActivity`, which every Settings page uses).
- **Search:** pill-shaped search bar at the top of the list. Restyle of the
  existing one.
- **List:** entries grouped into rounded cards with dividers between rows.
  Android 16 introduced a grouped rounded style for Settings; check whether
  24.0 has it, in which case this is mostly spacing, colour and icons.
- **Profile picture (top right):** see below.

### Restyle

Done in our Settings fork, mostly by overriding SettingsLib resources in
`res-somethingos/` (a resource there with the same name replaces
SettingsLib's), so `frameworks/base` isn't forked for it. Steps:

1. **Title area** (done, confirmed on the Phone (1)): expanded by default,
   plain back arrow, 34dp title 20dp from the edges.
2. **Colours:** NothingOS's monochrome palette instead of Material You.
   Done, confirmed on the Phone (1) (2026-11-19).
   - Dark: black page, `#191919` cards, `#FBFBFB` titles, `#999999`
     summaries and section headers; switches with a `#E0E0E0` track and
     dark thumb when on.
   - Light: `#F1F1F1` page, `#FBFBFB` cards, `#0E0E0E` titles, `#6F6F6F`
     summaries and section headers; white switch thumbs on a `#5E5E5E`
     (on) or `#C6C6C6` (off) track.
3. **Lists** (done, confirmed on the Phone (1) 2026-12-05): cards 14dp from the screen edge
   (NothingOS 12dp) with 16dp corners, text 28dp in, row titles 17sp
   regular weight; plain monochrome icons instead of coloured circles on
   the main page. `res-somethingos` is the last resource overlay, so it
   can override Settings' own resources (the `homepage_*` icon colours)
   as well as SettingsLib's. The Glyph interface icon still sits in a black
   circle: it's injected by LineageOS's Glyph app, so it gets fixed when
   our own Glyph app replaces it (see [glyph.md](glyph.md)).
4. **Main page** (done, confirmed on the Phone (1) 2026-12-05; tablet two-pane
   layout not tested yet): round profile button at the top
   right (40dp), large "Settings" title in the page-title font, and a
   filled pill search bar (card colour, no outline, 56dp). The header
   scrolls away with the list. Layout overrides in `res-somethingos/layout`,
   code in `SomethingHomepageHeader`. As in NothingOS, main page rows
   show a summary only for live information: the current Wi-Fi network (or
   mobile carrier) under Network & internet, and the connected Bluetooth
   device with its battery under Connected devices
   (`SomethingHomepageSummaries`); other rows have none and are 52dp tall.
   The search page belongs to the SettingsIntelligence app; our fork gives
   it the same colours and a flat search field.
   - **Order and grouping** as in NothingOS:
     1. Network, Connected devices
     2. Glyph interface, Lock screen, Customisation
     3. Apps, Notifications, Battery, Storage, Sound, Modes, Display
     4. Accessibility, Security and privacy, Location, Safety and
        emergency, Passwords and passkeys, Accounts and backup, Parental
        controls (plus Google's rows when installed)
     5. System, Special features, Support, About

     *Lock screen* is a new row (LineageOS's lock screen page, otherwise
     under Display); *Wallpaper & style* is called *Customisation*.
     NothingOS's *Intelligence toolkit* has no LineageOS equivalent and is
     left out. A replacement of `top_level_settings_expressive.xml` in
     `res-somethingos/xml`; it keeps LineageOS's category keys, which other
     apps use to place their rows.
   - **Icons:** outlined, monochrome Material Symbols (Apache 2.0), as
     `res/drawable/somethingos_ic_homepage_*`. Nothing's own icons can't be
     used.
   - **Search bar** stays at the top when scrolling; the profile button and
     title scroll away.
5. **Controls** (done, confirmed on the Phone (1) 2026-12-05):
   - **Switches:** no tick / cross in the thumb (the icon is made
     transparent so the thumb stays the same size on and off).
   - **Sliders** (`SliderPreference`, including the volume sliders): 2dp
     track, 12dp round thumb, no gap or tick marks; thumb and filled track
     in the text colour, unfilled track `#606060` (dark) / `#C6C6C6`
     (light).
   - The volume panel's sliders are SystemUI's: see
     [volume.md](volume.md).

## Special features

A **Special features** entry in the main Settings list, in the last group
between *System* and *About*, as in NothingOS. Built in our Settings fork
(`com.android.settings.somethingos`), so its pages are ordinary Settings
pages and look like the rest. Status: works on the Phone (1) (2026-11-18);
the title fonts switch as intended.

Title layout matches NothingOS (2026-11-18): plain back arrow on its own
row, large title under it that shrinks into the top bar on scroll.

Contents, in NothingOS's order, added as each is built rather than shown
empty:

- **Experimental features** ("Try upcoming features early"): features still
  being tested. A footer with an info icon explains that they may change.
  - **Dot matrix title**: Settings page titles in capitals in the
    dot-matrix font instead of the serif. That's all it changes. Stored in
    `Settings.Secure` `somethingos_dot_titles`; the current page's title
    changes as soon as it's switched.
  - **Developer info overlay** (SomethingOS only, while in development):
    a small see-through overlay at the bottom of the screen with the
    SomethingOS version, device, LineageOS and Android versions, and the
    commit of each SomethingOS repo in the build (`ro.somethingos.commit.*`,
    recorded by `config/version.mk`), so screenshots show which build they
    came from. Drawn by SystemUI (`SomethingDevInfoOverlay`), hidden when
    the screen is off or on the always-on display. `Settings.Secure`
    `somethingos_dev_info_overlay`, on unless turned off; remove before a
    release.
  - NothingOS also lists AirPods support and Glyph Progress here; not
    planned yet.
- Gestures
- RAM Booster
- Pop-up view (see [recents.md](recents.md))
- Game Mode

NothingOS ends the page with a "Looking for other settings?" card linking
to its other apps; we'll add one if SomethingOS gets related apps.

## About device

A card layout replacing the standard list. Needs a custom page in our
`packages_apps_Settings` fork.

| Card | Source |
| --- | --- |
| SomethingOS version | `ro.somethingos.version`, set by `config/version.mk` |
| Update status ("Up to date") | the updater app. Needs our own update server eventually; until then, "Check for updates" |
| Device name | per-device value in `products/` |
| Device image | per-device image in `products/` |
| Android version | standard system info |
| IMEI 1 / IMEI 2 | standard system info. **Hidden** on devices without a mobile radio rather than showing "N/A" |
| See all | the full standard status page |
| Specs: SoC, cameras, RAM, storage, battery, screen | read from the device at runtime; cameras via the camera API, or a per-device value if unreliable |

## Profile picture

The circle in the top-right corner shows the **local Android user's
profile picture**, the one set for the device owner in Settings. No online
account is involved:

- signing in with a Nothing account isn't possible or advisable;
- a SomethingOS account would need servers and would bring privacy and
  security obligations, for no clear benefit.

When no picture is set, it shows the owner's initial in the title font,
as NothingOS does (a SomethingOS logo could replace it once there is one).
Tapping it opens the Users page.

## Fonts

Nothing's NDot font is proprietary and can't be shipped.

**Chosen dot font: [Doto](https://fonts.google.com/specimen/Doto)** (SIL Open
Font License), set to **weight 900** and **roundness 100** (both at their
maximum). At those settings it is nearly identical to NDot.

- Doto is a variable font with a weight axis (`wght`, 100–900) and a
  roundness axis (`ROND`, 0–100). SomethingOS ships the unmodified variable
  font (`fonts/Doto-VF.ttf`, installed to `/product/fonts`) and sets the axes
  in the font configuration, the same way LineageOS ships Google Sans Flex.
- It's registered as the font family **`somethingos-dot`** in
  `/product/etc/fonts_customization.xml`, so system apps can use it by name
  (`android:fontFamily="somethingos-dot"`, or `Typeface.create("somethingos-dot",
  Typeface.NORMAL)`). Android reads only one such file and LineageOS already
  ships it (in `packages/overlays/Lineage`), so the entry is added in our
  fork of that repo,
  [Aurora-StFM/android_packages_overlays_Lineage](https://github.com/Aurora-StFM/android_packages_overlays_Lineage)
  (branch `somethingos-24.0`).
- Ship the OFL licence text alongside the font file.
- Used for: large Settings page titles (only when Dot matrix title is
  on). Also available to dot-matrix widgets and the community widget kit.
  Not the lock screen's Dot matrix clock face, which uses a different dot
  style (see [lockscreen.md](lockscreen.md#clock-faces)).

### Other fonts

NothingOS uses two more font families.

**Geist (sans-serif): `somethingos-sans`.** By Vercel, released under the
**SIL Open Font License** with no Reserved Font Name, so SomethingOS ships
Geist itself rather than a look-alike.

- NothingOS lets the user choose the **system font** in *Font and display
  size*: **Roboto** or **Geist**, each shown as an "Aa 123" preview card,
  with Cancel / Apply. SomethingOS offers the same two.
- **Geist is the default.** `FontGeistOverlay` is a static overlay (always
  on) that sets Android's UI font families to `somethingos-sans`. Its
  priority (2) is above LineageOS's Google Sans Flex overlay (1), which it
  replaces.
- **Roboto** is `FontRobotoOverlay`, a switchable font overlay (category
  `android.theme.customization.font`) that sets them back to `sans-serif`.
  The picker enables it for Roboto and disables it for Geist. On its own it
  only switches part of the UI back (see below); the rest needs the picker.
- **Why overlays alone aren't enough.** LineageOS's font list also defines
  the `google-sans…` families and about 30 `variable-…` families (Material 3
  text styles), all pointing at Google Sans Flex. Settings, SystemUI and the
  launcher often ask for these by name, so the overlays above only change
  part of the UI. The font list itself is fixed at build time.

#### How the font switcher works

Android's own **updatable system fonts** (the mechanism Google uses to
update fonts through Play) can redefine *named* font families at runtime:
families defined later override earlier ones with the same name
(`UpdatableFontDir.getSystemFontConfig()` in `frameworks/base`). The
pieces:

- A privileged app with the `UPDATE_FONTS` permission installs font files
  into the updatable font folder (`FontManager` update), then sends new
  definitions for named families (`updateFontFamily`).
- Installed font files must carry an fs-verity signature from a certificate
  listed in the framework's `config_fontManagerServiceCerts`. As the ROM
  maker we can add our own certificate. Same-or-newer font versions are
  accepted, so unmodified copies of Geist and Roboto work.
- Requires fs-verity support on the device (standard on devices launched
  with Android 11 or later).

**Status: proven on the Nothing Phone (1)** (2026-11-15). Installing a
signed Geist through `cmd font update` and redefining the 40 `google-sans…`
and `variable-…` families with `cmd font update-family` switched the whole
UI to Geist at runtime. Our certificate is trusted via
`config_fontManagerServiceCerts` in `SomethingFrameworkOverlay`, with the
public certificate at `/product/etc/security/fsverity/somethingos-fonts.der`.

Plan:

1. **Default (build time), done (2026-11-15), to be checked on a device:**
   our overlays fork points the `google-sans…` and `variable-…` families at
   Geist, so the whole UI is Geist from first boot, before anything is
   installed at runtime. Android rejects duplicate family names in that
   file, so the families are rewritten in place by
   `tools/fonts/use_geist.py` (rerun after each rebase). Geist has no
   italic or optical-size axes: italic text uses Android's slanted Geist,
   and Google Sans Flex's other axes are dropped.
2. **Signed font files:** runtime families can only use fonts installed
   through the updater, not fonts already in the system image, so the
   picker installs both Geist and Roboto, even though Geist is the default.
   It installs the copies already on the device
   (`/product/fonts/Geist-VF.ttf`, `/system/fonts/Roboto-Regular.ttf`), so
   only their signatures are shipped. The maintainer creates them with
   `tools/fonts/sign_fonts.sh`, which pulls the fonts from a device, signs
   them with the SomethingOS font-signing key and test-installs them. The
   `.sig` files (not the key) are committed to `fonts/signatures/` and
   installed to `/product/etc/somethingos/fonts/`. Done 2026-11-15. A
   signature covers the exact file, so rerun the script if Roboto changes
   in a LineageOS update.
3. **The picker**: `apps/FontPicker` (`SomethingFontPicker`, package
   `org.somethingos.fontpicker`), a privileged system app with
   `UPDATE_FONTS`. On **Apply** it installs the chosen font with its
   signature, redefines every `google-sans…`/`variable-…` family to it
   (keeping each family's weights), and switches `FontRobotoOverlay`
   through SystemUI's theme setting. Runtime switching is proven on the Phone (1),
   and the dialog's look was confirmed there on 2026-11-18.
   - **Where it appears:** a **Default font** row, with the current font as
     its summary, at the top of *Size options* in Settings > Display > *Font
     and display size*, as in NothingOS. That page is built in code
     (`TextReadingScreen.kt`) and doesn't accept injected Settings tiles, so
     the row comes from our fork of `packages/apps/Settings`
     (`SystemFontPreference.kt`, 3 files, marked "SomethingOS"). The row
     opens the picker; it isn't shown in the setup wizard or if the picker
     isn't installed.
   - **Look:** a floating rounded dialog over the page (not a full page):
     two "Aa 123" preview cards side by side, each in its own font, with
     the font's name under it. The selected card is outlined and its name
     sits in a filled pill. Cancel (outlined pill) and Apply (filled pill)
     at the bottom right. Dark grey in dark theme, light grey in light
     theme. Width: the screen minus 24dp each side, at most 440dp on
     tablets.
4. **Applying:** running apps keep their old fonts until they restart.
   Apply restarts Settings and the launcher, reopens *Font and display
   size* and closes the dialog; other apps switch when they next start.
   SystemUI (status bar, Quick Settings, lock screen) is a persistent
   process, and Android won't let another app restart it
   (`forceStopPackage` skips persistent processes). So our `frameworks_base`
   fork makes SystemUI restart itself: `SomethingFontRestart` watches the
   font entry of `theme_customization_overlay_packages` and, when it
   changes, ends SystemUI's process a second later; Android starts it again
   straight away, in the new font. No reboot needed, as in NothingOS.
   Confirmed on the Phone (1).

**NType (serif): Old Standard TT, `somethingos-serif`.** NType is Nothing's
own serif, used for titles such as the Glyph app's, "App drawer & Search"
and "Nothing Machines (1)". It's proprietary; **Old Standard TT** (SIL
OFL 1.1) is a close open-licence match (regular, italic and bold).

All three families are registered in our fork of `packages/overlays/Lineage`
(`fonts/etc/fonts_customization.xml`); the font files live in
`vendor/somethingos/fonts/<Font>/` with their licences.

- **Portrait on phones:** Settings doesn't rotate on phones (smallest width
  under 600dp), as in NothingOS; tablets still rotate
  (`SomethingPortraitOnPhones`, registered in `SettingsApplication`).
- **Homepage fallbacks:** without a network, Network & internet shows
  Android's own summary ("Mobile, Wi-Fi, hotspot"); without a connected
  device, Connected devices shows "Bluetooth, pairing".
