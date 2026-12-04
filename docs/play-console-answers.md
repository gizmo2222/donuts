# Play Console answers for production

What to enter in Play Console (**Policy and programs > App content**, plus the store settings) before
applying for production. Every answer follows from `docs\parent-promise.md` and the release build as it is:
one permission (vibrate), no internet, no ads, no purchases, no accounts, two AndroidX libraries.
`.\tools\families-check.ps1 -Quiet` proves the build side; run it again if anything below looks out of date.

Nick does all of this in Play Console. Nothing here is uploaded or applied for by a script.

## 1. Privacy policy

- [ ] Host `docs\privacy-policy.md` as a public web page (see "Hosting the policy" below).
- [ ] **App content > Privacy policy**: paste the URL. A Families app must have one.
- [ ] Use the same URL in the store listing's privacy policy field if Console asks for it again.

## 2. App access

- [ ] **All functionality in my app is available without any access restrictions.** There is no sign-in.
  (The grown-ups page sits behind a times-table question, not a login; reviewers need no instructions.)

## 3. Ads

- [ ] **Does your app contain ads?** **No, my app does not contain ads.** This sets "Contains ads: No" on
  the listing. There are no house ads or cross-promotion either.

## 4. Advertising ID

- [ ] **Does your app use advertising ID?** **No.** The release manifest has no `AD_ID` permission, and the
  source manifest strips it with `tools:node="remove"` in case a library ever adds it.

## 5. Content rating (IARC questionnaire)

- [ ] Email address: Nick's developer contact address.
- [ ] Category: **Game** (a puzzle/casual game).
- [ ] Answer **No** to every content question:
  - violence of any kind, including cartoon or fantasy violence: **No** (donuts pop; nothing is hurt);
  - fear or horror: **No**;
  - sexuality or nudity: **No**;
  - gambling, simulated gambling or wagering: **No** (stickers are earned by play, never by chance or for
    money);
  - crude humour: **No** (a giggle and a friendly tongue-out face are the silliest it gets);
  - bad language: **No**;
  - drugs, alcohol or tobacco: **No**.
- [ ] Miscellaneous:
  - Do users interact or exchange content with each other? **No** (no chat, no sharing, no accounts);
  - Does the app share the user's current physical location with other users? **No**;
  - Does the app allow users to purchase digital goods? **No**;
  - Does the app contain random items for purchase (loot boxes)? **No**;
  - Does the app give unrestricted access to the internet? **No** (it has no internet permission);
  - Is the app a web browser or search engine? **No**.
- [ ] Submit. Expect the lowest ratings (ESRB Everyone, PEGI 3, USK 0, IARC 3+); if a rating comes out
  higher, an answer above was entered differently.

## 6. Target audience and content

- [ ] Target age groups: **Ages 5 and under** and **Ages 6-8**. Nothing older: Steven is 5-8, and the
  child-appealing art means an all-ages or adult choice would likely be rejected (research [F1][F2]).
- [ ] With only under-13 groups ticked, the app is in the Families programme: accept the Families policy
  requirements yourself (that is an agreement, so it is yours to read and accept).
- [ ] If asked whether the store listing could unintentionally appeal to children: not asked for a
  children-only audience.

## 7. Data safety

- [ ] **Does your app collect or share any of the required user data types?** **No.**
- [ ] If Console then asks about encryption in transit: nothing is transmitted (there is no internet
  permission). If it asks about data deletion: nothing is collected; uninstalling or clearing storage
  deletes what is saved on the phone.
- [ ] If asked whether users can create an account: **My app does not allow users to create an account.**
- [ ] Independent security review: leave unticked (optional, and not done).
- [ ] Check the preview reads "No data collected" and "No data shared with third parties", then save.

Why "No" is honest: data kept only on the device is not "collected" in Play's definition, and the Android
system backup is the family's own Google backup, not the developer's (see `docs\privacy-policy.md`).

## 8. The other App content declarations

- [ ] News app: **No**.
- [ ] Government app: **No**.
- [ ] Financial features: **My app doesn't provide any financial features.**
- [ ] Health: **My app does not have any health features** (if the section is shown).
- [ ] COVID-19 contact tracing or status: **No** (if the section is still shown).

## 9. Store settings

- [ ] App or game: **Game**. Category: **Puzzle** (or **Casual**; either fits a match-3).
- [ ] In-app products: none. "Contains ads: No" comes from section 3.
- [ ] Contact details: a developer email Nick is happy to show publicly; the privacy policy points parents
  to it.

## Hosting the policy

The repository `gizmo2222/donuts` is public, so GitHub Pages is the simplest free host:

1. On GitHub, open the repository's **Settings > Pages**.
2. Source: **Deploy from a branch**, branch **master**, folder **/docs**, then **Save**.
3. After a minute or two the policy is at
   `https://gizmo2222.github.io/donuts/privacy-policy.html` (Pages renders the Markdown). Open it in a
   private browser window to check it loads without signing in, then paste that URL into section 1.

Pages built from `/docs` also publishes the other files in `docs\`; they are already public in the
repository, so nothing new is exposed. If the repository is ever made private, Pages stops on a free plan:
move the policy to its own public repository (or another static host) first and update the URL in Play
Console. Play needs an ordinary web page at a public URL, not a PDF or an editable document.

## Before each later release

If a change adds a permission, a library or anything that sends data, `PrivacyPromiseTest` and
`families-check.ps1` fail. Then the policy, section 7 above and `docs\parent-promise.md` must be rewritten,
and the Data safety form updated in Console, before that build ships.
