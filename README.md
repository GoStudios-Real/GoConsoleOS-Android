# GoConsoleOS Android

<p align="center">
  <img src="assets/banner.svg" alt="GoConsoleOS Android" width="100%" />
  <br/>
  <img src="assets/logo.svg" alt="GoConsoleOS Android logo" width="280" />
</p>

Companion apps for **GoConsoleOS** — the controller-first gaming console shell for Windows USB.

This repository contains full Android Studio source for the **GoConsoleOS** companion apps:

| App | Module | What it does |
|---|---|---|
| 🎮 **USB Controller** | `apps/touchscreen` | Touch gamepad for GoConsoleOS: two analog sticks, D-pad, A/B/X/Y, shoulder/trigger pads and Start/Back, streamed to the host over the LAN as input frames |
| 🖥️ **GoConsoleOS Mobile** | `apps/portable` | Bundles Portable USB, Link, USB Health and Cast on one device |
| 📱 **Account Portal** | `apps/account` | Account Center client: finds a console on Wi-Fi, opens the sign-in, devices, map, wallet, Game Pass subscriptions & gift cards in a WebView |
| 🤖 **GoAI** | `apps/goai` | The GoAI AI assistant (Android 12–16): chat, weather, images, code, research, games, cities & GoStudios Cloud accounts in a hardened WebView |
| ⌚ **Watch Companion** | `apps/watch` | Wear OS companion: discovers your console on Wi-Fi, shows connection status, Game Pass tier, game count — glanceable from your wrist |
| ☁️ **GoConsoleOS Cloud** | `apps/cloudgaming` | Cloud gaming client: find your GoConsoleOS host on the LAN, connect with the 6-character pairing code shown on the console (or scan the QR in Remote Play), browse the remote game library and stream games — runs on Android phones, **Android TV and Google TV Streamer** (leanback launcher, TV banner, D-pad focus navigation) |

### Google TV Streamer / Android TV

`apps/cloudgaming` (package `com.gostudios.console.cloud`) ships as a **single universal APK** that works on phones, tablets, Android TV and the **Google TV Streamer** (Android 14/15):

- `android.software.leanback` supported (not required) + `LEANBACK_LAUNCHER` intent filter — the app appears on the TV home screen
- 320×180 TV banner (`res/drawable/tv_banner.png`), landscape-locked, no touchscreen requirement
- Cleartext HTTP enabled so it can reach the console's LAN stream endpoint (`http://<host>:39101` / `:39210`)
- D-pad / remote-friendly UI: focusable cards with visible focus rings, auto-start LAN scan on launch

**Prebuilt APKs** live in [`dist/`](dist):

| File | Purpose |
|---|---|
| `dist/GoConsoleOS-Cloud-2.2.0-google-tv-streamer.apk` | Signed release build for sideloading on Google TV Streamer |
| `dist/GoConsoleOS-Cloud-2.2.0-google-tv-streamer-debug.apk` | Debug build for development |

**Pairing / connecting to the console** (replaces the old cloud-server endpoint — there is no hosted cloud; the console on your USB drive *is* the server):

1. Plug the GoConsoleOS USB into a PC, launch `GoConsoleOS.exe` (or `GoConsole.exe`) and open **Remote Play** (`M`). The right-hand panel shows a **QR code** and a **6-character code** (new codes every 10 minutes, or press *NEW CODE*).
2. In the app on the phone / Google TV Streamer, either type the console IP + code and press **Connect**, or scan the QR with your phone camera — `goconsoleos://connect?...` opens the app, fills everything in and connects automatically (verified against `POST http://<console>:39210/api/pair/verify`).
3. The library then loads from the console (`GET /api/games` on port **39210** — note this differs from the raw Link TCP port 39101).

**Install on Google TV Streamer:**

1. Enable *Developer options* → *USB debugging* / *Network debugging* (Settings → System → About → tap *Android TV OS build* 7×, then Developer options → Network debugging).
2. Pair adb: `adb pair <ip>:<port>` then `adb connect <ip>:<port>`
   or use *Downloader* / *Send files to TV* and open the APK directly.
