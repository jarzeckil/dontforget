# DontForget

DontForget is a small, private Android todo app built around a Material You daily-task widget. It keeps tasks on the device so the things to remember are visible without an account, cloud sync, ads, analytics, notifications, or network access.

## Screenshots

<p align="center">
  <strong>App</strong><br>
  <img src="assets/screenshots/current-app.png" width="320" alt="DontForget app screenshot">
</p>

<p align="center">
  <strong>Widget</strong><br>
  <img src="assets/screenshots/current-widget.png" width="320" alt="DontForget widget screenshot">
</p>

## Features

- Create, edit, complete, and delete tasks.
- Assign tasks to a date.
- Repeat tasks daily or every X days.
- Review completed tasks in history.
- Add and complete today's tasks from the home-screen widget.
- Light and dark system themes with Android dynamic colors.

## Requirements

- Android 12 (API 31) or newer.
- Android Studio with a JDK supported by the Android Gradle Plugin.
- A Pixel Launcher or compatible launcher for the widget.

## Build and test

Open the project in Android Studio or run the Gradle wrapper from the repository root:

```sh
./gradlew testDebugUnitTest assembleDebug
```

Instrumented tests require an Android 12+ emulator or device:

```sh
./gradlew connectedDebugAndroidTest
```

The release build is intentionally unsigned unless a local `keystore.properties` file is provided. See [`keystore.properties.example`](keystore.properties.example) and [`.github/workflows/release.yml`](.github/workflows/release.yml) for the signing flow used by GitHub Releases.

## Install a release

Download the APK attached to a [GitHub Release](https://github.com/jarzeckil/dontforget/releases), verify its SHA-256 checksum, and install it on an Android 12+ device. The first release is distributed as an APK for direct installation; no account or network connection is required at runtime.

## Privacy

DontForget is offline-first. Task data is stored in a local Room database. The application requests no `INTERNET` permission and includes no backend, analytics, advertising, tracking, or external service SDKs. Jetpack Glance brings a small set of AndroidX widget/WorkManager components transitively; DontForget does not schedule network work or transmit task data. See [`PRIVACY.md`](PRIVACY.md) for the complete privacy statement.

## Scope

This project intentionally stays within the MVP described in [`SPEC.md`](SPEC.md). It does not provide accounts, synchronization, notifications, categories, tags, priorities, calendar integration, or collaboration features.

## Contributing

Bug reports and focused pull requests are welcome. Please read [`CONTRIBUTING.md`](CONTRIBUTING.md) before making a change.

## License

DontForget is released under the MIT License. See [`LICENSE`](LICENSE).
