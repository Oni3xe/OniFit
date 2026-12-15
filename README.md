# OniFit

A private, offline workout tracker for Android with a cyberpunk HUD look.

OniFit is part of the **Oni suite**, a set of Android apps built on [ChromeKit](https://github.com/Oni3xe/ChromeKit), so it shares its look and themes with OniLauncher and the other Oni apps.

<p align="center"><img src="docs/screenshots/create.webp" alt="OniFit create workout" width="260"> &nbsp; <img src="docs/screenshots/recovery.webp" alt="OniFit recovery" width="260"></p>

## Features

- **Build workouts on a body map**: tap a muscle group, then add exercises with sets, reps and weight. Saved exercise names autocomplete.
- **Log sessions**: tap to log each set, with a rest timer, editable reps and weight, and one-tap extra sets. A running workout survives an app restart.
- **History** of every finished session and its sets.
- **Stats**: streaks, total sets, reps and volume, and max weight per muscle group and exercise.
- **Recovery**: the body map glows by how recovered each muscle is, with a per-muscle breakdown. Full recovery time is adjustable (24, 48 or 72 h).
- **Exercise library** to rename, edit and clean up exercises.
- **Backup**: export and import everything as a JSON file.
- **kg or lb**, Gym Bro or Scientific muscle names, and a male or female body.
- **Themes, glass and shadow** in Settings, or follow the theme of OniLauncher.

## Privacy

- No internet permission and no storage permission. No ads, analytics, crash reporting or Play Services.
- Everything stays in the app's private database. Backups only go where you save them.

## Install

Download the latest APK from the [GitHub releases page](https://github.com/Oni3xe/OniFit/releases/latest). F-Droid and Play Store releases are planned.

Runs on Android 8.0+ (minSdk 26).

## Build

Requirements: JDK 21 and Android SDK platform 37.

```bash
git clone --recurse-submodules https://github.com/Oni3xe/OniFit.git
cd OniFit
./gradlew assembleDebug         # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest     # unit tests (screenshots land in app/build/reports/shots)
./gradlew lintDebug             # lint
```

Already cloned without submodules? Run `git submodule update --init`.

### ChromeKit

[ChromeKit](https://github.com/Oni3xe/ChromeKit) is a git submodule at `chromekit/`, pinned to v1.6.0. It provides the design tokens, themes, fonts and shared HUD components. The token files listed in [`chromekit.json`](chromekit.json) are generated, so don't edit them by hand:

```bash
python3 chromekit/tools/gen_tokens.py --config chromekit.json --root .            # regenerate
python3 chromekit/tools/gen_tokens.py --config chromekit.json --root . --check    # verify
python3 chromekit/tools/check_standard.py --config chromekit.json --root .        # design rules
```

## License

OniFit is free software under the [GNU General Public License v3.0](LICENSE).

The Rajdhani and JetBrains Mono fonts come with ChromeKit under the SIL Open Font License 1.1 (see `chromekit/fonts/`).

The OniFit name and logo are not covered by the licence. If you publish a fork, please give it a different name and icon.
