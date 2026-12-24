# Next build

2.0.8 (versionCode 40) went live in closed testing on 2026-12-24 and is on internal testing as well. It carries the
voice cheers (B5) and the fixes from the audit of 2026-12-23 (B43-B59). Nothing is queued for the next build.
Ideas for later builds are ranked in `docs\research.md` and listed under Deferred in `docs\overhaul-state.md`.

Add an item here as `## N. Title`, with Problem, Decided, Where and Done when, and delete it once it ships.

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
  - 2.0.8 passed review the same night and has been available to the closed testers since 02:10. Google's API accepted
    the internal testing change, and nothing was in review at 09:37, after it. The internal testing page itself has
    not been seen since.
  - App content: "Need attention" is empty ("You're all caught up"), so every declaration is filled in.
    Not yet checked: that each saved answer on the Actioned tab matches `docs\play-console-answers.md`
    (Chrome's Console tabs kept freezing).
  - Production: still **8 testers** opted in, and 12 are needed. The 14 days start when the 12th joins, so the
    earliest date is 14 days after that (2027-01-07 if all 12 are in on 2026-12-24). Recruit 4 more, and keep them
    off internal testing: someone opted in there can't take part in the closed test until they opt out.
  - Policy status: the issue "App must target Android 16 (API level 36)", enforced 2026-08-30, was about versionCode 2
    ("1.0", target 35), the only active bundle below 36. 2.0.8 has replaced it, so the issue should clear by itself.
    It did not hold back 2.0.7 or 2.0.8. Not looked at since the change (the Console tabs froze again).
- Next: check each Actioned declaration against the doc, see that the policy issue has cleared, try 2.0.8 on a real
  phone (the B43-B58 rows in `docs\BACKLOG.md` that say so), name the contact address for the privacy page (B46), get
  12 testers, then apply for production after 14 days (draft from `docs\research.md` section 7).
