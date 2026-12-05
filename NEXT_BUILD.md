# Next build

2.0.7 (versionCode 39) went to closed testing on 2026-12-05. It strips the advertising ID in the manifest, and
nothing changes in the game. Nothing is queued for the next build.
Ideas for later builds are ranked in `docs\research.md` and listed under Deferred in `docs\overhaul-state.md`.

Add an item here as `## N. Title`, with Problem, Decided, Where and Done when, and delete it once it ships.

## State on 2026-12-05 (hand-over)

- The privacy policy is live at https://gizmo2222.github.io/donuts/privacy-policy.html (GitHub Pages, master /docs).
- 2.0.7 was built with `.\release.ps1` (Families check passed) and uploaded with
  `.\gradlew.bat publishReleaseBundle` to the closed testing track (`alpha`), rolled out to testers.
- Still Nick's, in Play Console: everything in `docs\play-console-answers.md`, then apply for production.
  The Google account signed in to Chrome is a Workspace account that Play Console refuses ("Service Not
  Allowed"), so the Console steps need the browser profile of the developer account.
