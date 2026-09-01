# DontForget

DontForget is a small Android app I made because I wanted a simple **today widget** on my home screen.

That was basically the whole idea.

I liked the convenience of widgets from apps like Google Tasks or TickTick, but I didn’t want to sign in, sync anything to the cloud, or install a full productivity system just to see a few things I need to do today.

So DontForget is intentionally simple:

- add a task,
- assign it to a day,
- see today’s tasks on the home screen,
- tap a task in the widget when it’s done.

The app itself is mostly there to manage what appears in the widget.

## Screenshots

<p align="center">
  <strong>App</strong><br>
  <img src="assets/screenshots/current-app.png" width="320" alt="DontForget app screenshot">
</p>

<p align="center">
  <strong>Widget</strong><br>
  <img src="assets/screenshots/current-widget.png" width="320" alt="DontForget widget screenshot">
</p>

## What it does

- Shows today’s tasks in a Material You home-screen widget.
- Lets you complete tasks directly from the widget.
- Lets you quickly add tasks from the app or widget.
- Supports tasks assigned to specific days.
- Supports simple repeating tasks:
    - every day,
    - every X days,
    - selected days of the week.
- Keeps a history of completed tasks.
- Keeps overdue recurring occurrences visible until completed.
- Offers local settings for widget completion visibility, widget background and an end-of-day reminder.
- Uses Android dynamic colors and follows the system light/dark theme.

## What it deliberately doesn't do

DontForget isn't meant to be another Todoist.

There are no:

- accounts,
- cloud sync,
- analytics,
- ads,
    - cloud or remote notifications,
- collaboration features,
- tags,
- priorities,
- calendar integrations,
- productivity dashboards.

Everything stays on the device and the app doesn't request internet access.
The optional reminder is a local Android notification and requires the system notification permission.

## Requirements

- Android 12 / API 31 or newer.
- A launcher with Android widget support.

The app is mainly developed and tested on a Pixel running GrapheneOS.

## Build

Open the project in Android Studio, or use the Gradle wrapper:

```sh
./gradlew testDebugUnitTest assembleDebug
```

Instrumented tests:

```sh
./gradlew connectedDebugAndroidTest
```

## Install

APK builds are available under [GitHub Releases](https://github.com/jarzeckil/dontforget/releases).

Download the APK and install it on an Android 12+ device.

## Privacy

All tasks are stored locally in a Room database.

DontForget has:

- no `INTERNET` permission,
- no backend,
- no analytics,
- no tracking,
- no advertising SDKs.

See [`PRIVACY.md`](PRIVACY.md) for more details.

## Project scope

This is a small personal project, so I’m intentionally trying to keep it focused.

The current scope is documented in [`SPEC.md`](SPEC.md).

## Contributing

Bug reports and focused pull requests are welcome.

See [`CONTRIBUTING.md`](CONTRIBUTING.md).

## License

MIT — see [`LICENSE`](LICENSE).
