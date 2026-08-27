# DontForget

DontForget is a small, private Android todo app built around a Material You daily task widget. It keeps tasks on the device so the things to remember are visible without an account, cloud sync, ads, analytics, notifications, or network access.

## Screenshots

Screenshots will be added here before the first public release.

## Features

- Create, edit, complete, and delete tasks.
- Assign tasks to a date.
- Repeat tasks daily or every X days.
- Review completed tasks in history.
- Add and complete today’s tasks from the 2×2 home-screen widget.
- Light/dark system theme with Android dynamic colors.

## Build

Open the project in Android Studio or run:

```sh
./gradlew assembleDebug
```

Run JVM tests with:

```sh
./gradlew test
```

Instrumented tests require an Android 12+ emulator or device:

```sh
./gradlew connectedAndroidTest
```

## Privacy

DontForget is offline-first. Task data is stored in a local Room database. The application requests no `INTERNET` permission and includes no backend, analytics, advertising, tracking, or external service SDKs.
