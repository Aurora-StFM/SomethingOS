# Installation

> [!NOTE]
> **There are no SomethingOS builds to install yet.** This page will get
> per-device instructions once the first builds are released.

> [!WARNING]
> SomethingOS is **not recommended for daily use**. Installing it erases
> your device, needs an unlocked bootloader (which may void your warranty,
> and on Samsung devices permanently trips Knox), and apps that rely on
> Play Integrity, such as banking apps and Google Wallet, may not work.

## What installation will look like

SomethingOS installs the same way as LineageOS, so the steps will follow
each device's LineageOS installation guide:

1. Back up everything on the device.
2. Unlock the bootloader.
3. Flash a recovery (the LineageOS recovery for that device).
4. Factory reset, then install the SomethingOS zip from the recovery.
5. Optionally install [Google apps](https://wiki.lineageos.org/gapps/) (choose lineageOS 24).

## Installing your own build

If you've built SomethingOS yourself (see [Building](Building.md)), install
it with the images **from your own build**, found in
`out/target/product/<codename>/`. Your build is signed with its own test
keys, and only the recovery from the same build trusts them; mixing in
official LineageOS images makes the install fail with "Signature
verification failed".

Tested on the **Nothing Phone (1)**:

1. Make sure the phone runs the latest stock Android 15 update, calls and
   SMS work, and all Google accounts are removed. Back up everything.
2. Install `adb` and `fastboot` on the computer (`sudo dnf install
   android-tools` on Fedora).
3. Enable **OEM unlocking** and **USB debugging** in Developer options,
   then unlock the bootloader (this erases the phone):
   ```bash
   adb -d reboot bootloader
   fastboot flashing unlock
   ```
4. Back in the bootloader (power off, then hold Volume Down + Power), flash
   the build's recovery:
   ```bash
   fastboot flash vendor_boot vendor_boot.img
   fastboot reboot bootloader
   fastboot flash boot boot.img
   ```
5. Boot **Recovery mode**, choose **Factory reset → Format data**, then
   **Apply update → Apply from ADB**, and on the computer:
   ```bash
   adb -d sideload lineage-24.0-*-Spacewar.zip
   ```
   (Stopping at 47% on the computer is normal.) Then **Reboot system now**.
6. Check it's SomethingOS: `adb shell getprop ro.somethingos.version`.

For other devices, follow the same idea using that device's LineageOS
install guide:

- [Nothing Phone (1)](https://wiki.lineageos.org/devices/Spacewar/install/)
- Galaxy Tab S6 Lite 2022: see [below](#galaxy-tab-s6-lite-2022).

### Galaxy Tab S6 Lite 2022

Tested coming from unofficial LineageOS 22.2 (bootloader already unlocked).
For a first install, unlock the bootloader as described in the
[unofficial LineageOS 24 thread on XDA](https://xdaforums.com/t/rom-unofficial-2022-model-lineageos-24-for-galaxy-tab-s6-lite-2022-qualcomm.4806288/)
first (this trips Knox). Run everything from `out/target/product/gta4xlveu/`.

1. Back up the tablet: the install erases it.
2. Make a `vbmeta` that turns verified boot off and holds no image hashes.
   Samsung's bootloader refuses to boot when the build's own `vbmeta.img`
   doesn't match the boot partition, which it doesn't after an install:
   ```bash
   python3 ../../../../external/avb/avbtool.py make_vbmeta_image \
     --flags 3 --padding_size 4096 --output vbmeta-disabled.img
   ```
   (Use `external/avb/avbtool.py`, not `out/host/linux-x86/bin/avbtool`:
   that one is a packaged program and fails under `python3` with "bad magic
   number".)
3. Download mode: power off, hold **Volume Up + Volume Down** and plug in
   the USB cable, then press **Volume Up**. Flash with Heimdall:
   ```bash
   heimdall flash --RECOVERY recovery.img --VBMETA vbmeta-disabled.img
   ```
   Don't use `--no-reboot`: if a session doesn't end properly, every normal
   boot goes back to Download mode. Odin on Windows also works: pack the two
   files with `tar -H ustar -cf recovery.tar recovery.img vbmeta-disabled.img`
   (rename the second to `vbmeta.img` first) and flash it in the `AP` slot.
4. As the tablet restarts, hold **Volume Up + Power** (cable plugged in)
   until the recovery appears. If OneUI or the old system boots first, it
   may replace the recovery.
5. **Factory reset → Format data/factory reset**, then **Advanced → Enable
   ADB**, **Apply update → Apply from ADB**, and:
   ```bash
   adb -d sideload lineage-24.0-*-UNOFFICIAL-gta4xlveu.zip
   ```
6. **Only for builds made before 23 December 2026:** write `dtbo` by hand.
   Their install script wrote it to `/dev/block/bootdevice/by-name/dtbo`,
   which doesn't exist in the LineageOS 24 recovery, so the install left
   the old `dtbo` in place and the tablet went straight to a Samsung logo
   with a barcode (Download mode) on every normal boot. Newer builds use
   SomethingOS's fork of the device tree, which fixes this. If you need it,
   still in the recovery:
   ```bash
   rm -rf /tmp/gta-dtbo && unzip -o lineage-24.0-*-UNOFFICIAL-gta4xlveu.zip dtbo.img -d /tmp/gta-dtbo
   adb push /tmp/gta-dtbo/dtbo.img /tmp/dtbo.img
   adb shell "dd if=/tmp/dtbo.img of=/dev/block/by-name/dtbo bs=1M && sync"
   adb reboot
   ```
7. **If the old system had a screen lock**, Android 15 and later keep
   factory reset protection (FRP) on after the format, and setting a screen
   lock fails ("Screen lock already changed", and "Cannot change credential
   while factory reset protection is active" in `adb logcat`). LineageOS's
   setup wizard can't turn it off. Remove the screen lock on the old system
   before switching, or, once SomethingOS is running (userdebug builds),
   blank the FRP partition and reboot; Android formats it again at boot:
   ```bash
   adb root
   adb shell settings get global secure_frp_mode   # 1 = FRP on
   adb shell "dd if=/dev/zero of=\$(getprop ro.frp.pst) bs=4096"
   adb shell sync
   adb reboot
   ```
   `dd` ends with "No space left on device" when it reaches the end of the
   partition, which is expected. After the reboot `secure_frp_mode` is `0`.
   Do this from the running system, not the recovery: `ro.frp.pst` points
   through `/dev/block/bootdevice` (on the Tab S6 Lite,
   `/dev/block/persistent`), which the LineageOS 24 recovery doesn't have,
   so `dd` there writes an ordinary file instead.
8. The first boot takes a few minutes. Check it's SomethingOS:
   `adb shell getprop ro.somethingos.version`.

If it doesn't boot, boot the recovery, enable ADB and pull
`/sys/fs/pstore/`: the logs there are from the previous boot, including the
recovery's install log (look for `package_extract_file` errors).
