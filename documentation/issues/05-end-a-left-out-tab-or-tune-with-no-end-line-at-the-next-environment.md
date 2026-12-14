<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# End a left-out tab, grid, or tune that has no end line at the next environment's start

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProConditionals.kt`,
its test in `libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/syntax/` (grep
`ChordProConditionals.resolved`), `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/CLAUDE.md`
if it states the rule
**Challenged:** amended — the scanner's answers are now stated (an unclosed tune keeps a start written without a colon,
so there the page already agrees), the guard `!line.isDelegated` is dropped from the new test, which otherwise never
fires after a tune, any `{end_of_…}` also ends such an environment as the parser reads it, and the tests name
`ChordProConditionalsTest` and cover the tune, the stray end line, and two tab versions without end lines between them.

## Problem

`ChordProConditionals.resolved` blanks a section written for another instrument, up to its end line. A section with no
end line ends "before the next section's start", decided by `startsSection`:

```kotlin
leftOut?.let { environment ->
    if (directive != null && !line.isDelegated && startsSection(directive.name)) {
        leftOut = null
    } else {
        leaveOut()
        if (directive != null && ChordProEnvironments.endOfEnvironment(directive.name)?.lowercase() == environment) leftOut = null
        return@forEach
    }
}
…
private fun startsSection(name: String) = name == NEW_SONG || name == NEW_SONG_SHORT ||
    ChordProEnvironments.startOfEnvironment(name)?.lowercase()?.let { it != ChordProVocabulary.TAB && it != ChordProVocabulary.GRID && it !in ChordProEnvironments.delegateEnvironments } == true
```

`startsSection` leaves out tabs, grids, and delegated environments because a verse left out may hold them. Where the
environment left out is itself a tab, a grid, or a delegated one (`{start_of_tab-ukulele}` with its `{end_of_tab}`
forgotten), nothing can be nested in it, yet a `{start_of_grid}` or another `{start_of_tab}` written for everybody
after it is blanked too, up to the next verse, chorus, or bridge. The parser, `TabEnvironmentSpan`, and
`TuneEnvironmentSpan` all close such an environment at any start. The file is untouched; a guitarist's page and
backing lose the grids and tabs after the ukulele's unclosed tab.

## Fix

What `ChordProLineScanner` (the parser's rule) reports, checked:

- After an unclosed `{start_of_tab}` or `{start_of_grid}`, any `{start_of_…}` line is a directive with
  `isDelegated == false` and `environmentAfter` the new environment; any `{end_of_…}`, whatever it names, closes the
  open one (`environmentAfter` null).
- After an unclosed delegated environment (`abc`, `ly`, `svg`, `textblock`), lines are read by
  `ChordProDirectives.matchDelegatedDirective`: an `{end_of_…}` or a directive with a colon is one, so
  `{start_of_grid: Solo}` ends the tune (`isDelegated == true` on that line, `environmentAfter == "grid"`), while
  `{start_of_grid}` and `{new_song}` written without a colon are lines of the tune (directive null) and the page reads
  them so: there `resolved` already agrees and nothing changes.

So in the `leftOut?.let` branch, where `environment` is `ChordProVocabulary.TAB`, `ChordProVocabulary.GRID`, or in
`ChordProEnvironments.delegateEnvironments` (an environment nothing is nested in), the leaving out:

- ends before a line whose `directive` is non-null and `ChordProEnvironments.startOfEnvironment(directive.name) != null`,
  or, when `!line.isDelegated`, is `{new_song}` or `{ns}`. No `!line.isDelegated` guard on the start test: the scanner
  has already applied the delegated rule in deciding that `directive` is non-null, and with the guard the start after
  an unclosed tune would never end it;
- ends through (blanking it, as now) a line whose directive is any `{end_of_…}`
  (`ChordProEnvironments.endOfEnvironment(directive.name) != null`), not only its own: the parser closes the open
  environment at any end, so `{start_of_verse}`, `{start_of_tab-ukulele}`, a staff line, `{end_of_verse}`, then lyrics
  leave the lyrics after it out today for a guitarist and should not.

For a lyric section (`chorus`, `verse`, `bridge`, or any other) both tests stay as they are (`startsSection`, and the
end naming its own environment), since a verse left out holds tabs, grids, and tunes with their own end lines. Write it
as one private `fun endsBefore(…)` / `endsWith(…)` pair or a `holdsOthers` flag computed once when `leftOut` is set,
whichever reads shorter.

Well-formed files read as before: a tab, grid, or tune left out and closed by its own end holds no start, and its own
end ends it either way; a verse left out keeps the old tests. The one change to a file that is valid as the parser reads
it is two versions of a tab with no end line between them (`{start_of_tab-guitar}`, its staff, `{start_of_tab-ukulele}`,
its staff, `{end_of_tab}`): the parser reads two tabs, and a ukulele player now sees their own instead of losing it with
the guitar's.

Update the KDoc sentence of `resolved` ("A section with no end of its own ends before the next section's start or
`{new_song}`") to add that a tab, a grid, or a handed-over environment, which holds no other, ends before any
environment's start and at any environment's end, as the parser reads it. No `CLAUDE.md` of `libs/chordpro` states the
rule (checked), so none changes.

## Tests

In `libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProConditionalsTest.kt`, beside
`a section left out with no end of its own ends before the next section`, using its `guitar` and `ukulele` lists and
its `readFor` helper where the parsed song says it more plainly:

- `` `a tab left out with no end line ends before the grid after it` ``: `{start_of_tab-ukulele}`, two staff lines,
  `{start_of_grid}`, a bar row, `{end_of_grid}`, resolved for `guitar`: the tab's three lines are `#`, the grid's lines
  are unchanged, and the line count is the text's.
- `` `a tune left out with no end line ends at a start the parser reads but not at one it does not` ``:
  `{start_of_abc-piano}`, `X:1`, `{start_of_grid: Solo}`, a bar row, `{end_of_grid}` keeps the grid for `guitar`; the
  same with `{start_of_grid}` written without a colon is `#` to the end, as the parser reads it as the tune's.
- `` `a tab left out with no end line ends at the end of the verse around it` ``: `{start_of_verse}`,
  `{start_of_tab-ukulele}`, a staff line, `{end_of_verse}`, `Words`, resolved for `guitar`: the tab's lines and the end
  line are `#`, `Words` is kept.
- `` `of two tab versions with no end line between them each player sees their own` ``: the text above, read with
  `readFor` for `ukulele` and for `guitar`: each gets only its own staff line in `tabLines()`.
- `` `a verse left out with no end line still holds the grid inside it` ``: `{start_of_verse-ukulele}`, a lyric line,
  `{start_of_grid}` … `{end_of_grid}`, `{start_of_chorus}`: everything before the chorus is `#` lines, as today.
