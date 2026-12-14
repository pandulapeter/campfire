<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Number a song's ABC tunes by `{start_of_abc}` run, as the text edits do, so a tune inside a section plays and styles as itself

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/model/ChordProLine.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProSectionBuilder.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProTunes.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProPlays.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/TuneEnvironmentSpan.kt` (KDoc only),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/PlayableTune.kt` (KDoc only),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/CLAUDE.md`, `libs/chordpro/CLAUDE.md`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/ChordProParserTest.kt` (existing `Verbatim`
expectations gain their number), `libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProTunePlaysTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProTuneStylesTest.kt`, and a new
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProTuneRunsTest.kt`
**Challenged:** amended — the parser step reuses `hasLineModeLine` within `ChordProSectionBuilder`'s 7-line budget
and keeps the number across a cut (`{comment}`, `{tempo}`, `{transpose}` inside a tune, which `tunesOf` today counts
as two tunes); "a section that is wholly one tune" is the section a `{start_of_abc}` opened itself
(`SectionType.Custom("abc")`), which a cut keeps, for `playsOf` and `namesOf` alike; a cut tune joins the
"count the same tunes" test; doc edits replace words rather than add them.

Plan 04 (`04-name-a-drawn-abc-tune-as-the-backing-names-it.md`) builds on this one: land this first.

## Problem

Quoted at `e4c938da35` (none of these files changed since `0f0287092b`).

A song's ABC tunes are numbered two ways, and the numbers are the one key every reader and writer of a tune shares
(`PlayableTune.environment`, `SongBackingPlays.tunes`, `tuneStyles`, `BackingPlace.Tune` → `SongGridBacking.tuneWritten`,
`SongStylePick.tune`):

- **By section block**, in `ChordProTunes.kt`:

  ```kotlin
  public fun tunesOf(song: ChordProSong): List<WrittenTune> {
      var transpose = 0
      return song.blocks.mapNotNull { block ->
          if (block is ChordProBlock.Transpose) transpose = block.semitones
          (block as? ChordProBlock.Section)?.abcText()?.let { WrittenTune(it, transpose) }
      }
  }
  …
  internal fun ChordProBlock.Section.abcText(): String? {
      val tune = lines.filter { it is ChordProLine.Verbatim || it is ChordProLine.Blank }
      if (tune.none { it is ChordProLine.Verbatim && it.environment == ABC_ENVIRONMENT }) return null
      return tune.joinToString("\n") { (it as? ChordProLine.Verbatim)?.text.orEmpty() }
  }
  ```

  `namesOf` walks the same sections, and `ChordProPlays.playsOf` counts them the same way:

  ```kotlin
  is ChordProBlock.Section -> {
      if (block.abcText() != null) {
          tunes[tuneEnvironment++]?.let { tune -> plays += SongPlay(PlayedTune(tune), sung = null, styleName = null, tempo = tempo ?: tune.tempo) }
          return@forEach
      }
      if (!block.isContinuation) sung(block)
      block.lines.forEach { line -> … grids and tabs at their places … }
  }
  ```

- **By `{start_of_abc}` run in the text**, in `TuneEnvironmentSpan.spansOf` (every start or end closes a span; a span
  holding no non-blank line has no number), which `ChordProTunes.stylesOf`, `environmentAt`, and `withTuneStyle` use.

Both agree only while every `{start_of_abc}` is a section of its own. But the parser keeps a delegated environment
written inside an explicit section in that section (`ChordProSectionBuilder.openDelegated`: "inside an explicit
section it is a run of that section's lines, like a tab, and the section goes on after it"; `libs/chordpro/CLAUDE.md`
says the same), while `ChordProLine.Verbatim`'s KDoc still claims "Such an environment is always a section of its own,
so a run of these lines is the whole section", and `tunesOf`'s "(an environment is always a section of its own)". A
probe (`ChordProParser.parse` then the functions above, deleted since) showed each effect:

1. **A section holding a tune loses everything else it plays.** For

   ```
   {start_of_grid: Solo}
   {x_campfire_hidden}
   | C . . . |
   {end_of_grid}
   {start_of_verse}
   {x_campfire_over: Solo}
   [C]Sung line
   {start_of_abc}
   X:1
   K:G
   G4|
   {end_of_abc}
   {end_of_verse}
   ```

   the verse is parsed with `sungOver = Solo`, yet `playsOf(song, null)` is `[]` and with the tune heard
   `[PlayedTune/null]`: the verse sung over Solo never plays. With a `{start_of_grid} | G . . . | {end_of_grid}` inside
   the same verse instead, that grid (environment 1) never plays either: `[PlayedGrid/null]` for the Solo grid alone.
   Tabs inside such a section are skipped the same way.

2. **Two tunes in one section are one tune to the backing and two to the text edits.** For a verse holding
   `{start_of_abc} X:1 … {end_of_abc}`, `{start_of_abc} X:2 … {end_of_abc}`, and a `{start_of_ly}` run, followed by a
   standalone `{start_of_abc} X:3 …`, `tunesOf` gives two tunes, `["X:1⏎K:G⏎G4|⏎X:2⏎K:D⏎D4|⏎\relative c' { c4 }",
   "X:3⏎K:A⏎A4|"]`, while `stylesOf` gives three entries and `environmentAt` puts the `X:3` line in tune 2. So the
   backing plays X:3 as tune 1, and a style the Visual pane picks for it (`EditorStyleWrites`:
   `ChordProTunes.withTuneStyle(text, it, styleName)` with `it` = 1) is written into the X:2 run's block
   (`{start_of_abc}⏎{x_campfire_style: Waltz}⏎X:2…` in the probe's output): the user's file gains a style line in the
   wrong tune, and X:3 keeps playing the style it had. Every tune after such a section is off by one the same way, in
   `SongBackingPlays.tuneStyles`, `BackingLoop`'s `tuneStyles`, `VisualDrawnContents.tunesOf` (which mixes
   `environmentAt`'s number with `tunesOf`'s list), and `BackingSession.pickForTune`.

3. **A section's other delegated lines join its tune.** `abcText` joins every `Verbatim` line of the section, so the
   `ly` line above went to abc2svg as part of the tune.

4. **A tune cut by a block is two tunes to the backing.** The parser cuts a section at a `{comment: …}`, a differing
   `{tempo: …}`, a `{transpose: …}`, or a `{chorus}` written inside a tune (`SectionBuilder.addBlock`; the parser test
   `` `an abc block cut by a comment keeps its lines verbatim on both sides` `` pins two sections), and `abcText` makes
   a tune of each half, while `TuneEnvironmentSpan` sees one: every tune after it is off by one in the same way as
   above.

Separately, `abcText` keeps a blank line after `{start_of_abc}`: `{start_of_abc}⏎⏎X:1⏎K:C⏎C|⏎⏎{end_of_abc}` gives the
tune text `"⏎X:1⏎K:C⏎C|"` (probe). abc2svg performs that text, so every `TuneNote.offset` the backing hears is one past
the offset the page draws the note at (the page's run starts at `X:1`), and no note of such a tune is ever lit. The
keys the page matches tunes by are trimmed, which hides the shift everywhere but in the offsets.

Who meets it: anyone who writes an `abc` block inside a `{start_of_verse}` … `{end_of_verse}` (or any explicit
section), or a blank line right after `{start_of_abc}`. The ABC importer writes each tune as a standalone block
(`AbcToChordPro.abcBlock`), so imported songs are right; hand-written and pasted ones are not.

## Fix

Number a tune by its `{start_of_abc}` run in the parser, as a tab's and a grid's runs are numbered, and make every
reader of tunes use that number.

1. **Model.** Give `ChordProLine.Verbatim` a `val tune: Int? = null`: for a line of an `abc` run, which
   `{start_of_abc}` of the song it was written in, counted from 0 in file order over runs holding a line (the
   `Tab.environment` and `Grid.environment` pattern); null for `ly` and `svg`. Rewrite the class KDoc: inside an
   explicit section the environment is a run of that section's lines, anywhere else a section of its own. The default
   keeps every hand-built `Verbatim` in tests compiling; `ChordProSerializer`'s round trip is unaffected (the number is
   read, never written). No file is written differently: this is reading only.

2. **Parser** (`ChordProSectionBuilder`, 493 lines of the 500 a main file may hold: the change adds at most four).
   Keep `private var abcEnvironments = 0` (one line of KDoc, as `gridEnvironments`'), and no new flag: `hasLineModeLine`
   already says whether the open environment has had a line, is reset by `startLineMode`, and is never reset by
   `close()`, so it survives the cut `addBlock` makes for a `{comment}`, `{tempo}`, `{transpose}`, or `{chorus}` inside a
   tune (which saves and restores `lineMode` and `delegatedEnvironment` around `close()`). In `addContent`, change

   ```kotlin
   if (lineMode == LineMode.TAB || lineMode == LineMode.GRID) hasLineModeLine = true
   ```

   to `if (lineMode != null) hasLineModeLine = true` and move it after the `lines += when (lineMode) { … }` statement, so
   that `verbatimLine` reads it before it is set (only `finishLineMode` reads it otherwise, and a delegated run holds no
   `lineModeComments`, whose comments are `isInTabOrGrid` only). In `verbatimLine`, for `environment == "abc"`, pass
   `tune = if (hasLineModeLine) abcEnvironments - 1 else abcEnvironments++`, the `gridEnvironments`/`gridLines` idiom a
   few lines above it; reword `hasLineModeLine`'s KDoc from "the tab or grid environment" to "the environment". Both
   halves of a tune cut by a block then carry one number, as `TuneEnvironmentSpan` (which reads a directive inside a
   tune as one of its `directives`) counts one span. A run of blank lines only
   emits no `Verbatim`, so it numbers nothing, as `TuneEnvironmentSpan` skips it; nor does a run holding only directive
   lines, which the span never counts either. A recalled chorus copies its lines,
   number included, and `tunesOf` reads only the song's own blocks, so a recall adds no tune.

3. **`ChordProTunes`.** Replace `Section.abcText()` with one private walk over the song's own `Section` blocks that
   collects, per tune number in order, the lines from its first `Verbatim` to its last (blank lines between them kept,
   blank lines before the first and after the last dropped, other `Verbatim` environments and every non-`Verbatim`
   line left out), joined with `"\n"`, with the `{transpose}` in force at its first line, and whether the run is its
   section: the section the `{start_of_abc}` opened itself (`openDelegated` opens it as
   `ChordProParser.sectionType("abc")`, `SectionType.Custom("abc")`, which both halves of a cut tune keep), rather than
   a run inside a verse, chorus, or other section. A check of the section's lines instead ("every non-`Blank` line is a
   `Verbatim` of that tune") would misread a verse whose first half, before a cut, holds only its tune. Then:
   - `tunesOf` returns one `WrittenTune` per number, in number order. A tune cut across two blocks (a `{comment: …}`, or
     a `{tempo: …}` with a colon, inside it is read as a directive and cuts the section) is still one tune, its lines
     joined in order.
   - `namesOf`: a run that is its section is named by the section's label (the environment's own, as
     `openDelegated` opens the section with it), else its first `T:`; a run inside a larger section by its first `T:`
     alone, since the parser does not keep a nested `{start_of_abc: label=…}` (`startLineMode(…, label = null, …)`) and
     the enclosing verse's label names the verse, not the tune. Carrying a nested run's own label is out of scope.
   - Update the KDocs of `tunesOf` and `WrittenTune` (the text runs from the tune's first line to its last).

4. **`ChordProPlays.playsOf`.** Drop the early `return@forEach`. For each section: call `sung(block)` as now
   (`!block.isContinuation`), except for a section that is its tune's own (step 3's `SectionType.Custom("abc")`), which
   keeps today's behaviour (its own tune only, no sung play) so that songs that were right play exactly as before; then
   walk `block.lines` in order as today,
   adding to the grid and tab branches a third: an `abc` `Verbatim` line whose `tune` is new (`seenTunes.add(it)`)
   plays `tunes[tune]` at its place, `SongPlay(PlayedTune(tune), sung = null, styleName = null, tempo = tempo ?:
   tune.tempo)`. Remove `tuneEnvironment` and the import of `abcText`.

5. **`TuneEnvironmentSpan`** stays the text-side walk; its KDoc's "numbered as `ChordProTunes.tunesOf` numbers the tunes"
   now holds. Fix `PlayableTune.environment`'s KDoc only if it repeats the section claim.

6. **Docs** (every one is past its word budget: reword the sentences named, adding no paragraph). `grid/CLAUDE.md`'s "A tune's own style" bullet: say that the parser numbers each `{start_of_abc}` run
   (`Verbatim.tune`) as `TuneEnvironmentSpan` does, and that a section holding a tune plays its sung play, grids, tabs,
   and tunes in line order. `libs/chordpro/CLAUDE.md`'s "`abc`, `ly`, and `svg` lines are `ChordProLine.Verbatim`"
   bullet: add that an `abc` run carries its tune's number.

Callers that need no change but must be re-run (their behaviour follows the numbers): `GridFinder.tuneNames`
(`namesOf`), `ChordProSungSections.tuneNamesOf`, `presentation/music`'s `SongBackingPlays.tuneTextsOf` and
`tuneStyles`, `BackingLoop` (`ChordProTunes.stylesOf(source.text)`), `BackingSession` (`tunes`, `withTuneStyle` in its
style writes, `pickForTune`), `presentation/song-view`'s `rememberPlayableTunes` (`ChordProTunes.tunesOf(ChordProParser.parse(text))`),
`SongStyleSheetHost.sectionLabelOf`, `VisualDrawnContents.tunesOf`, `BracketPairing.isInTune`, and
`presentation/feature-editor`'s `EditorStyleWrites`. A `{start_of_abc-piano}` left out by `ChordProConditionals.resolved`
is no tune of the resolved text, whose tunes are numbered without it; song details reads that one text for the page,
the performance, and the loop alike, so nothing numbers a tune two ways there.

## Tests

In the new `ChordProTuneRunsTest.kt` (the parser test file is past the size limit, so nothing is added to it beyond the
existing `Verbatim` expectations gaining `tune = …`):

- `` `an abc run inside a verse is numbered in file order with the standalone ones` ``: a verse holding two `abc` runs
  and an `ly` run, then a standalone `abc`: the parsed `Verbatim` lines carry 0, 0, 1, 1, null, 2, and `tunesOf` gives
  three texts, none holding the `ly` line.
- `` `the tunes and the text edits count the same tunes` ``: for a list of texts (standalone, nested, two nested runs,
  an empty `{start_of_abc}{end_of_abc}`, a run of blank lines only, a `#` line inside a tune, a tune cut by a
  `{comment: …}` and one by a `{tempo: …}`, both standalone and inside a verse, a `{chorus}` recall of a chorus holding a
  tune), `tunesOf(parse(text)).size == stylesOf(text).size`, and `environmentAt` of each tune's first
  line is its index.
