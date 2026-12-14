<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Name each drawn piece of an ABC tune as the backing names the tune, so a block of two tunes is lit, followed, and given its play chip

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProTunes.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongBackingPlays.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGridStyles.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songLayout/LineRuns.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songBacking/RememberTuneNotesHeard.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songBacking/RememberTuneHeard.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songBacking/SongStyleSheetHost.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/SongPlayOrder.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/SongSectionChildren.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/GridBacking.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/BackingPlace.kt` (KDoc),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/CLAUDE.md`, and tests:
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProTuneRunsTest.kt` (plan 03's),
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/songLayout/LineRunsTest.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/songView/SongPlayOrderTest.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/songView/TunePlacesTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongSungOverTuneTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/SongTuneBackingTest.kt`
**Challenged:** amended — the tune texts and pieces are read from the parse of the text `songBackingPlaysOf` is handed,
the one `rememberPlayableTunes` numbers the tunes by; `SongGridBacking.tuneTexts` and `RememberTuneHeard`'s inverted map
are named as changing with the type; the layout effect of the new run cut is bounded. A probe afterwards showed that
song details hands every reader of the tunes the same text, the player's (`rememberReaderText` in `SongPages.kt`), and
the editor the draft as written, so the page never numbers a tune apart from its backing: the challenge's reason for
that step was wrong, the step harmless, and its test is replaced.

**Land after plan 03** (`03-number-a-songs-abc-tunes-by-start-of-abc-run-as-the-text-edits-do.md`): this plan uses its
`ChordProLine.Verbatim.tune` number and its rule for a tune's text (its lines from the first to the last, joined with
`"\n"`). Drop this plan if plan 03 is dropped, and rethink it from the backing's side.

## Problem

Quoted at `e4c938da35` (none of these files changed since `0f0287092b`).

The backing hears one tune per `{start_of_abc}` block, its whole text, blank lines kept (`ChordProTunes.tunesOf` →
`WrittenTune.text`, performed by `rememberPlayableTunes`). The page draws a block as the runs `groupIntoRuns` makes of
its section's lines (`songLayout/LineRuns.kt`), and a `ChordProLine.Blank` has no foldable kind, so a blank line splits
the block into one drawn tune per piece:

```kotlin
if (first != null && (first.foldableKind() != line.foldableKind() || first.environmentLabel != line.environmentLabel)) {
```

Every place the page matches a drawn tune to the backing's keys it by the drawn piece's own text:

- `songView/TunePlaces.kt`: `places[tune.text.trim()] = TunePlaces(first = GridLinePlace(section, item), notes = notes)`
- `songView/SongPlayOrder.kt` (`tuneSectionsOf`): `(item as? SectionItem.RunSlot)?.tune?.text?.trim()?.let(tuneTexts::get)`
- `songBacking/RememberTuneNotesHeard.kt`: `val environment = plays.tuneTexts[tune.trim()]`
- `songView/GridBacking.kt` (`headedBackingPlace`): `if (wholeFoldableKind == FoldableKind.VERBATIM) { … tune?.text?.let(BackingPlace::Tune) … }`

while `SongBackingPlays.tuneTexts` holds the whole block's text (`tuneTextsOf`: `it.value.text.trim() to it.index`).

A probe (deleted since) parsed `{start_of_abc}⏎X:1⏎M:4/4⏎L:1/4⏎K:G⏎G A B c|⏎⏎X:2⏎M:4/4⏎L:1/4⏎K:D⏎D E F G|⏎{end_of_abc}`:
the drawn pieces were `["X:1⏎M:4/4⏎L:1/4⏎K:G⏎G A B c|", "X:2⏎M:4/4⏎L:1/4⏎K:D⏎D E F G|"]`, the backing's one text
the two joined by a blank line, and no drawn piece matched it. abc2svg (`AbcRendererImpl.perform`, probed in
`:libs:abc:implementation`) hears both tunes, one bar each, with note offsets 20–26 and 50–56 in the joined text, and
`playableTuneOf` plays them one after the other as one `PlayableTune`. So such a block **is played by the backing but
never lit, followed, or dimmed** (no `TunePlaces`, no `tuneSections`, no notes heard), and **has no play chip**: the
section holds a `Blank`, so `wholeFoldableKind` is null and `headedBackingPlace` never reaches its `VERBATIM` branch.
Even with a key, the notes would be wrong past the first piece: `TuneNote.offset` counts from the start of the whole
text, `NotationSystem.notes` from the start of the drawn piece.

