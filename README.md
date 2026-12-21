# Table Poker Chips

Open-source poker chips for Android: play No-Limit Texas Hold'em with friends at a real table, with real cards and one phone instead of chips.

## Install

[<img src=".github/badges/obtainium.png" alt="Get it on Obtainium" height="56">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22benqsz.tablepokerchips%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fbenqsz%2Ftable-poker-chips%22%2C%22author%22%3A%22benqsz%22%2C%22name%22%3A%22Table%20Poker%20Chips%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Afalse%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22filterReleaseTitlesByRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22filterReleaseNotesByRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22verifyLatestTag%5C%22%3Afalse%2C%5C%22sortMethodChoice%5C%22%3A%5C%22date%5C%22%2C%5C%22useLatestAssetDateAsReleaseDate%5C%22%3Afalse%2C%5C%22releaseTitleAsVersion%5C%22%3Afalse%2C%5C%22trackOnly%5C%22%3Afalse%2C%5C%22versionExtractionRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22matchGroupToUse%5C%22%3A%5C%22%5C%22%2C%5C%22versionDetection%5C%22%3Atrue%2C%5C%22releaseDateAsVersion%5C%22%3Afalse%2C%5C%22useVersionCodeAsOSVersion%5C%22%3Afalse%2C%5C%22apkFilterRegEx%5C%22%3A%5C%22table-poker-chips-%5C%22%2C%5C%22invertAPKFilter%5C%22%3Afalse%2C%5C%22autoApkFilterByArch%5C%22%3Atrue%2C%5C%22minimumUpdateAgeDays%5C%22%3A%5C%22%5C%22%2C%5C%22appName%5C%22%3A%5C%22Table%20Poker%20Chips%5C%22%2C%5C%22appAuthor%5C%22%3A%5C%22benqsz%5C%22%2C%5C%22shizukuPretendToBeGooglePlay%5C%22%3Afalse%2C%5C%22allowInsecure%5C%22%3Afalse%2C%5C%22allowedSigningCertHashes%5C%22%3A%5C%22BC%3AE5%3A2D%3A2C%3A91%3A6F%3A21%3AA8%3A77%3A2E%3A70%3AAC%3ABC%3A1B%3A4C%3A3E%3A83%3AAD%3A42%3A72%3ADF%3A81%3AF3%3A6E%3A7A%3A81%3A7F%3AEC%3A11%3A50%3A8A%3ABB%5C%22%2C%5C%22exemptFromBackgroundUpdates%5C%22%3Afalse%2C%5C%22skipUpdateNotifications%5C%22%3Afalse%2C%5C%22about%5C%22%3A%5C%22Open-source%20poker%20chips%20for%20a%20real%20table%5C%22%2C%5C%22refreshBeforeDownload%5C%22%3Afalse%2C%5C%22includeZips%5C%22%3Afalse%2C%5C%22zippedApkFilterRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22includeTarballs%5C%22%3Afalse%2C%5C%22tarballedApkFilterRegEx%5C%22%3A%5C%22%5C%22%7D%22%2C%22overrideSource%22%3Anull%7D)
[<img src=".github/badges/github.png" alt="Get it on GitHub" height="56">](https://github.com/benqsz/table-poker-chips/releases/latest)

## Principles

- **No permissions.** No internet, no notifications: the app cannot send anything anywhere. See [Privacy](PRIVACY.md).
- **Open source only.** No Google Play Services, no analytics, no crash reporting to third parties.

## Build

Requires a JDK to start Gradle and the Android SDK. The release build runs on JDK 25.

```sh
gradlew check                     # test, check formatting and lint
gradlew build                     # build APK
gradlew spotlessApply             # format code
gradlew :app:installDebug         # install on a connected device or emulator
gradlew :app:installOptimized     # release build signed with debug key
```

## Signing certificate

```text
benqsz.tablepokerchips
BC:E5:2D:2C:91:6F:21:A8:77:2E:70:AC:BC:1B:4C:3E:83:AD:42:72:DF:81:F3:6E:7A:81:7F:EC:11:50:8A:BB
```

## License

Copyright (C) 2026 benqsz

The code is free software under the [GNU General Public License, version 3](LICENSE) only.
