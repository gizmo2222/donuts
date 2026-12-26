# Donuts for Steven

A cozy, kid-friendly match-3 game for Android. Drag to connect matching donuts and watch them pop. No timers, no pressure — just fun.

[<img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="60">](https://play.google.com/store/apps/details?id=com.donuts.game)

---

## Gameplay

Draw a chain through **3 or more** matching pieces to clear them. The board refills from above and cascades automatically. A counter tracks how many pieces you've cleared — there's no score to beat and no moves to run out of.

### Power-ups

Longer chains trigger power-ups that clear extra pieces:

| Chain length | Power-up     | Effect                                        |
|-------------|--------------|-----------------------------------------------|
| 5 – 6       | **Bomb**     | Clears a 3×3 area around the chain mid-point  |
| 7 – 8       | **Row Blast**| Clears the entire row of the chain mid-point  |
| 9+          | **Color Burst** | Clears every remaining piece of that color |

### Golden Donuts

Occasionally a **golden** piece drops in during a refill — it glows and can be included in any chain regardless of its type, acting as a wild card.

### Cascades

When cleared pieces cause new matches to form, they auto-pop in sequence. Each cascade shows a **×N** label so you can track the chain reaction — and every cascade pop counts toward your cleared total.

## Settings

Tap the gear above the board:

- **Sound** — on / off (on by default)
- **Hints** — on / off; when on, a valid chain is highlighted after 5 seconds idle
- **Donut size** — Big (6×6 board, the default, five donut types so long chains come easier) or Small (8×8 board, all six); Small needs a screen where each donut is still at least 48 dp or 7.4 mm wide (a screen about 63 mm across), and says "Too tiny here" on a narrower one
- **New game** — fresh board and counter (tap twice to confirm)
- **Reset progress** — the whole game from the start: board, stickers, donut box, friends, toppings and the donut shop on the home screen (tap twice to confirm). The settings and the play tally stay

Stickers live behind the medal above the board. Each locked sticker says what to do to earn it.

## First run

There is no text tutorial. The first time the board appears, three matching donuts glow while a finger traces the path between them, and the demo repeats until the first chain is made.

## Building

Open in **Android Studio Hedgehog (2023.1)** or later:

```
File → Open → <path-to>/donuts
```

Requires a device or emulator running **Android 8.0 (API 26)** or higher.

### Debug build

```powershell
.\tools\check.ps1 -Quiet
```

The APK lands in `app\build\outputs\apk\debug\app-debug.apk`.

### Tests

```powershell
.\tools\check.ps1 -Test -Quiet
```

Runs the full unit-test suite on the JVM. Coverage, mutation checks, the emulator, the screen gallery and the
balance simulation each have a script; see [tools/README.md](tools/README.md).

### Release build (Google Play)

Signing credentials live in `local.properties`, which is gitignored and must never be committed:

```properties
KEYSTORE_PATH=F:/dev/donuts/donuts-release.jks
KEYSTORE_PASSWORD=your_password
KEY_ALIAS=donuts
KEY_PASSWORD=your_password
```

Then, from PowerShell in the project root:

```powershell
.\release.ps1
```

The script picks Android Studio's bundled JDK, checks the credentials are present, prints the version it is
building, runs `bundleRelease`, and stops with a red **BUILD FAILED** if anything goes wrong. On success it
prints the path of the signed bundle:

```
app\build\outputs\bundle\release\app-release.aab
```

To check that a password opens the keystore before building, run `check-keystore.cmd` (double-click it, or run
it from Command Prompt or PowerShell) and type the password when asked. A line ending in `PrivateKeyEntry`
means it is correct; `keystore password was incorrect` means it is not.

### Release checklist

1. Bump the version with `.\tools\bump-version.ps1 -Name 2.0.5` (raises `versionCode` by one), and rewrite the
   tester notes in `app\src\main\play\release-notes\en-US\default.txt` (500 characters at most).
2. Install the debug build on a real phone (`.\gradlew.bat installDebug`; on an emulator, `.\tools\emu.ps1 Install`) and play through the first-launch
   demo and a milestone. Debug builds log `fps` once a second under the `Donuts` logcat tag.
3. Run `.\release.ps1` and confirm it ends with **BUILD SUCCESSFUL**. It first runs `.\tools\families-check.ps1 -Quiet`
   (the Play Families check of the release manifest and libraries: vibrate the only permission, no advertising
   ID, no network, no ad, analytics or purchase SDK) and stops before building if that fails.
4. Run `.\gradlew.bat publishReleaseBundle` to upload the bundle to the closed testing track (`alpha`) and roll
   it out to testers. Look at **Publishing overview** in Play Console first: an upload from the command line cancels
   a review that is still running and sends everything in again. Without the service-account key (below), upload by
   hand instead: Play Console, Donuts for Steven, then Test and release, then Testing, then Closed testing. Create a
   new release, upload the `.aab`, write the release notes, review, roll out.
5. Commit and push the version bump.

Internal testing is a separate track and keeps its old build until you replace it. To put the closed testing build
there too, run this with that build's version code (the check in step 4 applies here as well):

```powershell
.\gradlew.bat promoteReleaseArtifact --from-track alpha --promote-track internal --version-code 40 --release-status completed
```

### Upload to Google Play from the command line

`publishReleaseBundle` comes from [Gradle Play Publisher](https://github.com/Triple-T/gradle-play-publisher)
and signs in to Google Play with a service-account key. One-time setup:

1. In [Google Cloud Console](https://console.cloud.google.com/), create a project (or pick one) and enable the
   **Google Play Android Developer API** for it.
2. **IAM & Admin**, then **Service accounts**, then **Create service account**. It needs no Cloud roles. Open
   it, then **Keys**, then **Add key**, then **Create new key**, then **JSON**. Save the file as
   `F:\dev\donuts\play-service-account.json` (gitignored; never commit it). To keep it somewhere else, put
   its path in `local.properties` as `PLAY_SERVICE_ACCOUNT_JSON=...`. A key kept under its downloaded name
   (`<project-id>-<hex>.json`) belongs outside the repository; only JSON in the root and `keys\` is ignored.
3. In Play Console, **Users and permissions**, then **Invite new users**. Enter the service account's email
   (`…@….iam.gserviceaccount.com`), add **Donuts for Steven** under App permissions, and grant **Release apps
   to testing tracks**. New permissions can take up to a day to start working.

If the key is lost or leaked, delete it in Cloud Console and create a new one; nothing else changes.

### Lost the upload-key password?

The password cannot be recovered from the keystore, but Play App Signing holds the real app-signing key, so the
upload key can be replaced:

1. Run `new-upload-key.cmd` (double-click it, or run it from Command Prompt or PowerShell). Choose a new
   password, type it when asked, and store it in a password manager. It creates `donuts-upload.jks` and
   `upload_certificate.pem`.
2. In Play Console open the app, then **Protected with Play**, then **Play Store protection**, then **Manage Play app signing**. In the **Upload key certificate** section click **Request upload key reset**. Give the
   reason (lost key) and attach `upload_certificate.pem`. Google emails the account owner; the new key becomes
   valid after their waiting period.
3. Put the new details in `local.properties`: `KEYSTORE_PATH=F:/dev/donuts/donuts-upload.jks`,
   `KEY_ALIAS=upload`, and the new password as both `KEYSTORE_PASSWORD` and `KEY_PASSWORD`.
4. Run `.\release.ps1` as usual.

## Automatic push

A git `post-commit` hook (in `.git/hooks/post-commit`, not versioned) pushes every commit on `master` to
GitHub immediately. Commits are still made deliberately, one per unit of work; only the push is automatic.
If the push fails (offline), the hook prints a warning and the commit waits for the next `git push`.

## Next build

The list of what goes into the build after 2.0.3, with the decisions already made, is in
[NEXT_BUILD.md](NEXT_BUILD.md). Work through it one item per session and delete each item when it ships.

## Project structure

```
donuts/
├── app/src/main/
│   ├── java/com/donuts/game/ — all Kotlin sources; the code map in CLAUDE.md says what each file holds
│   ├── res/
│   │   ├── font/            — Fredoka One (rounded kid-friendly typeface)
│   │   ├── values/          — strings, colors, themes
│   │   └── drawable/        — Adaptive launcher icon (vector)
│   └── AndroidManifest.xml
├── .claude/settings.json.disabled — the old auto-push hook, kept for reference
├── docs/              — overhaul state, findings, research, summary, backlog, and the privacy policy
│                        and parent promise (privacy-policy.md, parent-promise.md; _layouts/ is the web page round them)
├── tools/             — PowerShell helpers (check, coverage, mutate, emu, gallery, balance, code-map,
│                        bump-version); see tools/README.md
├── release.ps1        — builds the signed release bundle
├── NEXT_BUILD.md      — what goes into the next Play build
├── build.gradle
└── README.md
```

## Tech notes

- `GameView` is one class split across files: `GameView.kt` holds the state and the frame order, and each other `GameView:` file above holds `internal` extension functions for one area
- Fully canvas-drawn: no XML layouts for the game or home screen
- Both screens are plain hardware-accelerated `View`s: drawing, touch, TalkBack and saving run on the main thread, one frame per screen refresh, so there are no locks
- A screen draws only while something moves: 30 s after the last touch or animation the idle loops have slowed to a stop and it draws nothing (`Stillness`), and 3 minutes after the last touch it no longer keeps the display on (`ScreenAwake`)
- Every size is expressed in design-dp through `UiScale` (density, boosted up to 1.5x on tablets); layout stays inside the window insets
- Pieces are painted once per layout into sprite bitmaps and blitted per frame; the vector painters (six donut silhouettes and the ball) only run when sprites are rebuilt
- The render loop reuses its scratch `Path`/`RectF` objects every frame; trig tables are precomputed at init time
- All animations are time-based (`SystemClock.elapsedRealtime()`) with `easeOutQuint`; confetti physics is time-based too, so it is correct at any frame rate
- Reduced motion is honoured through the system animator scale
- Sounds are short tunes rendered once into WAV files in the cache folder at the phone's own sample rate and played from memory by `SoundPool`
- TalkBack reads every screen and can play the board: a double tap on a donut starts or grows a chain, a double tap on its last donut pops it, and pops, stickers and hints are said once the donuts stand still
- Power-ups computed via `peekChainClear()` (pure/non-mutating) before board mutation so bonus cells animate correctly
- Cascades animate one pass at a time (POPPING then DROPPING, repeated); every cascade pop counts toward the total, milestones, and stickers

## Requirements

- Android 8.0+ (API 26)
- Targets API 36
