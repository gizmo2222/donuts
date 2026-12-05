# Next build

2.0.7 (versionCode 39) went to closed testing on 2026-12-05. It strips the advertising ID in the manifest, and
nothing changes in the game. Nothing is queued for the next build.
Ideas for later builds are ranked in `docs\research.md` and listed under Deferred in `docs\overhaul-state.md`.

Add an item here as `## N. Title`, with Problem, Decided, Where and Done when, and delete it once it ships.

## State on 2026-12-05 (hand-over)

- The privacy policy is live at https://gizmo2222.github.io/donuts/privacy-policy.html (GitHub Pages, master /docs).
- 2.0.7 was built with `.\release.ps1` (Families check passed) and uploaded with
  `.\gradlew.bat publishReleaseBundle` to the closed testing track (`alpha`), rolled out to testers.
- Play Console is the developer account "Idle Acres Digital", which is Chrome's fourth signed-in account:
  `https://play.google.com/console/u/3/developers/4780228127228462368/app/4974184002256364638/app-dashboard`.
  The plain `/console` URL uses the Workspace account and is refused ("Service Not Allowed").
- Checked in Console on 2026-12-05:
  - App content: "Need attention" is empty ("You're all caught up"), so every declaration is filled in.
    Not yet checked: that each saved answer on the Actioned tab matches `docs\play-console-answers.md`
    (Chrome's Console tabs kept freezing).
  - Production: **8 testers** opted in, and 12 are needed. The 14 days start when the 12th joins, so the
    earliest date is 14 days after that (2026-12-19 if all 12 are in on 2026-12-05). Recruit 4 more.
  - Policy status: "Update in review" (2.0.7). One issue, "App must target Android 16 (API level 36)",
    enforced 2026-08-30. The build already has `targetSdk 36`, so it should clear once 2.0.7 is approved.
    Check it again after the review.
- Next: check each Actioned declaration against the doc, wait for 2.0.7 to be approved, get 12 testers, then
  apply for production after 14 days (draft from `docs\research.md` section 7).
