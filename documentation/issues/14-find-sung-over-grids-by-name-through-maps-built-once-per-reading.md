<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Find sung-over grids by name through maps built once per reading, so parsing and the editor's problems stay linear

**Kind:** performance · **Severity:** medium · **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/SectionGroup.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/SungOverDirectives.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProPlays.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/GridFinder.kt` (new),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSungSections.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProCaretSections.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/CLAUDE.md`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/CLAUDE.md`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/ChordProParserTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProProblemsTest.kt`

## Problem

`ChordProParser.parse` and `ChordProProblems.of` (run by the editor on every version of a text being typed) grow with the
square of a song's sections once it names `{x_campfire_over}` or `{x_campfire_hidden}`, though `edit/CLAUDE.md` says of
`ChordProProblems`: "One walk, linear in the text (a time-proportion test pins it)". The pinning test
(`ChordProProblemsTest`, `a text is read in time proportional to its length`) holds neither directive.

The quadratic places:

- `SectionGroup.applied` (inside every `parse`): every section with no directive scans every hidden label, two string
  allocations per comparison:

  ```kotlin
  val label = hiddenLabels.firstOrNull { SungOverDirectives.bindsByLabel(name, it) } ?: return@forEach
  ```

- `ChordProPlays.gridOf` / `gridNamed` scan the grids linearly, and `environmentOf`, `environmentNamed`, and `gridNamesOf`
  each recompute `ChordProGrids.gridsOf(song)` and `sectionNamesOf(song)` (whole-song walks):

  ```kotlin
  internal fun environmentOf(song: ChordProSong, sungOver: SungOver): Int? = gridOf(ChordProGrids.gridsOf(song), sectionNamesOf(song), sungOver)?.environment
  ```

  They are called once per sung section in `ChordProSungSections.problemsOf` (`ChordProPlays.environmentOf(song, sungOver)`)
  and `sectionsOf` (`val grid = sungOver?.let { ChordProPlays.environmentOf(song, it) }`), once per directive through
  `findsGrid = { ChordProPlays.environmentNamed(song, it) != null }`, and once per grid in `ChordProSungSections.gridNamesOf`.
- `ChordProSungSections.sectionsOf` matches every section against every grid, up to `MatchingGrid.MAX_TIMES` passes each:

  ```kotlin
  val matchingGrids = grids.mapNotNull { grid -> ChordProPlays.matchingTimesOf(grid, lines)?.let { MatchingGrid(grid.environment, it) } }
  ```

  `problemsOf` reads none of `matchingGrids`; it needs only the played grid's `times`.

Measured at HEAD with a probe (desktop JVM, fastest run). Input of `n` repeats, distinct labels:

```
{start_of_grid: G<i>}
{x_campfire_hidden}
| G | C |
{end_of_grid}

{start_of_verse: V<i>}
[G]a [C]b
{end_of_verse}
```

| n | `parse` | `ChordProProblems.of` | `of`, each verse also `{x_campfire_over: G<i>}` | `parse` of that |
|---|---|---|---|---|
| 64 | 3.6 ms | 9.5 ms | 54 ms | 0.35 ms |
| 256 | 17.8 ms | 95 ms | 381 ms | 1.5 ms |
| 1,024 | 161 ms | 437 ms | 2.56 s | 4.7 ms |
| 4,096 | 2.43 s | – | – | – |

The same 1,024 sections with shown grids and no directive: `of` 3.5 ms. `assertTakesTimeInProportion` fails for both:
`parse` at 4,096 sections took 1.49 s against 0.41 ms at 64 (bound 512×, measured ~3,600×); `of` at 1,024 took 429 ms
against 0.20 ms at 16 (~2,100×). A typed song is far smaller, but the editor reruns `of` per edit, and a long medley or
a converted songbook reaches hundreds of sections.

## Fix

Behaviour unchanged; only the lookups change.

1. **`SungOverDirectives`**: make `labelKeyOf` `internal` and add `internal fun nameKeyOf(name: String)` =
   `name.trim().map { it.uppercaseChar().lowercaseChar() }.joinToString("")`, the fold `equals(ignoreCase = true)` compares
   by, so that `matches(name, candidate)` ⇔ `!isReserved(candidate) && nameKeyOf(name) == nameKeyOf(candidate)`.
2. **`SectionGroup.applied`**: build the hidden labels once by key, the first of each key kept and empty keys left out
   (`bindsByLabel` never matches an empty key):

   ```kotlin
   val hiddenByKey = buildMap { hiddenLabels.forEach { label -> SungOverDirectives.labelKeyOf(label).takeIf { it.isNotEmpty() }?.let { putIfAbsent(it, label) } } }
   …
   val label = hiddenByKey[SungOverDirectives.labelKeyOf(name)] ?: return@forEach
   ```

   (`hiddenLabels` already leaves reserved labels out.)
