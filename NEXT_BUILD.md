# Next build

2.0.8 (versionCode 40) went live in closed testing on 2026-12-24 and is on internal testing as well. It carries the
voice cheers (B5) and the fixes from the audit of 2026-12-23 (B43-B59). Two changes wait for the next build (items 1
and 2). On 2026-12-25 Nick answered "Not yet" to releasing 2.0.9. Ideas for later builds are ranked in
`docs\research.md` and listed under Deferred in `docs\overhaul-state.md`.

Add an item here as `## N. Title`, with Problem, Decided, Where and Done when, and delete it once it ships.

## 1. 8x8 on phones like a Galaxy S24 (B62)

- Problem: 2.0.8 offers 8x8 only where a donut is 48 dp wide. Nick's Galaxy S24 is refused, although its donuts would be
  7.7 mm wide, more than on a Pixel 8a, which passes.
- Decided: Nick on 2026-12-25, "Allow 8x8". A donut 7.4 mm wide on the glass is enough as well.
- Where: `LayoutMath.fingerWide` and `TOUCH_MM`, on master since bd5da09.
- Done when: a build with it is in closed testing (ask Nick before the upload) and Nick has picked 8x8 on the S24.

## 2. Reset clears the whole game (B63)

- Problem: in 2.0.8 the grown-ups' "Reset stickers" leaves the friends, toppings, donut shop, season look, picture goal
  and first-run demo behind.
- Decided: Nick on 2026-12-25, "Reset on donuts for Steven should reset the whole game." The button is now "Reset
  progress". The settings and the play tally stay.
- Where: `Prefs.clearProgress` and `GameView.resetProgress`, on master since 71da354.
- With the release: `docs\privacy-policy.md` still describes "Reset stickers", because a push puts that page live and
  testers have 2.0.8. Change its date and that sentence, to: "Inside the game, **Reset progress** on the grown-ups page
  of the settings clears all of it but the settings and the play tally, and the how-to-play hint shows again."
- Done when: a build with it is in closed testing (ask Nick before the upload) and the privacy policy says the same.

## State on 2026-12-24 (hand-over)

- The privacy policy is live at https://gizmo2222.github.io/donuts/privacy-policy.html (GitHub Pages, master /docs).
- 2.0.8 was built with `.\release.ps1` (Families check passed) and uploaded with
  `.\gradlew.bat publishReleaseBundle` to the closed testing track (`alpha`), full rollout. The release code was
  played on the emulator first, as an update over 2.0.7 and as a clean first launch.
- The same build replaced 1.0 (versionCode 2) on internal testing at 09:31, with `promoteReleaseArtifact`. The command
  is in the README, below the release checklist.
- Play Console is the developer account "Idle Acres Digital", which is Chrome's fourth signed-in account:
  `https://play.google.com/console/u/3/developers/4780228127228462368/app/4974184002256364638/app-dashboard`.
  The plain `/console` URL uses the Workspace account and is refused ("Service Not Allowed").
- Checked in Console on 2026-12-24:
  - 2.0.8 passed review the same night. It has been available to the closed testers since 02:10 and to the internal
    testers since 09:31. At 17:41 nothing was in review or waiting.
  - App content: "Need attention" is empty ("You're all caught up"), so every declaration is filled in.
    Not yet checked: that each saved answer on the Actioned tab matches `docs\play-console-answers.md`
    (Chrome's Console tabs kept freezing).
  - Production: still **8 testers** opted in, and 12 are needed. The 14 days start when the 12th joins, so the
    earliest date is 14 days after that (2027-01-07 if all 12 are in on 2026-12-24).
  - Testers: closed and internal testing use the same email list, with 12 people on it, so at least 4 of them have not
    joined the closed test. They join at https://play.google.com/apps/testing/com.donuts.game. Anyone who joined
    internal testing has to leave it first. The closed test is open in the United States only.
  - Policy status: "No issues found" at 17:40. The issue "App must target Android 16 (API level 36)" was about
    versionCode 2 ("1.0", target 35) and cleared once 2.0.8 had replaced it.
- Next: check each Actioned declaration against the doc, try 2.0.8 on a real phone (the B43-B58 rows in
  `docs\BACKLOG.md` that say so), name the contact address for the privacy page (B46), get 12 testers into the closed
  test, then apply for production after 14 days (draft from `docs\research.md` section 7).
