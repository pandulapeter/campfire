<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: one rule for every instrument selector, ChordPro's

**Status:** not started. [Issue 25](https://github.com/pandulapeter/campfire/issues/25) asked for ChordPro's
conditional directives; sections and one-line directives got them, but a tab (`{start_of_tab-ukulele}`) and sheet music
(`{start_of_abc-piano}`) still follow Campfire's older rule of their own, which ChordPro does not have: one written
for another instrument is shown anyway, a tab moved to the reader's. The goal is that no directive is special: a
selector is a condition wherever it is written, answered in one place. `chordpro/` is `libs/chordpro`'s package, `ui/`
the `com.pandulapeter.campfire.presentation.ui` package.

## What is wrong today

The issue's file gives the ukulele a tabbed intro and the guitar a chord intro:

```
{start_of_tab-ukulele: Intro}
…
{end_of_tab}

{start_of_verse-guitar: Intro}
[C]  [F] [G] [C]
{end_of_verse}
```

A ukulele player sees the tab alone, as written. A guitarist sees the tab moved to the guitar ("Ukulele tab, moved to
your instrument") and the verse: the intro twice. `ChordProConditionals.resolved` passes tabs and delegated
environments by, and `ChordProTabs.select` answers them with a rule of its own: the ones written one after the other
are versions of one piece of music, and a reader with none of them is shown the guitar's, else the first.

## Decisions

- **One rule, in one place.** `ChordProConditionals.resolved` answers the selector of every directive: a section, a
  grid, a one-line directive, and now a tab and a delegated environment (`abc`, `ly`, `svg`, `textblock`), left out
  whole for a reader the selector does not name (a negated one for the reader it names), with nothing in its place.
  `ChordProTabs.select`, its groups, and its fallback to the guitar's or the first are deleted, not narrowed.
- **A tab without a selector is still for everybody and still moved** to the reader's instrument, its tuning read from
  its string names (`chordpro/tabs`). This is how an author asks for what a lone selector tab did until now; ChordPro
  has nothing against it.
- **A selector that holds still says what the music is written for.** A tab shown to its reader keeps its selector as
  its staff's instrument (a four-line `-banjo` tab is a banjo's, not a bass's), so `resolved` leaves that start line
  as written where every other directive loses its selector. The same goes for `{define-mandolin}` and
  `{chord-ukulele}`: a shape is already shown only to the players of the instrument it is for, and its selector is
  what names that instrument, so the line stays; the step below only checks that it agrees with the rule (families,
  negation).
- **The families stay** (`Instrument.selectors`): a seven-string guitarist reads a `-guitar` tab, moved to seven
  strings, and a keyboard player a `-piano` tune. A reader matching two tabs written side by side (`-guitar-7` and
  `-guitar`) sees both, as they already see both sections written so.
- **`Other` reads nothing written with a selector**, a tab included, as its sections already are. It keeps unselected
  tabs as written.
- **Read as written, a tab is treated as a section is**: whatever reads the file for nobody in particular (the editor's
  text, the writers) passes a tab's selector over as it passes a section's. Where the editor reads for the reader
  (the Visual pane's drawn tabs, the plays it matches to song details') it asks `ChordProConditionals` the same
  question it asks for a section, never a rule of the tabs' own.
- **Playing follows the reading**: a tab left out for the reader is not a play in the song's order.
- **The file and the editor keep every tab.** "Who it's for" keeps writing the selector, which now means exactly what
  it says.
- **No migration**: an existing file with a lone selector tab is read by the new rule; nothing is rewritten.

## Steps

One commit each; the suites before landing.

1. **The rule** (`chordpro/syntax/ChordProConditionals.kt`): tabs and the delegated environments join the environments
   `resolved` leaves out whole (`playerEnvironments` goes; a start that holds keeps its line), and one public answer
   says whether a selector holds for a reader's selectors. `SongRenderer` already parses the reader's text
   (`readerTextOf`), so song details, the PDF, and the lists follow; `SongMappers`' summary too.
2. **The old rule removed** (`chordpro/tabs/ChordProTabs.kt`): delete `select`, `shownOfGroup`, `EnvironmentsOf`' groups,
   and `FALLBACK_SELECTOR`; `withNotices` stays. `SongRenderer` drops its call. `ChordProPlays.playsOf` and
   `VisualDrawnContents.hiddenRunsOf` (which has a grouping of its own) ask step 1's answer for each tab. Check that a
   section whose `{x_campfire_over}` names a tab left out for the reader is sung as one naming no tab.
3. **Definitions checked** (`chordpro/voicings`): a test that `{define-ukulele}` and `{chord-ukulele}` reach only the
   ukulele's players, a family's (`-guitar` for seven strings) its family, and a negated one everybody else; fix what
   disagrees, in `voicings/`.
4. **Tests**: move the group and fallback cases of `ChordProTabsTest` to `ChordProConditionals`' tests under the new
   rule, add the issue's file read as a guitarist (the verse, no tab), a ukulele player (the tab, no verse), and
   `Other` (neither), a `{start_of_abc-piano}` read by a guitarist (left out), and one for the plays of a song whose
   only tab is another instrument's. Then `./gradlew desktopTest` and `./gradlew :tools:screenshots:test`, fixing
   whatever leaned on the fallback. The demo "House of the Rising Sun" (five selector tabs) is left as it is.
5. **The words**: `ChordProConditionals`' KDoc (no directive passed by; why a tab's and a definition's start keep
   their selector), `ChordProDirectives`', `ChordProLine.Tab.selector`'s, and `ChordProPlays.playsOf`'s, and the lines
   stating the old rule in `chordpro/tabs/CLAUDE.md` (two), `libs/chordpro/CLAUDE.md`, `ui/tabs/CLAUDE.md`,
   `ui/visual/CLAUDE.md`, and `documentation/BACKING_FORMAT.md` ("only the one shown to the reader plays").
6. **Close out**: remove this plan and its roadmap entry, and hand the owner a short reply for the issue (the tab is
   now left out, and a tab without a selector is the way to have it moved for everybody).
