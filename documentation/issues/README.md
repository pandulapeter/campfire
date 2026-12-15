<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# 81st review

Reviewed commit `5c7fcc1c71` on `main` (2026-12-15): the 36 commits since the 80th sweep's `f1b188711f` (the Persian
interface and its fonts, the Persian page import, the Visual pane's shortcuts row, change chips, and additions between
parts, the song defaults' steppers, the web loader's rework, and the catalogue transport's move out of the sync provider
core). Angles, all four the owner picked, lean: regression since the 80th; Persian and right-to-left as a user; web
loading on a bad network; the Visual pane's additions as a user. Four area reviewers, a docs check, one live run (the
web build in Chrome and in headless Chrome against a misbehaving local server), one regression read, one plan writer,
three challengers.

## Headlines

No data loss, no crash. The ones that matter:

- **Plan 08:** the app's own PDF loses its details row (key, capo, tempo, time) on import when it was exported in
  Portuguese, Polish, Czech, Slovak, Ukrainian, Dutch, Greek, or Persian. Seven of these predate this range.
- **Plan 05:** the Visual pane's tempo shortcut reads the first bars part's tempo and writes the header, so one step
  after a tempo change is added changes the song's tempo to the wrong number (seen live).
- **Fixed:** a key change added between parts after a bare `{transpose}` wrote +3 where +1 was meant; Year and
  Duration dropped Persian and Arabic digits without a word; the iOS share extension could leave a page's screen reader
  text hidden in Safari after a share.

## Fixed during the review

`5c7fcc1c71..80e11b2d37`, landed on `main`, not pushed:

| Commit | Message |
|---|---|
| `83aa9a1ceb` | Count Persian among the languages the store screenshots skill renders. |
| `e6bc99b038` | Give a page its screen reader wordings back after reading it for an import, also where two drawn texts share one. |
| `8bccee283a` | Word the web app's slow loading note in Brazilian Portuguese, as the rest of its Portuguese. |
| `c7a9f04c6e` | Read a chord in parentheses whose sharp is typed in front of its letter when importing a chord sheet. |
| `d4d52c624c` | Show the PDF's text size as 12 pt rather than pt 12 in Persian. |
| `d4a21650af` | Keep a year and a duration typed in Persian or Arabic digits in the song's details. |
| `2e3b68e57b` | Raise a key change added in the visual editor by one semitone from the key in force when an earlier change was taken back. |
| `90bb03f477` | Leave a song without a tempo unchanged when its default tempo is stepped away and back. |
| `c16e5d23f2` | Show lines kept as written on the visual editor from the left in Hebrew and Persian too. |
| `1814f8edf2` | Give up a web app download that stopped arriving even when the tab is left and returned to meanwhile. |
| `80e11b2d37` | Count a key change added in the visual editor from a key written with a spelling suffix too. |

The last is the regression read's one finding, in `2e3b68e57b`; the other nine read clean.

## Index

| # | Plan | Severity | Lane |
|---|---|---|---|
| 01 | Read the numbers, letters, and spacings Persian chord pages are really typed with | medium | I |
| 02 | Take away a bars part's style that no longer fits when its time signature chip changes or removes the meter | medium | V |
| 03 | Save on the first Ctrl/Cmd + S when ending a stepper's typing is what made the sheet savable | low | V |
| 04 | Write a picture added over the first part above it when the song starts with that part's first line | low | V |
| 05 | Show and step the song's own tempo and time signature on the visual editor's shortcuts | medium | V |
| 06 | Keep each labelled value of a right-to-left language in its own order in the PDF | medium | I |
| 07 | Ask again, once, for a web app file whose download went silent | medium | W |
| 08 | Read the details row of the app's own PDF back in every language the app prints it in | medium | I |

## Lanes

| Lane | Area | Plans, in order | Files owned |
|---|---|---|---|
| W | the web loader | 07 | `app/web` |
| I | import, PDF, and languages | 01 → 08 → 06 | `libs/chord-sheet`, `presentation/song-view/.../ui/print` and its tests (`PdfRoundTripTest`, `PrintLayoutTest`), `presentation/feature-export`, `.claude/skills/add-language` |
| V | the Visual pane and the sheets | 05 → 02 → 03 → 04 | `presentation/song-view/.../ui/workbench`, `ui/chart`, `ui/visual`, `ui/chordProToolbar`, `presentation/music/.../ui/backing`, `presentation/state/.../dialogs/sheet`, `.../state/editor`, `presentation/feature-editor`, the UI tests in `tools/screenshots` |

