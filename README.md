# DontForget

[![CI](https://github.com/jarzeckil/dontforget/actions/workflows/ci.yml/badge.svg)](https://github.com/jarzeckil/dontforget/actions/workflows/ci.yml)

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
- Adds a separate resizable **Plan** widget: overdue tasks, today, and the next
  10 future tasks grouped by date, with a scrollable list and no date horizon.
- Plan shows only the oldest unfinished occurrence of each recurring series.
  Tap a row to finish it early without shifting its schedule; undo in Completed.
  Its header mirrors Today, opens Plan and + creates a task for today. Completed
  tasks always disappear from the Plan widget, regardless of the Today widget setting.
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

Tasks are stored locally, the app has no cloud sync, and it doesn't request internet access. Android system backup behavior is described in the privacy statement.
The optional reminder is a local Android notification and requires the system notification permission.

## Requirements

- Android 12 / API 31 or newer.
- A launcher with Android widget support.

The primary target is a Pixel running GrapheneOS. Widget behavior can vary between launchers.

## Build

Open the project in Android Studio, or use the Gradle wrapper:

```sh
./gradlew testDebugUnitTest assembleDebug
```

The command-line build requires JDK 17 and an Android SDK with API 37 installed.

Instrumented tests:

```sh
./gradlew connectedDebugAndroidTest
```

## Install

Signed APKs are published under [GitHub Releases](https://github.com/jarzeckil/dontforget/releases). Until the first release is published, build the app from source.

Download the APK and install it on an Android 12+ device.

Maintainer instructions for signing and publishing a release are in [`RELEASING.md`](RELEASING.md).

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