3. `adb install -r dist/GoConsoleOS-Cloud-2.2.0-google-tv-streamer.apk`
4. Launch **GoConsoleOS Cloud** from the TV home screen (it shows up under Apps).

**Build from source:**

```bash
./gradlew :apps:cloudgaming:assembleRelease
# -> apps/cloudgaming/build/outputs/apk/release/cloudgaming-release.apk
```

The **GoConsoleOS Mobile** app features:

| Feature | What it does |
|---|---|
| 🖥️ **Portable USB** | Find your GoConsoleOS USB host on Wi-Fi and open the **Portable App** panel — a full launcher for host tools: GoUsbMaker, USB Health, Cast, GoAI, GoStore and Screenshot (`tools.list` / `tools.run`) |
| 📡 **GoConsoleOS Link** | LAN transport to browse and launch the host's game library over the same Wi-Fi (Steam Link style) |
| 🛡️ **USB Health** | Local on-device volume & health check plus the host's deep SMART report for portable USB drives (Android 13/16) |
| 📺 **GoConsoleOS Cast** | Screen-cast the device to the host / TV via the same transport |
| 🖧 **On-device server** | The device hosts its own **ACC** account API + **GoAI** assistant on HTTP port **39210** (`/api/acc/*`, `/api/goai`, `/api/info`) — same as the desktop console |

## Project layout

```
apps/portable/       # GoConsoleOS Mobile (Portable, Link, USB Health, Cast)
apps/touchscreen/    # GoConsoleOS USB Controller — touch gamepad app
apps/account/        # GoConsoleOS Account Portal — WebView client
apps/goai/           # GoAI assistant — chat + info in a WebView
apps/watch/          # Watch Companion — Wear OS status + discovery
apps/cloudgaming/    # GoConsoleOS Cloud — cloud gaming (phones, Android TV, Google TV Streamer)
dist/                # Prebuilt APKs (Google TV Streamer release + debug)
shared/              # SDK: discovery, LAN transport, models, input packer (zero third-party deps)
docs/                # PROTOCOL.md, HOST.md
.github/workflows/   # CI that builds all APKs on every push
```

The SDK (`/shared`) depends only on the Android framework and `org.json`
(part of the OS), so it compiles with the stock Android toolchain. It also
contains `ControllerInput`, the `FRAME_INPUT` payload packer shared by the
touch gamepad.

## Protocol summary

```
UDP :39100   discovery    GCS hello → hosts reply with a JSON beacon
TCP :39101   streaming    control lines + length-prefixed binary frames (JPEG, USB, cast)
```

Control messages include `hello`, `games.list`, `games.launch`, `usb.list`,
`pair`, `cast.start`/`cast.stop`, and the Portable App panel's `tools.list`
(fetch the remote tool catalogue) and `tools.run` (run a tool by id).

See [docs/PROTOCOL.md](docs/PROTOCOL.md) for the wire format and
[docs/HOST.md](docs/HOST.md) for the Windows host service.

## Building

Open this folder in Android Studio and Run, or on any machine with the Android
SDK + JDK 11:

```bash
./gradlew :apps:portable:assembleDebug :apps:touchscreen:assembleDebug
# -> apps/portable/build/outputs/apk/debug/...
# -> apps/touchscreen/build/outputs/apk/debug/...
```

CI builds both debug APKs on every push to `main`.

## Windows host side

The matching host component lives in the **GoConsoleOS** main repo under
`src/GoConsoleOSOS.Link/` — it answers discovery beacons, serves the game
library, streams health and accepts Casts through the same socket transport.

## License

Copyright © 2026 GoStudios. All rights reserved.

Proprietary GoStudios software. Provided for educational and personal use; redistribution or commercial use requires permission.

**GoConsoleOS™** and the **GoConsoleOS logo** are trademarks of GoStudios. Other product names and trademarks are the property of their respective owners.

---

## OpenCode

This repository is maintained with [OpenCode](https://opencode.ai).
Hub: https://gostudios-real.github.io/
