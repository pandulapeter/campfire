<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a tab's selector is a condition, as ChordPro reads it

**Status:** not started. [Issue 25](https://github.com/pandulapeter/campfire/issues/25) asked for ChordPro's
conditional directives; every directive and section got them, but a tab (`{start_of_tab-ukulele}`) and sheet music
(`{start_of_abc-piano}`) still follow Campfire's older rule, which ChordPro does not have: a tab written for another
instrument is moved to the reader's instead of being left out. The goal is one rule for every selector, the standard's.
`chordpro/` is `libs/chordpro`'s package, `ui/` the `com.pandulapeter.campfire.presentation.ui` package.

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
your instrument") and the verse: the intro twice. `ChordProTabs.select` reads tabs written one after the other as
versions of one piece of music and shows a reader with none of them the guitar's, else the first; a verse is not part
of such a group, and ChordPro knows no such groups at all.

## Decisions

- **A selector on a tab or a delegated environment is a condition**, read as `ChordProConditionals` reads every other:
  shown to the players it names (a negated one to everybody else), left out for the rest, with no notice in its place,
  as none stands in a section's. No groups, no fallback to the guitar's or the first.
- **A tab without a selector is still for everybody and still moved** to the reader's instrument, its tuning read from
  its string names (`chordpro/tabs`). This is how an author asks for what a lone selector tab did until now; ChordPro
  has nothing against it.
- **The families stay** (`Instrument.selectors`): a seven-string guitarist reads a `-guitar` tab, moved to seven
  strings, and a keyboard player a `-piano` tune. A reader matching two tabs written side by side (`-guitar-7` and
  `-guitar`) sees both, as they already see both sections written so.
- **`Other` reads no selector tab**: nothing is written for it, as with its sections. It keeps unselected tabs as
  written.
- **Playing follows the reading**, as it does now: a tab left out for the reader is not a play in the song's order.
- **The file and the editor keep every tab.** The Text pane shows all; the Visual pane draws the reader's and keeps the
  others as named rows, as today. "Who it's for" keeps writing the selector, which now means exactly what it says.
- **A chord's definition is untouched** (`{define-ukulele}`, `chordpro/voicings`).
- **No migration**: an existing file with a lone selector tab is read by the new rule; nothing is rewritten.

## Steps

One commit each; the suites before landing.

1. **The rule** (`chordpro/tabs/ChordProTabs.kt`): `select` judges each environment by its own selector. Replace
   `shownOfGroup` with a single-environment answer (selector null: shown; negated: shown unless the reader's; else
   shown when it is one of the reader's), and delete the groups in `EnvironmentsOf`, `FALLBACK_SELECTOR`, and the
   KDoc's reasoning for them. A comment written inside a tab still goes with it. `SongRenderer` and
   `ChordProPlays.playsOf` call `select` and follow unchanged; read both to confirm, and check a section whose
   `{x_campfire_over}` names a tab left out for the reader is sung as one naming no tab.
2. **The Visual pane** (`ui/visual/VisualDrawnContents.kt`): `hiddenRunsOf` asks the same single-environment answer
   and loses its own grouping.
3. **Tests**: rewrite the group and fallback cases of `ChordProTabsTest` for the new rule, add the issue's file read
   as a guitarist (the verse, no tab), a ukulele player (the tab, no verse), and `Other` (neither), and one for the
   plays of a song whose only tab is another instrument's. Then `./gradlew desktopTest` and
   `./gradlew :tools:screenshots:test`, fixing whatever leaned on the fallback. The demo "House of the Rising Sun"
   (five selector tabs) is left as it is.
4. **The words**: `ChordProConditionals`' KDoc (tabs and delegated environments are conditions now, answered in
   `tabs/`; definitions are still not), `ChordProDirectives`' and `ChordProLine.Tab.selector`'s, and the lines stating
   the old rule in `chordpro/tabs/CLAUDE.md` (two), `libs/chordpro/CLAUDE.md`, `ui/tabs/CLAUDE.md`,
   `ui/visual/CLAUDE.md`, and `documentation/BACKING_FORMAT.md` ("only the one shown to the reader plays").
5. **Close out**: remove this plan and its roadmap entry, and hand the owner a short reply for the issue (the tab is
   now left out, and a tab without a selector is the way to have it moved for everybody).