**Merge order: W, I, V.** W is alone in its files; I changes the importer the others do not touch; V touches the most
shared UI files and lands last. 08 follows 01 (the same file, and 01's fold decides how a Persian label is written);
06 follows 08 (both add cases to `PdfRoundTripTest`).

Shared files: no `strings.xml` change is planned. `presentation/song-view` is in lanes I and V, in different packages
(`ui/print` against the rest): neither lane edits the other's. A `CLAUDE.md` is touched only where a plan names it.

## The challenge

Run on every plan by agents that did not write them. 01 to 06 and 08 amended (each plan's `**Challenged:**` line says what
changed), 07 sound, none dropped. What it changed most: 02's first fix would have broken "a meter picked and
picked back takes nothing away" and deleted a style's definition on the Backing screen; 05 found two more readers of the
first grid's values where the song's are meant, one of which writes the grid's tempo into the header; 06's round trip
test could not have passed in Persian, which is how 08 was found; 08's own table gained Czech and Slovak's `Takt`.

## Decisions

- **07, awaiting the owner:** retry a stalled download once (recommended), or keep silence final as the loader's comment
  says. The plan is not executed until answered.

## Checked and found solid

- The merged fonts: Persian and Hebrew letters, joining forms, marks, ZWNJ, and both digit sets in every bundled weight,
  shaping equal to upstream Vazirmatn; credits and licenses complete.
- Persian's plural rule against CLDR; `values-fa`, the Android `values-fa`, and the iOS `fa.lproj` complete with
  matching placeholders; every list of languages includes `fa`.
- The loader on a bad network (see Measurements): retries never overlap, nothing is instantiated twice, a wrong or HTML
  answer is never kept, the bar never goes backwards, past 100 %, or to NaN, and no request beyond the Privacy list.
- The catalogue transport's move and the Dropbox factory preserve behaviour (headers, user agent, rate limit, Koin).
- `withChangeBefore` on ten song shapes (CRLF, a tab inside a verse, a recall, instrument-only directives): the change
  lands before the part, reopened rather than duplicated; the tap refactor `64a3473192` keeps every branch.
- The importer's sharp-first reading on `#1`, Nashville `#4`, hashtags, and comments; the new regexes are linear.
- The `CLAUDE.md` files near the range: no false claim (one skill line fixed).

## Dropped after verification

- The seam check's new catalogue rule lacking a test: `test_check_sync_seams.py` loops over every forbidden prefix.
- The bar standing still while a broken download is fetched again: as documented ("counts only what arrived").
- Bytes of files other than `.wasm` not counted as progress on the start from the network: not seen in the live run's
  50 kB/s trickle; a slow note there offers Retry and stops nothing.
- The Node tests not loading the loader's download script: noted, no plan (the live run covers it by hand once).
- Scale names reading root-last in a right-to-left language ("A مینور طبیعی"): suspected only, Hebrew has had it.
- A rail item highlighted wrongly once in Persian: not reproduced.
- The failure text of a host answering every file with an HTML page ("needs a connection the first time"): the page
  cannot tell the two apart.

## Measurements

The web loader, production distribution, local server, headless Chrome, from navigation:

| Scenario | Result | Time |
|---|---|---|
| First visit | steady bar, kept | ready 3.3 s |
| 50 kB/s trickle | bar creeps, no slow note | ready 152 s |
| Stall mid-body forever | given up at 15 s, the network start stalls too, slow note and Try again | note at 47 s |
| Connection closed once | retried after 1 s | ready 4.1 s |
| Connection closed every time | retries at 1 s and 4 s, then the failure text | 8 s |
| 500 once | retried | ready 4.4 s |
| 404 or an HTML page once | final by design, started from the network, not kept | ready 2.7–2.9 s |
| No `Content-Length`, gzip | normal | ready 3.1–3.6 s |
| Offline with a kept build | started from it | ready 2.1 s |
| Update | one reload, one bar, started once | ready 2.3 s |
| Second tab | "already open" | 0.3 s |

Not run: the Persian loading texts in a browser set to Persian, and the Visual pane's additions beyond the tempo
change (time and key changes, sections, chips removed) with real key presses on Android.
