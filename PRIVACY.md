# Privacy statement

DontForget stores task data locally on the Android device in a Room database. The app has no account system, backend, cloud synchronisation, analytics, advertising, tracking SDK, or network feature.

The Android manifest does not request the `INTERNET` permission. Jetpack Glance includes AndroidX WorkManager transitively for widget infrastructure, which contributes non-dangerous system entries such as network-state and boot handling to the merged manifest. DontForget does not schedule network work, open network connections, or transmit task data. Tasks are not intentionally sent to the developer or any third party. Device backup and restore behavior follows the Android backup rules included in the app; users can control device backup through Android system settings.

This statement describes the source prepared for version `1.0.0`. Any future feature that changes data handling must update this document and the release notes.