- `` `a style picked for the tune after a section of two tunes is written into its own block` ``: `withTuneStyle(text,
  2, "Waltz")` writes into the `X:3` block, and `stylesOf` reads it back at index 2.
- `` `a tune's text runs from its first line to its last` ``: `{start_of_abc}⏎⏎X:1⏎K:C⏎C|⏎⏎{end_of_abc}` gives
  `"X:1\nK:C\nC|"`; a blank line between two lines of the tune is kept.
- `` `a nested tune is named by its title and a standalone one by its label first` ``.

In `ChordProTunePlaysTest.kt`:

- `` `a verse holding a tune is sung over its grid and plays its own grids, tabs, and tune in line order` ``: the probe's
  song above, with a grid after the tune: `[PlayedGrid sung, PlayedTune, PlayedGrid]` with the tune heard, the sung play
  first.
- `` `a section that is wholly a tune plays only its tune` ``: a standalone block holding an `{x_campfire_over}` line
  plays its tune and no sung play, as before.
- `` `a tune cut by a comment plays once` ``: `{start_of_abc}⏎X:1⏎{comment: Twice}⏎K:G⏎G4|⏎{end_of_abc}` then a second
  standalone tune, a tune handed in for 0 and 1: two plays, environments 0 and 1 (today the halves are two tunes and
  the second standalone tune is 2). The parser test
  `` `an abc block cut by a comment keeps its lines verbatim on both sides` `` gains `tune = 0` on both halves, which
  pins the number surviving `addBlock`.

The existing `ChordProTunePlaysTest`, `ChordProTuneStylesTest`, `ChordProSungOverTuneTest`, and
`presentation/music`'s `BackingStylesTest`, `SongStyleEditingTest`, `BackingSectionStylesTest`, and
`TuneNotesHeardTest` must pass unchanged; run `./gradlew :libs:chordpro:desktopTest :presentation:music:desktopTest
:presentation:song-view:desktopTest`.
