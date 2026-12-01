<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# 63rd review: regression since the 62nd, with a live run

Reviewed commit: `2215beb95` on `main` (2026-12-01). Angle: a regression check of the 70 commits since the 62nd
(`4a705e918..2215beb95`): the chords-above-lyrics converter with its editor card and Prettify, lowercase Latin chord
names, the dock on the setlist bar, the debug builds as apps of their own, the widget fixes, and the build and CI
changes. Three reviewers, a docs check, and one offscreen live run of the editor's conversion and the dock.

## Headlines

- No data loss, crash, or store blocker.
- **01:** a song with a tempo but no chord diagrams loses Play/Stop and the accents from its dock under about 520 dp
  (every phone), since the instrument card joined the metronome panel (`c1c6cb932`).
- **04:** a spaced-out row of chords slides off its syllables whenever its names change length (a Latin-named file in a
  standard reader's editor, a transposition), so Move into lyrics sets them on the wrong syllables.
- Fixed at once: a chord over a one-letter word (`I`, `a`) went after the word.

## Fixed during the review (`854af7b2c..b4349127d`, landed on `main`, not pushed)

| Commit | Message |
|---|---|
| `854af7b2c` | Find a Glance callback behind another supertype or a declared constructor in the reflected constructor check. |
| `83c471171` | Stop the commit checks failing on a change to the UI tests' shared helpers, whose file is named like a test. |
| `84d0ba802` | Word the Hebrew buttons of the editor's chords above the lyrics card as the app's other actions are. |
| `44d6d4309` | Set a chord written over a one-letter word such as I or a before the word when moving chords into the lyrics. |
| `00cb234c9` | Make the editor's check for chords above the lyrics cheaper per keystroke, and stop it once its card is closed. |
| `7dc1e51f2` | Fix the instrument card and tempo chip on a setlist's bar being cut off at the largest text sizes. |
| `797fb6a18` | Document that the desktop's release run shares the installed Campfire's library. |
| `b7fb683c2` | Find a Glance callback on a wrapped line of supertypes in the reflected constructor check. |
| `b4349127d` | Describe the one-letter word rule in the chords above the lyrics converter's documentation. |

The last two came from the regression read of the first seven; the other five were clean.

## Index

| # | Plan | Severity | Lane |
|---|---|---|---|
| 01 | Keep play and stop in the dock of a song without diagrams on a narrow window | medium-high | D |
| 02 | Learn the width of a song's scale chips before the dock is laid out | medium | D |
| 03 | Set a chord into the lyric without splitting a letter from its accent, a surrogate pair, or a markup tag | medium | C |
| 04 | Keep each bracket's column in a placed row of chords when its names are rewritten | medium | C |
| 05 | Give the iOS debug app a URL scheme of its own | low | P |

## Lanes

| Lane | Area | Plans, in order | Files owned |
|---|---|---|---|
| P | iOS shell | 05 | `app/ios/**`, the root `CLAUDE.md`'s "Debug builds" line |
| C | `:libs:chordpro` | 03 → 04 | `libs/chordpro/**`, `presentation/.../ui/screens/songEditor/CLAUDE.md` |
| D | song details' dock | 01 → 02 | `presentation/.../ui/screens/songDetails/dock/**`, `ui/metronome/TempoStepper.kt`, `ui/components/controls/StepperValueRoom.kt` and `SelectableChip.kt`, `ui/state/songText/SongDockFacts.kt` and its `CLAUDE.md`, the dock's unit tests and UI tests |

**Merge order: P, C, D.** P is the smallest and touches nothing the others read; D touches the most shared UI files and
runs the UI tests, so it lands last. No file is shared between lanes; no `strings.xml` changes.

## The challenge

Run on every plan by two agents that did not write them.

- **01, amended:** the `DockRowsTest` edit the draft preferred would have failed (the Tuner switch does not take a
  chordless song's card), and the new UI test asserted a copied constant; both rewritten. The rule and fallback stand.
- **02, amended:** the hold is stated as the stage's own leave step (released by the page handing up its content,
  never by time), its limits named, the waiting condition widened to every switch that brings the scale row back, and
  the one-frame relayout on a song's first open per session stated as remaining (the page's scales cannot be read
  cheaply from the text). The smaller fix (arrival rule only, `naturalWidth` kept) was tried on paper and deadlocks.
- **03, amended:** the tab part dropped (the field draws a tab about one column wide on every platform, which is what
  the count already gives), emoji width likewise; kept: never split a letter from its accents, a surrogate pair, a
  markup tag, or a character reference. The draft's rule order would have undone `44d6d4309` inside `<b>I</b>`.
- **04, amended:** the one-space floor turned placed rows into instrumental bars on Save, and the caret mapping after a
  transposition assumed gaps never change; both fixed in the plan.
- **05, sound.**

## Decisions (all answered by the owner, 2026-12-01)

- Prettify keeps moving chords above the lyrics after "Keep as written": **left as it is**.
- The desktop and web Release runs share the installed app's (and the debug run's) library: **left, and documented**
  (`797fb6a18`).
- The iOS debug app's `campfire` scheme: **give it its own** (plan 05).
- Plan 04's reach: **every rewrite** (notation both ways, transposition, import), accepting that an edited Save can
  widen a row and a Latin- or German-named source imported earlier reads as changed once.
- Plan 01: the card shares the metronome panel **where it fits** (96 dp of beats).

## Checked and found solid

- Lowercase Latin names are read only where the text says chord; lyric rows such as "la la la" or "Do re mi" are never
  taken for chords on import; no collision with lowercase minors or German names.
- The converter leaves tabs, grids, `abc`, directives, comments, and rows with anything outside their brackets alone;
  it is idempotent, keeps CRLF, and is one undo step; the card animates, hides past 50,000 characters, and a short
  window (360 x 640 dp, keyboard up) keeps about ten lines of the field.
- Debug and release installs share no library, credentials, Keychain item, App Group, widget snapshot, or desktop
  guard; the release builds' IDs, schemes, and plists are unchanged.
- The widget fixes, the web tone fade, the CI release starts (fail closed, no script injection, no secrets in PR jobs),
  the dead-worktree sweep, and the three-JVM test split.
- The dock: placement on the setlist bar, RTL, the first frame, the fold gesture change, the widget snapshot's
  lifecycle.
- The `CLAUDE.md` files near the changed paths hold no false claim.

## Dropped after verification, and not planned

- **Tabs counted as one column by the converter:** what the field draws; no defect.
- **The debug desktop run sharing the WebView2 folder:** the view is InPrivate and keeps nothing of a page.
- **The card appearing while typing and taking pinned height in a short window:** laid out as Use the whole page's
  card on purpose, its gaps gone while typing.
- **A possible one-frame 184 dp chip move on a resize from 840 x 800 to 640 x 400:** seen in semantics only, not
  confirmed by a picture; not planned.
- **Not planned, low value:** the widget snapshot rebuilt for every library emission before its settle delay
  (unmeasured); `{key: la menor}` accepted as a key but not moved by a transposition; the web Release run on the dev
  server's origin; Android's debug build also answering `campfire://s/`.

## Measurements (desktop JVM, warm, 50,000-character song)

| Operation | Median |
|---|---|
| `hasChordLinesAbove`, per keystroke (before `00cb234c9`) | 0.52 ms |
| `merged` | 0.67 ms |
| Prettify with the move | 0.96 ms |
| Prettify alone | 0.33 ms |
