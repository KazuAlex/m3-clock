# M3 Clock

An open source clock for Android, with Material 3 design: alarms, world clock, timer, stopwatch and bedtime.

No ads, no tracking, and no access to the Internet.

| Alarms | Editor | Ringing | Math challenge |
|:---:|:---:|:---:|:---:|
| ![List of alarms](fastlane/metadata/android/en-US/images/phoneScreenshots/1.png) | ![Alarm editor with its dial](fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![Alarm ringing](fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) | ![Sum to solve to dismiss the alarm](fastlane/metadata/android/en-US/images/phoneScreenshots/4.png) |
| **World clock** | **Timer** | **Bedtime, dark theme** | **Widgets** |
| ![Time in four cities](fastlane/metadata/android/en-US/images/phoneScreenshots/5.png) | ![Timer running](fastlane/metadata/android/en-US/images/phoneScreenshots/6.png) | ![Bedtime and wake-up time](fastlane/metadata/android/en-US/images/phoneScreenshots/7.png) | ![Two of the seven widgets](fastlane/metadata/android/en-US/images/phoneScreenshots/8.png) |

## Features

- **Alarms** that show on the lock screen and ring after a restart, even before the phone is unlocked
- **Reminders** that ring once, on the date you pick
- **Pause** for an alarm that repeats, until the day you choose
- **Skip once**, to silence only the next ring of an alarm that repeats, also from a notification two hours before
- **Challenges** to dismiss an alarm: solve sums, or scan a QR code you chose
- **"Are you awake?"** once an alarm is stopped: without an answer within a minute, it is snoozed
- **Sound and vibration** for each alarm: the phone's alarm sounds or your own file, rising volume, four vibrations
- **World clock** with a city search that works offline
- Several **timers** at once, with presets, and **stopwatch** with the fastest and slowest laps
- **Bedtime** with a reminder and Do Not Disturb
- **Seven widgets** and a screen saver
- On **tablets** and unfolded phones, the tabs on the side and two panes at once
- **Twelve colors**, light and dark themes, and an app icon that can match
- In **English**, **French**, **German**, **Italian**, **Portuguese** (Brazil and Portugal) and **Spanish**

## Install

M3 Clock needs Android 8.0 or later. It is not in an app store yet, so for now you have to build it.

You need JDK 21 and the Android SDK. With a phone connected and USB debugging on:

```sh
git clone https://gitlab.com/KazuAlex/m3-clock.git
cd m3-clock
./gradlew installDebug
```

## Develop

The app is written in Kotlin with Jetpack Compose.

| Command | What it does |
|---|---|
| `./gradlew testDebugUnitTest` | Runs the tests, without a phone |
| `./gradlew spotlessApply` | Formats the code |
| `./gradlew spotlessCheck lintDebug` | Checks the format and runs Android Lint |
| `./gradlew assembleRelease` | Builds the release APK, unsigned |

The code is in `app/src/main/kotlin/io/gitlab/kazualex/m3clock`:

- `model`: the rules of the clock, without anything from Android
- `data`: saves the state of the app
- `system`: alarms, sounds, notifications and services
- `ui`: the screens
- `widget`: the home screen widgets

To add a language, translate `app/src/main/res/values/strings.xml` into a new `values-xx` folder, then add it to `LANGUAGES` in `Languages.kt`.

The cities are in `app/src/main/res/raw/cities.txt`, already named in twelve languages. `tools/city_names.py` fills in their names. To correct one, add it to `tools/city_names_fixes.txt` and run the script again.

GitLab runs the tests, the format check and Android Lint on every push and merge request.

### Commits

Commit messages follow [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/):

```
<type>[(scope)][!]: <description>

[body]

[footers]
```

| Type | For |
|---|---|
| `feat` | A new feature |
| `fix` | A bug fix |
| `docs` | The documentation only |
| `refactor` | Code that changes, but not what the app does |
| `perf` | Better performance |
| `test` | The tests only |
| `build`, `ci` | The build and its libraries, the GitLab jobs |
| `chore` | Everything else |

- One change per commit, in English, with a short description in the imperative: `fix(timer): keep the start button visible on small tablets`.
- The scope is optional: the part of the app, like `alarm`, `world`, `timer` or `widget`.
- A breaking change has a `!` before the colon, or a `BREAKING CHANGE:` footer that explains it.

### Release

Push to `main`, wait for the tests to pass, then start one of these jobs by hand in the pipeline:

| Job | For | Example |
|---|---|---|
| `release-patch` | Fixes | 0.1.0 → 0.1.1 |
| `release-minor` | New features | 0.1.0 → 0.2.0 |
| `release-major` | A big change | 0.1.0 → 1.0.0 |

It raises `versionCode` and `versionName`, moves the "Unreleased" changes of the [changelog](CHANGELOG.md) under the new version, commits all this to `main`, builds and signs the app, creates the tag and publishes the APK in the [releases](https://gitlab.com/KazuAlex/m3-clock/-/releases). The App Bundle for the Play Store is in the files of the job. Run `git pull` afterwards to get the commit.

A version that was never released keeps its number, whatever the job. This is the case of the first one, and of a release that failed after its commit: start it again from a new pipeline.

The job has to be allowed to push: in Settings > CI/CD > Job token permissions, select "Allow Git push requests to the repository".

It also needs a signing key, created only once:

```sh
keytool -genkeypair -keystore m3-clock.jks -alias m3-clock -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 m3-clock.jks; echo
```

Keep the file and its password somewhere safe: without them, the app can no longer be updated. Then add two variables in Settings > CI/CD > Variables, both masked and protected, with "Expand variable reference" off:

- `RELEASE_KEYSTORE`: what the second command printed
- `RELEASE_KEYSTORE_PASSWORD`: the password of the key

#### GitHub

[GitHub](https://github.com/KazuAlex/m3-clock) is a copy: everything happens on GitLab. A push mirror copies the code, and the release jobs copy the release with its APK. For this, they need a third variable, masked and protected:

- `GITHUB_TOKEN`: a fine-grained token limited to the repository, with read and write access to its contents

If GitHub was unavailable during a release, start the `github-release` job. It copies the latest release.

Found a problem? [Open an issue](https://gitlab.com/KazuAlex/m3-clock/-/issues).

## License

Copyright © 2026 KazuAlex

M3 Clock is free software under the [GNU Affero General Public License](LICENSE), version 3 or later. It comes with no warranty.

- The city list comes from [GeoNames](https://www.geonames.org), shortened to the main cities, under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
- The names of the cities in other languages come from [Unicode CLDR](https://cldr.unicode.org), under the [Unicode License v3](app/src/main/res/raw/license_unicode.txt), from [Wikidata](https://www.wikidata.org), under CC0, and from GeoNames.
- The icons are [Material Symbols](https://fonts.google.com/icons) by Google, under Apache 2.0.
- The app's About page lists the libraries it uses, with their licenses.
