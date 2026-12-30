# Zenn Manager +

Android file-manager starter app built with Kotlin and Jetpack Compose.

## Build

Open the repository in Android Studio (Gradle 8.9, JDK 17, Android SDK 35), or run:

```sh
gradle assembleDebug
```

`applicationId` is `com.zenn.managerplus`, minimum SDK is 24, target SDK is 34,
and `VERSION_NAME` is maintained in `gradle.properties`.

The app includes internal-storage browsing, sorting, search, grid/list layout,
favorites/recent items, basic file and folder creation/rename/delete, a text
editor, ZIP create/extract for filesystem files, and persisted SAF tree access.
Full storage access is separately requested through Android's settings screen.

## SAF and Android protected folders

The system document picker owns SAF grants. Android versions and OEM pickers may
prevent selecting `Android/data` or `Android/obb`; an app cannot promise access
to these locations through SAF when the platform blocks the selection. Root or
an authorized Shizuku-based implementation would be a separate feature.

## Release signing

Do not commit `app/zenn-release.jks` or any private signing key. Tag releases
are signed using the repository Actions secrets `ZENN_SIGNING_KEY_BASE64`,
`ZENN_SIGNING_STORE_PASSWORD`, `ZENN_SIGNING_KEY_ALIAS`, and
`ZENN_SIGNING_KEY_PASSWORD`. The key must be securely generated and retained by
the repository owner; replacing it prevents in-place upgrades for existing
installations. Pushes to `main` produce a debug build only. A tag release fails
if signing secrets are absent rather than publishing an unsigned or newly
generated key.

Database storage is not currently used; preferences retain stable key names
(`zenn_manager_prefs`, `favorites`, `recent`, `show_hidden`, and `tree_uri`).