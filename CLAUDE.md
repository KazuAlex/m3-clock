# M3 Clock

An Android clock app: alarms, world clock, timer, stopwatch, bedtime, seven widgets and a screen saver. Kotlin and Jetpack Compose, one Gradle module (`app`), package `io.gitlab.kazualex.m3clock`, Android 8 (API 26) or later. `README.md` covers the features, the commands and the release.

## Working here

- When the user asks a question ("is it possible to…"), answer it and wait. Write code only once they ask for it.
- Commit after each finished step, without asking. Never push: the user does it.
- One change per commit. The message follows Conventional Commits, in English and in the imperative ("feat(world): show the chosen cities first in the list"). `README.md` lists the types.
- Every change comes with tests. Before each commit, run:

  ```sh
  ./gradlew spotlessApply spotlessCheck lintDebug testDebugUnitTest assembleDebug
  ```

- A change that users can notice also gets a line under "Unreleased" in `CHANGELOG.md`, see [Changelog](#changelog).
- For a visible change, also look at it on an emulator. Use `adb -s emulator-5554`: the user's own phone may be connected, and it is off limits unless they ask.
- The code, comments, commits and `README.md` are in English. `TODO.md`, if present, is the user's own list, in French and kept out of Git: update it, never commit it.
- `m3-clock.jks` is the signing key. It is ignored by Git: never open, copy or commit it.
- The screens follow a design named "M3 Clock" in the user's claude.ai artifacts. When they say that the design has changed, read it again first.

## Architecture

The app's whole state is one immutable `AppState`, saved as JSON with DataStore. Everything else is derived from it.

| Package | Role |
|---|---|
| `model` | The rules, as pure functions on `AppState`. No Android classes, and the time is always a parameter. |
| `data` | `ClockRepository` changes and saves the state, `AppStateStore` reads and writes the file. |
| `system` | What touches the phone: planned wake-ups, ringing, notifications, Do Not Disturb, launcher icon. |
| `ui` | The Compose screens. `M3ClockApp` holds the navigation, `ui/components` the shared parts. |
| `widget` | The home screen widgets: `RemoteViews` with XML layouts, not Compose. |

- Every change goes through `ClockRepository.update`. It saves the state, then `ClockSystem.apply` brings the wake-ups, the ringing service, the notifications and the widgets in line with it. Do not call those directly from a screen.
- At each planned wake-up, `tick()` calls `AppState.advance(now, zone)`, which makes everything due happen. Calling it early or twice must change nothing. A new kind of timed event belongs in both `advance` and `nextOtherEventAt`.
- `windowLayout()` tells a phone from a wide or a tall tablet. On a tablet, `TabletScreen` replaces the pages of the phone: `ui/tablet` has the tab rail and puts the same parts in two panes. Check a change on both.
- There is no dependency injection library: `M3ClockApplication` creates the shared objects, reached with `context.clockApplication`.

## Easy to break

- **Saved state.** Users keep their file from one version to the next. New fields of `AppState` and its parts need a default value, and existing names must not change.
- **City ids.** `City.id` is the English name and the country ("Paris FR"), and it is saved. Renaming a city in English removes it from the users' clocks, unless `AppStateStore` converts the old id.
- **Before the first unlock.** Alarms must ring after a restart while the phone is still locked. What they need (state, sounds) is in device-protected storage, and their components are `directBootAware`.
- **Service start.** The ringing service does not start at boot, because Android would mute it: a planned wake-up starts it.
- **Launcher icon.** `setLauncherIcon` may only run while the app is not on screen. Each `ThemeColor` has its own `activity-alias` in the manifest.
- **Launch screen colors.** `values/colors.xml` repeats colors of `ThemeColors.kt`. `SplashColorsTest` compares them.
- **F-Droid.** Only free libraries, no Google services, no tracking, no Internet permission.
- **Credits.** A new library, font or data source goes in `AboutScreen.kt`. Data and assets also go in `README.md`.
- **Version.** The release jobs raise `versionCode` and `versionName`, and name the versions in the changelog: do not do it by hand.

## Decided by the user

- Do not add cities to the list.
- The sound list shows the phone's own alarm sounds, without categories. It does not open Android's sound picker.
- The app does not bypass the phone's alarm volume.
- The app starts in the phone's language, which can be changed in its settings and in Android's.

## Languages

The app is in English (`values`), German, Spanish, French, Italian, and Portuguese for Brazil and for Portugal. Lint fails when a text is missing in one of them, so add each new text to every `strings.xml`.

To add a language:

1. Translate `values/strings.xml` into `values-xx/strings.xml`, with all the plural forms of the language.
2. Add it to `LANGUAGES` in `model/Languages.kt`.
3. Translate `raw/changelog.md` into `raw-xx/changelog.md`.
4. Write `title.txt`, `short_description.txt` (80 characters at most) and `full_description.txt` in `fastlane/metadata/android/xx-XX`.
5. Add it to the list of languages in `README.md` and at the end of every `full_description.txt`.
6. Check every screen on an emulator for cut texts. To switch language:

   ```sh
   adb -s emulator-5554 shell cmd locale set-app-locales io.gitlab.kazualex.m3clock --user 0 --locales de
   ```

## Changelog

The app shows it after an update, and in Settings > M3 Clock. The release jobs move "Unreleased" under the new version (`scripts/release-changelog.sh`).

- Add each line to `CHANGELOG.md`, to its copy `app/src/main/res/raw/changelog.md`, and translated to every `raw-xx/changelog.md`, in the same order. `ChangelogTest` compares them.
- Only the lines are translated. The titles (`## Unreleased`, `### Added`, `### Changed`, `### Fixed`) stay in English: the app reads them.
- Write for the users: what they see, in one or two short sentences, on a single line. No tests, tools or refactoring.

## Cities

`app/src/main/res/raw/cities.txt` has one city per line, largest first. Its columns are named in its first line without `#`. An empty name means "same as in English". The names are already there in Polish, Russian, Chinese, Japanese, Arabic and Hindi, for later translations of the app.

- To correct a name other than English or French, add it to `tools/city_names_fixes.txt` **and** to `cities.txt`. `tools/city_names.py` rebuilds the names from the web, and only keeps the corrections of the first file. It downloads about 250 MB: do not run it for a few names.
- French names, countries and time zones are corrected in `cities.txt` only.
- The sources have mistakes: Wikidata may name another city or a district, and GeoNames has some wrong time zones. Check a correction against a second source.

## Tests

They run on the computer with JUnit 4 and Robolectric, without a phone.

- `AppRobot` shows the whole app over a state kept in memory: use it to test screens. `at("2026-12-21T07:00")` gives a time in Paris.
- For a tablet, give `AppRobot` a window (`WIDE` or `TALL`), and use `resize` to turn it. See `TabletNavigationTest`.
- The city search runs in the background: wait for its results, like `waitFor` in `WorldTest`.
- To run one class (keep the quotes, for zsh):

  ```sh
  ./gradlew :app:testDebugUnitTest --tests '*WorldTest'
  ```

- Spotless also adds the license line to Kotlin files. Lint treats warnings as errors: fix them rather than silence them.

## Repositories

Everything happens on GitLab (`origin`), where the tests run on each push. GitHub is only a mirror: do not push or open anything there. The user starts the releases by hand in GitLab, and each one adds a commit to `main`, so `git pull` is needed afterwards.
