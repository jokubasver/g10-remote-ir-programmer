# G10 Remote IR Programmer

An Android TV app for programming the IR buttons (**Power, Volume +, Volume −, Mute, Input**) on Google G10/G20 BLE reference remotes (such as the onn. 4K TV Box remote) directly over Bluetooth LE — without needing Google's Axel app or hardware Keystore attestation.

Built for LineageOS / custom Android TV ROMs where stock remote IR setup fails (for example, `CANNOT_ATTEST_IDS` in `com.google.android.tv.axel`).

## Screenshots

| Built-in Presets & EDID Auto-Detection | Online IRDB Browser |
| :---: | :---: |
| ![Built-in presets and EDID detection](docs/screenshots/main-builtin.png) | ![Online IRDB browser](docs/screenshots/online-irdb.png) |

## Features

- **HDMI EDID TV auto-detection** — Reads the connected TV's brand and manufacture year via `Display.getDeviceProductInfo()` and pins matching presets at the top.
- **Built-in offline presets** — Common TVs (Samsung, LG, Sony, Philips RC6/RC5, TCL/Roku, Hisense, Vizio, Panasonic, Toshiba, Sharp, Insignia) and Soundbars/AVRs (Denon/Marantz, Yamaha, Samsung, LG, Vizio).
- **Online IRDB browser** — Fetches 600+ brands and 3,200+ code sets on demand from [`probonopd/irdb`](https://github.com/probonopd/irdb), filtered to TV & Audio by default.
- **Per-button selection & partial clear** — Toggle individual buttons on or off so you can mix devices (e.g. TV Power/Input + AVR Volume/Mute) or reset specific buttons back to Bluetooth/CEC.
- **D-pad friendly Android TV UI** — Works directly on the TV with the already-paired remote (no unpairing or re-pairing required).
- **Lightweight** — ~37 KB APK, pure Android SDK, no third-party dependencies.

## Supported Remotes

Any Bluetooth LE remote implementing Google's G10/G20 IR GATT service (`d343bfc0-5a21-4f05-bc7d-af01f617b664`), including the onn. TV Box 4K (2021) (`dopinder`) remote and other G10/G20 reference remotes.

Requires Android 12+ (API 31+).

## Supported IR Protocols

`NEC` / `NEC1` / `NEC2` (8-bit & 16-bit extended), `Samsung32` (`NECx1`/`NECx2`), `Sony12` / `Sony15` / `Sony20`, `Philips RC5`, `Philips RC6`, `Panasonic` (`Kaseikyo`), `Sharp` / `Denon`, `JVC`, `RCA`, `Apple`.

## Installation

Download the latest APK from [Releases](../../releases) and sideload it, or install via ADB:

```bash
adb install G10IrProgrammer-v1.0.apk
```

Open **G10 IR Programmer** from the TV launcher, allow the Bluetooth / Nearby Devices permission, choose your TV (or browse **Online IRDB**), toggle the buttons you want, and select **Program Selected**.

## Building from Source

Requires Android SDK (`build-tools` + `platforms/android-36`) and JDK 11+.

On Windows (PowerShell):

```powershell
.\build.ps1
```

## Credits

- [`probonopd/irdb`](https://github.com/probonopd/irdb) — Community IR code database
- [`Genius1237/g10-ir`](https://github.com/Genius1237/g10-ir) — Documentation of the G10 BLE IR GATT characteristics and packet format

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
