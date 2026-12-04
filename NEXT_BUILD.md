# Next build

2.0.6 (versionCode 38) went to closed testing on 2026-12-02. One small item is queued for the next build.
Ideas for later builds are ranked in `docs\research.md` and listed under Deferred in `docs\overhaul-state.md`.

Add an item here as `## N. Title`, with Problem, Decided, Where and Done when, and delete it once it ships.

## 1. Strip the advertising ID in the manifest

Problem: Play Families forbids the advertising ID in a child-only app. The release build has none today,
but a library added later could merge `AD_ID` in without anyone noticing until review.

Decided: the source manifest declares `com.google.android.gms.permission.AD_ID` with
`tools:node="remove"`, so a merged-in AD_ID is stripped. Done on master 2026-12-04; nothing else changes in
the app.

Where: `app\src\main\AndroidManifest.xml`; `PrivacyPromiseTest` keeps the line there.

Done when: the next release build is uploaded and `.\tools\families-check.ps1 -Quiet` (run by
`release.ps1`) passes on it. The Play Console steps for production are in `docs\play-console-answers.md`.