3. **`GridFinder`** (new `internal class` in `grid/`, a file of its own): built once from a song, it holds `grids`
   (`ChordProGrids.gridsOf(song)`), `byEnvironment` (`grids.associateBy { it.environment }`), `sectionNames` (today's private `ChordProPlays.sectionNamesOf`, moved here), a map by
   `nameKeyOf` of each grid's name (`label ?: sectionNames[environment]`, reserved ones left out, first grid of a key kept),
   and a map by `labelKeyOf` of the hidden grids' labels (first kept, reserved and empty keys left out). It offers
   `named(name): PlayableGrid?` (today's `gridNamed`), `of(sungOver): PlayableGrid?` (today's `gridOf`: implicit → the
   hidden map by `labelKeyOf(sungOver.name)`, else `named`), and `names: Map<Int, String?>` (today's `gridNamesOf`).
4. **`ChordProPlays`**: `playsOf` builds one `GridFinder` and uses `finder.of(sungOver)`; `environmentOf`,
   `environmentNamed`, and `gridNamesOf` take a `GridFinder` instead of a song (a one-off caller builds one:
   `ChordProCaretSections`' `ChordProPlays.environmentOf(reading.song, sungOver)` becomes
   `GridFinder(reading.song).of(sungOver)?.environment`). `kindNameOf` stays where it is (the parser's `SectionGroup`
   calls it).
5. **`ChordProSungSections`**: `Reading` gets `val finder by lazy { GridFinder(song) }`; `problemsOf`, `sectionsOf`,
   `gridNamesOf` (`name?.takeIf { finder.named(it)?.environment == environment }`), and the relabel helpers that call
   `environmentNamed` / `gridNamesOf` use it (`findsGrid = { finder.named(it) != null }`, the shadowed-grid scan over
   `finder.grids` and `finder.names`). In the private `sectionsOf(reading)` add a parameter `withMatchingGrids: Boolean`:
   `problemsOf` passes false and gets `matchingGrids = emptyList()`, the public `sectionsOf(text)` true (the section sheet's
   choices, `SungChoice`, and `ChordProSungSuggestions` read it, only when the user opens them). `times` no longer goes
   through `matchingGrids`:

   ```kotlin
   val played = grid?.let(finder.byEnvironment::get)
   val times = sungOver?.times ?: played?.let { ChordProPlays.matchingTimesOf(it, lines) } ?: 1
   ```

   (the same value: the first matching passes of the played grid). The problems' shadowed-grid loop stays linear in the
   number of distinct ordinals times grids only where names repeat; replace its `grids.filter { … }` with the finder's
   grids grouped by key (`nameKeyOf`, or `labelKeyOf` for implicit), so each sung section looks up its key's other grids.
6. **CLAUDE.md**: `edit/CLAUDE.md`'s "One walk, linear in the text (a time-proportion test pins it)" becomes "One walk,
   linear in the text, a text naming `{x_campfire_over}` or hiding a grid included (time-proportion tests pin both)";
   `grid/CLAUDE.md`'s "`gridNamesOf` names only a grid its name finds" add "(`GridFinder`, built once per reading: every
   lookup by name is a map's)".

## Tests

- `ChordProParserTest`: `hidden grids bound by label do not slow the parse down`, with
  `fun text(size: Int) = (0 until size).joinToString("\n") { "{start_of_grid: G$it}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n{start_of_verse: V$it}\n[G]a [C]b\n{end_of_verse}\n" }`:
  `assertTakesTimeInProportion(wholeSize = 4_096, inputOf = ::text) { ChordProParser.parse(it) }` (fails at HEAD: ~3,600×).
  Add one binding: in `text(2)` with the verses labelled `G0` and `G1` instead, each verse's `sungOver` is
  `SungOver("G<i>", groove = null, ordinal = <i>, isImplicit = true)`.
- `ChordProProblemsTest`: `a text naming sung-over grids and hidden ones is read in time proportional to its length`,
  with the input holding both directives, every second verse sung over by label and every other by directive:
  `fun text(size: Int) = (0 until size).joinToString("\n") { i -> "{start_of_grid: G$i}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n{start_of_verse: ${if (i % 2 == 0) "G$i" else "V$i"}}\n${if (i % 2 == 0) "" else "{x_campfire_over: G$i}\n"}[G]a [C]b\n{end_of_verse}\n" }`;
  `assertTakesTimeInProportion(wholeSize = 4_096, inputOf = ::text) { ChordProProblems.of(it) }` (fails at HEAD), and
  `ChordProProblems.of(text(64))` is empty. Then `text(3) + "{start_of_verse}\n{x_campfire_over: Missing}\n[G]a\n{end_of_verse}"`
  has exactly one problem, `UNKNOWN_GRID`.
- The existing tests of `grid/` (`ChordProSungSectionsTest`, `SungOverNoneTest`, `ChordProSungSuggestionsTest`,
  `ChordProPlaysTest` and the rest) pass unchanged: no reading changes.
