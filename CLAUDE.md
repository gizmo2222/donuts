## Design context

Users, brand, look and the accessibility bar are in `.impeccable.md`. Read it before UI work.

## What this is

Donuts for Steven: an Android match-3 game in Kotlin (min API 26). One module, `app`. The two screens
are plain hardware-drawn `View`s: all drawing, touch, TalkBack and saving runs on the main thread, and a screen stops
drawing when nothing moves (`Stillness`). There are no layouts, Compose or web views. Game rules (`GameBoard` and the
small pure helpers) have no Android types and are unit tested on the JVM. Released through Google Play closed testing;
see the README for the release checklist.

## Build, run and test

All commands are PowerShell 5.1, run from the repository root. The build scripts dot-source `tools\env.ps1`, which sets
`$env:JAVA_HOME` to the JDK that ships with Android Studio when it is not set, and `$env:ANDROID_HOME` from the
main checkout's `local.properties` when working in a git worktree; `emu.ps1` and `release.ps1` use it too, and
`$envSdk` is the SDK folder it found.

| Do | Command |
|---|---|
| Build the debug APK (`app\build\outputs\apk\debug\app-debug.apk`) | `.\tools\check.ps1 -Quiet` |
| Build and run the unit tests (the full suite) | `.\tools\check.ps1 -Test -Quiet` |
| Run only some test classes | `.\tools\check.ps1 -Quiet -Tests 'com.donuts.game.GameInputTest'` |
| Line and branch coverage per file (`-Lines` lists uncovered lines) | `.\tools\coverage.ps1 -Quiet` |
| Mutation check one file against its tests | `.\tools\mutate.ps1 -File GameBoard.kt -Tests 'com.donuts.game.GameBoardTest'` |
| Start an emulator (`Pixel_8a` default, or `-Avd 10_Tablet`) | `.\tools\emu.ps1 Start` |
| Install the debug build and launch it | `.\tools\emu.ps1 Install` |
| Screenshot into `build\shots` | `.\tools\emu.ps1 Shot -Name board` |
| Tap, drag a chain, or plant a saved board (`-Board 'v1;...'`) on the emulator | `.\tools\emu.ps1 Drag -Path '100,900 200,900 300,900'` |
| Render every screen state at six sizes, no emulator (`build\shots\gallery`) | `.\tools\gallery.ps1 -Quiet` |
| Run the balance simulation, 250 scripted games (`build\balance`) | `.\tools\balance.ps1 -Quiet` |
| Colour-blind check of the donut colours and the gallery shots (`build\shots\colorblind`) | `.\tools\colorblind.ps1 -Quiet` |
| Play Families check of the release manifest and libraries (no AD_ID, network or ad SDK; `release.ps1` runs it) | `.\tools\families-check.ps1 -Quiet` |
| Stop the emulator and the adb server | `.\tools\emu.ps1 Stop` |
| Raise the version for a Play upload | `.\tools\bump-version.ps1 -Name 2.0.5` |
| Build the signed release bundle | `.\release.ps1` |
| Upload the bundle to Play | `.\gradlew.bat publishReleaseBundle` |
| Regenerate the doc map (`docs\DOC-MAP.md`) | `.\tools\code-map.ps1 -UpdateDoc docs\DOC-MAP.md` |

Unit tests live in `app\src\test\java\com\donuts\game` and all run on the JVM: the rules tests are plain JUnit,
the view, activity and saved-game tests run under Robolectric 4.18.1. `BalanceSim` and `ScreenGallery` run only through
`balance.ps1` and `gallery.ps1`. There are no instrumented tests and no CI.

## Code map

The map is `docs\DOC-MAP.md`: files, key symbols and line ranges. Search it for a symbol or heading, then read that range.

Sections: Main sources; Tests.

## Working here

- The check is `.\tools\check.ps1 -Quiet`: one verdict line, compiler errors only when it fails. Open `build\logs\check.log` only on a failure.
- A worker's brief names the files and the functions by their `code-map.ps1` line numbers.
- Use the emulator only when a change affects what is on screen. Take one screenshot per thing to verify, and shut the emulator and the adb server down afterwards.
- Scripts are in `tools\` and the root (`release.ps1`, `.\gradlew.bat publishReleaseBundle`); the index is `tools\README.md`.
- The state between sessions is in the README, `docs\overhaul-summary.md` and the commits.
