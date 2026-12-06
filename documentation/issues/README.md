<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# 71st review

Reviewed commit `8e2d54314` on `main`. Angle: regression of the 105 commits since the 70th (the daily update check, the
sync groundwork for a second service, chord sheets read by syllable columns in any script, Sargam, the release builds'
screen tours in CI), thorough: five area reviewers, a check of the changed `CLAUDE.md` files, and a live run on the
desktop (offscreen UI tests and two debug starts).

## Headlines

- The Android and iOS release builds' screen tours in CI sent the update check, which the website counts as a device:
  every push added fake active devices (fixed during the review).
- Since 5.8.2, a Latin PDF's chord over the last part of a letter moves to the next letter (plan 01). Text pastes are
  unaffected. No data loss and no crash anywhere: no hotfix needed.
- Thai ำ took no column, so chords typed after it land a syllable late (plan 09).

## Fixed during the review (`8b4adbc3f..360f800d0`)

- `8b4adbc3f` Name the whole Move to another service button in the Disconnect confirmation's hint.
- `e3372d7d8` Keep the moved library notice's date apart from the service it names in Hungarian and Ukrainian.
- `285d04196` Keep the release builds' screen tour from sending the update check, which the website counted as a device.
- `619704ca1` Correct the live versions workflow's notes on where the web's entry comes from.
- `bc4da53fb` Run the UI test gap filler only from main, so that a run dispatched from another branch cannot push that branch onto main.
- `89c9deb72` Take the API key out of the Claude Code workflows' transcripts before they are kept as public artifacts.
- `75f0acb87` Tell Linux installations of a new version only once its release carries the Linux packages.
- `41889afef` Count the web app's browser once a day even when the website's daily answer is an error.
- `e1548c019` Say in the privacy notes and Apple's review notes that the update check's User-Agent names the app's version too.
- `6ab7e348d` Keep importing a chord sheet measured one line to a span fast however many chords stand over it.
- `1129479d3` Keep the live versions run green while a release waits for its Linux packages, and wait for both architectures'.
- `360f800d0` Add the moved library note that outlives a move to the Google Drive sync plan's decisions.

## Index

| # | Plan | Severity | Lane |
|---|---|---|---|
| 01 | Keep a Latin PDF's chord on the letter it stands over | high | I |
| 02 | Drop a zero-width joiner where a European letter or a space stands before it | medium | I |
| 09 | Count Thai and Lao sara am as a column | medium | I |
| 03 | Count a web page line's columns as it is built | low | I |
| 04 | Write a move's note under the run lock | low | S |
| 06 | Check in CI that every release build process turned its update check off | low | C |
| 07 | End the iOS screen tour wait once its process is gone | low | C |
| 08 | Bound the release check jobs in time | low | C |

## Lanes

| Lane | Area | Plans, in order | Files owned |
|---|---|---|---|
| S | sync | 04 | `data/sync/implementation` (`connection/`), its `CLAUDE.md` files |
| C | CI | 06, 07, 08 | `.github/scripts`, `.github/workflows/tests.yml`, `.github/CLAUDE.md` |
| I | import | 01, 02, 09, 03 | `libs/chordpro` (`language/`, `text/`), `libs/chord-sheet`, the page scripts (`PageSnapshotScript.kt`, `app/ios/iosApp/ShareExtension/PageText.js`), their `CLAUDE.md` files |

Merge order: S, C, I — the two small lanes first; I is the longest and touches the most `CLAUDE.md` files. No file is
shared between lanes. 03 and 09 both edit the two page scripts, so they are in one lane.

## Decisions

- Plan 05 (a moved note outliving the move) was left to the Google Drive sync plan as O6, decided while the owner was
  away (no build offers a move yet).

## Challenge

Every plan was challenged by an agent that did not write it; all eight were amended, none dropped: 01 adds Georgian; 02
keeps a joiner only after a joining script and feeds the bidi anchors the same neighbours; 09's page test now tells the
fix apart; 03 inserts the glued chords' spaces after the loop (still quadratic otherwise); 04 stops the scheduler inside
the run lock (a race across threads); 06 raises the logcat buffer and names the launches out of scope; 07 believes the
iOS app gone only on two empty answers; 08 bounds iOS at 180 minutes and adds step bounds so failures still upload.

## Checked and found solid

The update check's request, counting, version comparison, debug and switch guards, Android/Play interplay, and the
iOS privacy manifest; the sync absence check, index compatibility with 5.8.2, redirects, reconnect, and Koin wiring;
Sargam everywhere notation is shown (exhaustive `when`s, widths at 360×640, the PDF); the key chip; strings in all 15
languages; the `Graphemes` segmenter (ZWJ emoji, flags, conjuncts, lone surrogates, linear); ASCII Ultimate
Guitar-style sheets unchanged; `live_versions.py`; `ui-test-gaps.yml` credentials; the Android tour wait.

## Dropped after verification

- A row of lone letters held by dots (`E... A...`) read as chords: that is the dot-padded chord row the change reads.
- A title over a longer artist line is not read (pre-existing): no rule separates it from an artist over a title
  ("John Williams / Star Wars Main Theme") or a Title Case lyric couplet.
- The moved notice naming no service: only two services are planned.
- The web daily count after a captive portal's answer: over HTTPS a portal fails the request, so no answer arrives.