Who meets it: a writer who puts several tunes, separated by a blank line as ABC separates tunes, in one block (a medley
pasted by hand). The ABC importer writes one tune per block (`AbcToChordPro.abcBlock`), and a blank line inside one
tune (after its header) is the tune's end in ABC: abc2svg hears no tune in `X:1⏎M:4/4⏎L:1/4⏎K:G⏎⏎G A B c|` ("abc2svg
heard no tune", probed), so that form plays nothing and lights nothing, consistently, and is not part of this plan.

After plan 03, a section holding two `abc` runs written back to back (`{end_of_abc}` then `{start_of_abc}`, no blank
line) is two tunes to the backing, but `groupIntoRuns` keeps them one drawn run (same kind, both labels null), and an
`ly` run next to an `abc` run is one drawn run too, which `abcTune()` then refuses as a tune.

## Fix

Keep naming drawn tunes by text, but let the backing's map know every piece the page draws and where it starts in
its tune. The map's numbers must be `rememberPlayableTunes`' (`ChordProTunes.tunesOf(ChordProParser.parse(text))` over
the text it is handed), which `PlayableTune.environment`, every `SongHeardBar.environment` of a tune, and
`SongBackingPlays.tunes` carry. Song details hands that text, the page's song, and the loop the one text its player
reads (`rememberReaderText`), and the editor the draft as written, so one numbering holds in each; reading the map from
the parse of that same `text` keeps it so whatever `song` a caller passes.

1. **`:libs:chordpro`, `ChordProTunes`.** Add `public data class TunePiece(val text: String, val at: Int)` and
   `public fun piecesOf(song: ChordProSong): List<List<TunePiece>>`, by tune number as `tunesOf`: each tune's lines cut
   where the page cuts them (at a blank line, and where they cross from one section block into the next, as a
   `{tempo: …}` with a colon inside a tune cuts its section), each piece's text its lines joined with `"\n"` and `at`
   the offset of its first line in the tune's `WrittenTune.text`. Built on plan 03's private walk, so `tunesOf` and `piecesOf` cannot
   disagree. A tune of one piece has one piece at 0.

2. **`:presentation:music`, `SongBackingPlays`.** Change `tuneTexts: Map<String, Int>` to
   `tuneTexts: Map<String, SongBackingPlays.TuneText>`, a new `@Immutable data class TuneText(val environment: Int, val
   at: Int)`, keyed by text trimmed: each heard tune's whole text at 0 (what the Visual pane's `VisualTune` and a
   `BackingPlace.Tune` built from it name), then each of its pieces, the first written first where two texts are alike
   (as now). Add `tunePieces: Map<Int, List<TunePiece>>` for the heard tunes. Read both from the parse of `text`: in
   `songBackingPlaysOf`, only where `tunes` is not empty, `ChordProParser.parse(text)` (reusing `read` where it already
   is that parse, `tabs != null && hasTab`), never from `song`; it runs off the main thread already, with the song's
   model. `SongGridBacking.tuneTexts` (`SongGridStyles.kt`, copied from `plays.tuneTexts`) takes the new type, and
   `SongGridStyles.tuneWritten(text)` returns `tuneTexts[text.trim()]?.environment`; `textOfTune` has no caller (grep it
   again) and goes.

