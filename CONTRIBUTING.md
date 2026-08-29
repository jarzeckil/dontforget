# Contributing to DontForget

Thank you for helping improve DontForget. Keep changes small and aligned with the MVP in [`SPEC.md`](SPEC.md).

## Before opening a pull request

1. Explain the user-facing problem and the smallest appropriate solution.
2. Run `./gradlew testDebugUnitTest assembleDebug`.
3. Run `./gradlew connectedDebugAndroidTest` when changing Compose UI, Room, or widgets.
4. Check that no `INTERNET` permission, network SDK, secret, keystore, or generated build output was added.

Please include screenshots for visible UI or widget changes. Avoid unrelated formatting or feature work in the same pull request.
