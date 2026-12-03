<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# 65th review: the ChordPro 6 support and the right-to-left import

Reviewed commit: `26bdfcdef` on `main` (2026-12-03). Angle: regression and correctness of the 22 commits since the 64th
(`2b97de07f..26bdfcdef`): the ChordPro 6 support (several artists, sort titles, chord diagrams among the lines, strum
arrows, lines joined by a backslash, struck, raised, lowered, and coloured words), the right-to-left PDF and web page
import, and the CI cache changes, with hostile input on the new parsing. Lean: three reviewers, a docs check (no false
claim found), no live run.

## Headlines

- No data loss, crash, or store blocker in the released app; everything below is in work not yet released.
- Fixed at once: Prettify, which every import runs, broke a song that used a backslash line join (a section never
  closed, or a tempo the song never had), and two hostile-PDF paths took quadratic time.
- **02:** a right-to-left row with a chord over every letter still converts in quadratic time (40,000 letters: 13.6 s
  against 8.8 ms for a sixty-fourth), in code older than the range.
- **05:** one chorded line before the first heading (a pickup line before `[Verse 1]`) makes every labelled section of
  an ordinary chord sheet end at its first blank line.
- **06:** a `{chord}` among a section's lines cuts the section in two even where no diagram is drawn, and renumbers the
  folds saved for the sections after it.

## Fixed during the review (`c140ac6dc..8787dda53`, landed on `main`, not pushed)

| Commit | Message |
|---|---|
| `c140ac6dc` | Keep a section's end apart from a line ending in a backslash before a blank line when prettifying. |
| `be37f1371` | Leave a tempo or time written as the rest of a line ending in a backslash where it stands when prettifying. |
| `fedee6b22` | Read a song's summary again once an edit leaves a line ending in a backslash. |
| `e19d9584d` | Keep the songs without an artist in their place when one of them names a sort artist. |
| `652d309a5` | Read a PDF line of glyphs all set far apart in time in proportion to them. |
| `9ffd38664` | Split a right-to-left header line of letters all drawn far apart in time in proportion to them. |
| `913cc5798` | Leave out a right-to-left row's padding without walking its chords again for every run of it. |
| `e951f9721` | Say how CI reads its restored build cache where the build cache is switched on. |
| `8787dda53` | Document the blank line that prettifying keeps after a line ending in a backslash. |

The last one came from the regression read of the first eight, which found them equivalent where they claim to be.

## Index

| # | Plan | Severity | Lane |
|---|---|---|---|
| 01 | Edit a cover, link, tag, or language written over several lines | medium | C |
| 02 | Place right-to-left chords in linear time | medium | I |
| 03 | Keep a chord row over its lyric when a control is printed beside it | medium | I |
| 05 | End a labelled section at its next heading after a loose first line | medium | I |
| 06 | Keep a section whole around a chord diagram it asks for | medium | P |
| 07 | Fade the placed chord diagrams out when diagrams are switched off | low | P |
| 09 | Read the strum arrows of a grid aloud as words | low | C |
| 10 | Set a chord over its syllable after raised or lowered text in the PDF | low | P |

## Lanes

| Lane | Area | Plans, in order | Files owned |
|---|---|---|---|
| I | the importer | 02 → 03 → 05 | `libs/chord-sheet/**`, `data/formats/**` |
| P | the song view and the PDF | 06 → 10 → 07 | `presentation/song-view/**` but `songLayout/GridBars.kt`, `songView/GridLineDescription.kt`, and their tests; `presentation/feature-song-details/**` |
| C | `:libs:chordpro` and the grid's description | 01 → 09 | `libs/chordpro/**`, `gradle/compose-stability.conf`, `presentation/song-view/**/songLayout/GridBars.kt`, `songView/GridLineDescription.kt`, and their tests, every `strings.xml` |

**Merge order: I, P, C.** I touches nothing the others read; C goes last since it changes the model `:presentation`
reads (`GridToken.Strum`) and every `strings.xml`. No file is shared between lanes: 09's two song-view files are C's,
never P's.

03 and 05 can shift how ordinary sheets import: each says to run the private import corpus (and 05 the page corpus)
before and after, and to revert if a score falls. Lane I's worktree therefore needs `local.properties` copied in (for
`campfire.importCorpus` and `campfire.pageCorpus`), or the properties passed with `-P`.

## The challenge

Two fresh agents, one for lane I and one for lanes C and P, tried to break every plan.

- **01 amended:** a missed caller (`ChordProHighlighter` reads `bodyStartIndex`), the Title button selecting in place
  without an edit where the value sits on one line, `removeTag` returning the text unchanged, two stale doc passages,
  and which part to drop first if a test resists.
- **02 amended:** the plan called a list bounded that is not (every chord left of a right-to-left row's end is set at
  one index, shifting one list); it is now a deque. `NaN` edges stay out of the index.
- **03 amended:** only a chord row set wholly in monospace is read last (a margin label that is a chord's name would
  otherwise be lost), and the margin label join is narrowed so it cannot rejoin a header's parts or turn a control into
  a section label.
- **05 sound.**
- **06 amended:** a continuation is numbered by the timings and diagrams before it whether or not they are drawn, so the
  diagrams switch moves no fold; a recalled chorus joins over its diagrams on screen and in the PDF.
- **07 sound.**
- **09 amended, smaller:** the strokes replace the model's arrows instead of standing beside them.
- **10 amended:** a measuring step dropped; the two other readers of the widths named.
- **04 and 08 dropped** (below).

## Decisions

None open. Dropping 04 and 08 follows the challengers' recommendations; say so if either should be planned after all.

## Checked and found solid

- File names with several artists (the first artist, as before), the metadata form's write-back (an unchanged credit
  keeps its lines), Duplicate, export and print names.
- Bracketed chord definitions, `{chord}` blocks through transposition and notation, grid strums never read as chords,
  colour spans on hostile markup, the hidden styling directives (exact names only).
- Placed diagrams on screen and in the PDF (instrument, capo, `{define}`, switches), strum rows in both, every markup
  span clamped, the new strings present in all 14 languages.
- The page scripts: valid JavaScript, the iOS share extension's copy equal to the shared one, left-to-right pages gated
  out of every right-to-left rule.
- CI's cache: saved only from `main`, keyed by job, system, and run, safe with the configuration cache. The slowdown
  tests can still fail on quadratic work.

## Dropped after verification

- **A second `{sortartist}` is not marked invalid:** the specification pairs sort artists with artists by position; only
  the first is used, and marking a valid file's line would be wrong.
- **04, a word space lost between two right-to-left words under a wide chord:** real in the code, but padding and a word
  space cannot be told apart by width, no producer is known to write such a row, and the package asks for a corpus
  document before a converter fix.
- **08, the editor preview's first build running the shape search:** unmeasured, limited to songs with a `{chord}`, and
  its fix would bring a shape fading in on the first frame.
- **Text rewriters disagreeing with the parser about an environment directive swallowed by a backslash**
  (`Lyrics \` then `{start_of_abc}`): needs a stray backslash right before a section's start; not planned.
- **A lyric's formatted text rebuilt on each step of a theme fade:** the caller recomposes on the colour anyway, and the
  fade is a few steps.
- **The page scripts' cost on a hostile page:** bounded by the host's 20 s and hurting only that page.