3. **`:presentation:song-view`.**
   - `RememberTuneNotesHeard`: look up the drawn text's `TuneText`; return `tuneNotesHeardAt(...)` offsets minus `at`,
     kept only where they fall inside the drawn text (`0 until tune.length`), so the second piece lights its own notes.
   - `RememberTuneHeard`: for the bar heard, pick the piece of `plays.tunePieces[environment]` holding the bar's first
     note (the last piece starting at or before its offset; the first piece for a bar of rests) and emit
     `BackingHeardLine.Tune(tune = piece.text, notes = offsets minus piece.at)`, so `SongRows.pieceOfTuneNotes` finds
     the piece's `TunePlaces`. This replaces its `texts` map (`plays.tuneTexts` inverted, environment to text), which
     with pieces in `tuneTexts` would name a tune by whichever entry came last. `tunePlacesOf` stays as it is: it
     already keys each drawn piece by its own text.
   - `SongPlayOrder.tuneSectionsOf` and `SongSectionChildren`: the map's value is a `TuneText`; take its
     `environment`.
   - `GridBacking.headedBackingPlace`: take the `VERBATIM` branch also for a section whose lines other than `Blank` are
     all `Verbatim` (a local check; leave `wholeFoldableKind` alone, which folding reads), naming the first piece's
     text, which `tuneWritten` now finds.
   - `SongStyleSheetHost.sectionLabelOf`'s `BackingPlace.Tune` branch: find the environment through
     `ChordProTunes.piecesOf` as well as `tunesOf`, so a piece's text names its tune.
   - `songLayout/LineRuns.kt`, `groupIntoRuns`: also start a new run where two `Verbatim` lines differ in `environment`
     or in `tune` (plan 03), so two tunes written back to back are drawn as two, and an `ly` run beside an `abc` one
     is no longer drawn as one text. Say so in its KDoc. The cut changes the drawing only of a section holding two
     `Verbatim` runs with no blank line between them: hand-built `Verbatim` lines carry `tune = null` and keep their runs
     (the existing `LineRunsTest` and `PrintLayoutTest` pass unchanged), and a section of one tune, or of tunes a blank
     line already parts, is drawn exactly as before.

4. **Docs** (both past their word budgets: reword, adding no sentence). `ui/backing/CLAUDE.md`'s ABC bullet ("named by its text, `SongGridBacking.tuneWritten`"): a tune is named
   by its whole text or by the text of any piece the page draws it as, offsets moved by the piece's start.
   `songView/CLAUDE.md`'s "An ABC tune's notes heard are lit" bullet: the same, in one clause.

The Visual pane (`VisualDrawnContents.tunesOf`) names a tune by its whole text and keeps working through the whole-text
entry. A tune cut across two section blocks is drawn as two pieces, which `piecesOf` gives as two, so it is covered.

## Tests

- `ChordProTuneRunsTest`: `` `a tune separated by blank lines is cut into the pieces the page draws, each at its start in the tune` ``
  (the probe's block: two pieces, the second at `"X:1⏎M:4/4⏎L:1/4⏎K:G⏎G A B c|⏎⏎".length`).
- `LineRunsTest`: `` `two abc runs written back to back are two runs` `` and `` `an ly run beside an abc run is a run of its own` ``.
- `SongPlayOrderTest` (update its `tuneTexts = mapOf(tune.text.trim() to 0)` to the new type):
  `` `the second tune of a block of two is followed in the section that draws it` ``.
- `TunePlacesTest` is unchanged; add to the music module's `SongSungOverTuneTest`:
  `` `a block of two tunes is found by its whole text and by each piece, the second at its offset` ``, and
  `` `a tune after one left out for this player is the first tune of the text its backing is handed` ``: a
  `{start_of_abc-piano}` tune then a plain one, read with `ChordProConditionals.resolved(text, listOf("guitar"))`,
  `songBackingPlaysOf` handed the song parsed from that text, that text, no tabs, and tune 0: the plain tune's text
  names environment 0 and is the one played.
- The notes lit and the play chip are composition: cover them with one UI test in `tools/screenshots`
  (`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/SongTuneBackingTest.kt`,
  which already plays a song's tune; `tools/screenshots/CLAUDE.md` says how a song is planted and the backing driven): `` `a block of two ABC tunes has a play chip and lights the second tune's notes as it plays` ``.

Run `./gradlew :libs:chordpro:desktopTest :presentation:music:desktopTest :presentation:song-view:desktopTest` and the
new UI test with `./gradlew :tools:screenshots:test --tests '<its class>'`.
