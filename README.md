<h1 align="center">DontForget</h1>

<p align="center">
  A tiny, offline Material You to-do widget for Android.<br>
  No account, no cloud, no internet permission — just today's tasks on your home screen.
</p>

<p align="center">
  <a href="https://github.com/jarzeckil/dontforget/releases/latest"><img src="https://img.shields.io/github/v/release/jarzeckil/dontforget?label=release" alt="Latest release"></a>
  <a href="https://github.com/jarzeckil/dontforget/actions/workflows/ci.yml"><img src="https://github.com/jarzeckil/dontforget/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <img src="https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white" alt="Android 12+">
  <a href="LICENSE"><img src="https://img.shields.io/github/license/jarzeckil/dontforget" alt="MIT license"></a>
</p>

<p align="center">
  <a href="https://github.com/jarzeckil/dontforget/releases/latest"><img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" height="60" alt="Get it on GitHub"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/jarzeckil/dontforget"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="60" alt="Get it on Obtainium"></a>
</p>

<table align="center">
  <tr>
    <th>App</th>
    <th>Widget</th>
  </tr>
  <tr>
    <td><img src="assets/screenshots/current-app.png" width="300" alt="DontForget app showing today's tasks"></td>
    <td valign="top"><img src="assets/screenshots/current-widget.png" alt="DontForget Today widget on the home screen"></td>
  </tr>
</table>

## Why

I wanted a simple **today widget** on my home screen. That was basically the whole idea.

Widgets from apps like Google Tasks or TickTick are convenient, but I didn't want to sign in,
sync anything to the cloud, or install a full productivity system just to see the few things
I need to do today. So DontForget is intentionally small:

1. add a task,
2. give it a day,
3. see it on your home screen,
4. tap it when it's done.

The app itself mostly exists to manage what the widget shows.

## Features

**Widgets**

- **Today** (square or resizable) — today's tasks; tap a task to complete it, tap **+** to add one.
- **Plan** (resizable) — overdue tasks, today, and the next 10 upcoming tasks grouped by date,
  in a scrollable list.
- Material You dynamic colors, light and dark theme following the system.

**Tasks**

- Tasks belong to a specific day; overdue tasks stay visible until you finish them.
- Simple repeats: every day, every X days, or selected days of the week.
- Finishing a repeating task early (e.g. from Plan) doesn't shift its schedule.
- Swipe to delete, with undo.
- History of completed tasks — un-complete anything from there.

**Settings**

- Keep or hide completed tasks on the Today widget.
- Dynamic or neutral app background.
- Optional end-of-day reminder (a local notification, 22:00 by default).

## What it deliberately doesn't do

DontForget isn't trying to be another Todoist. There are no accounts, cloud sync,
collaboration, tags, priorities, calendar integrations, productivity dashboards, analytics or ads.

If you need those, there are many great apps for that. This one stays small on purpose —
the scope is written down in [`SPEC.md`](SPEC.md).

## Install

Requires **Android 12 (API 31)** or newer and a launcher that supports widgets.

- **GitHub Releases** — download the signed `DontForget-vX.Y.Z.apk` from the
  [latest release](https://github.com/jarzeckil/dontforget/releases/latest) and install it.
  Each APK comes with a `.sha256` checksum file.
- **[Obtainium](https://github.com/ImranR98/Obtainium)** — add
  `https://github.com/jarzeckil/dontforget` to get update notifications straight from GitHub Releases.

After installing, long-press your home screen → **Widgets** → **DontForget** and pick a widget.

The app is mainly developed and tested on a Pixel running GrapheneOS with the default launcher.
Widget behavior can differ on other launchers — bug reports are welcome.

## Privacy

- Tasks are stored only on your device, in a local Room database.
- The app does **not** request the `INTERNET` permission and has no backend, analytics,
  tracking or advertising SDKs.
- The app itself asks only for notifications (for the optional reminder) and boot completed
  (to keep widgets and the reminder correct after a restart). The widget library (Jetpack Glance,
  via WorkManager) adds a few normal system entries such as network-state, but the app never
  opens a network connection.
- The app allows standard Android system backup. Whether tasks end up in a device or cloud
  backup depends on your system backup settings (e.g. Google backup or Seedvault), not on the app.

## Building from source

You need JDK 17 and the Android SDK with API 37 installed (or just Android Studio).

```sh
git clone https://github.com/jarzeckil/dontforget.git
cd dontforget
./gradlew testDebugUnitTest assembleDebug
```

The debug APK ends up in `app/build/outputs/apk/debug/`.

Instrumented tests (need a connected device or emulator):

```sh
./gradlew connectedDebugAndroidTest
```

Built with Kotlin, Jetpack Compose, Material 3, Jetpack Glance (widgets), Room and DataStore.

## Contributing

Bug reports and small, focused pull requests are welcome. Since the app is deliberately minimal,
please open an issue before working on a new feature, so we can check it fits [`SPEC.md`](SPEC.md).

When sending a pull request:

- run `./gradlew testDebugUnitTest assembleDebug`, plus `connectedDebugAndroidTest` when you touch UI, Room or widget code,
- add screenshots for visible UI or widget changes,
- don't add network access, tracking SDKs, secrets or build outputs.

## License

[MIT](LICENSE) © jarzeckil
