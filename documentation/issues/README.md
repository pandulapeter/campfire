<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# 83rd review

Reviewed commit `e985a9e7b9` on `main` (2026-12-16): the 77 commits since `ec23e1b3f8`, 63 of them the 82nd sweep's own
fixes, which nobody had read as code. Angles: what those commits broke; the accent color and the held drags as a user
meets them; the structure and the tests of code written fast. Lean: four reviewers and a docs check, no live run.

## Headlines

1. The click pressed off while a backing is being arranged comes on instead (01), and a second refusal of the audio leaves
   the backing shown as playing in silence (02).
2. On the web, a Backspace can overtake the letter typed before it when a frame is long (03), a regression of `8eca2fca7e`.
3. Fixed already: a song padded with zero bytes was imported with them, and an import written whole after Android closed
   the app's screen was called interrupted.

## Fixed during the review

- `1bc5788e81` Correct the local source's notes on what happens to a Backing draft that cannot be read.
- `3c5f4ad417` Leave the zero bytes an old tool padded a song with out of the song it is imported as.
- `40cae471bf` Never say that an import was interrupted when it was written whole after Android closed the app's screen.
- `3018a7c6a7` Say in the accent color's description that it colors the titles in lists and settings, not those of a song's sections.
- `193f90e7da` Name the accent color's discs to screen readers as accents, apart from the theme colors of the same names.
- `41b5e4b81f` Test that every accent color stands out on what lights a chord too, and state the contrast it has there.
- `3f64761404` Bring two comments on the second accent up to date with the accent color.
- `57f624c1a2` Wait in the editor's pictures test for the app to know a song is saved before leaving the editor.
- `6a7a446f13` Remove two unused helpers of the promo video and the screenshots, and a stray comment of the import's UI test.
- `608c058ca5` Note an import as finished where its write ends, so that one that failed part way is still reported after the app's screen was closed.
- `da70543f4a` Find the pictures and attachments named on the last line of a song an old tool padded with zero bytes.
- `b3afe931d9` Say song list rather than setlists in the Hungarian and Romanian descriptions of the accent color.
- `798d5139b9` Name the Blues backing style's second guitar in the app's language.

## Index

| Plan | Title | Severity | Lane |
|---|---|---|---|
| 01 | Stop a playing click when it is pressed while a backing is still being arranged | medium | P |
| 02 | Let every stop of the click reach who follows it, a second refusal included | medium | P |
| 03 | Keep the web editor's keys in the order they were pressed when a frame is long | medium | W |

## Lanes

| Lane | Area | Plans | Files owned |
|---|---|---|---|
| W | the web's text input | 03 (three commits) | `app/web`, `.github/scripts/run_web_flows.mjs` |
| P | the click and the backing | 01 → 02 | `libs/metronome`, `presentation/music` |

**Merge order:** W, P. They share no file; W is the smaller. 01 and 02 are in one lane as both add to `BackingPlayerTest`.

## The challenge

Two fresh agents tried to break the plans; all three were amended, none dropped. 01: the choice moved into
`BackingPlayer.toggleClick`, and a press whose backing is gone by the time it is decided no longer starts a click. 02: the
guard that keeps a stop of a stopped engine silent is spelled out, and every reader of the state was checked. 03: all three
faults were reproduced in headless Chromium and two of them in WebKit; B and C each had a hole, now closed.

## Decisions

- **The Blues style's second guitar stays in Blues** (owner, 2026-12-16): a one-time exception to "a released built-in never
  changes". Not to be raised again.
- The accent color's description was made to match what takes the accent; a song's own section titles keep the primary.

## Checked and found solid

The editor field's line drawing and its caches; the faster grid matching, which answers as before; the conditionals and
block edits; `EditorSession`; text detection everywhere it is asked; the changed-only refresh; setlists of a newer format;
nested archives; skipped files' reasons; the Windows exports; the order of play and stop; the web's and iOS's failing
outputs; the held drag against Foundation's own, with a second finger, a cancel, and a row removed under it; the accent
on every surface it rests on; the muted tracks' fade; the store, website, and README screenshot commands; the promo video.

## Dropped after verification

- A chord lit while it plays is under 4.5:1 with most accents (never under 3:1, as Campfire's own orange is): a moving
  highlight, not text at rest. The claim was corrected and the floor is tested.
- Stop on the Android notification or the iOS lock screen while a click plays and a backing is being arranged ends the
  click alone, the backing then starting from silence: a window of a moment, on a screen left right after pressing play.
