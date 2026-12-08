# Read the Backing draft once per text, instead of parsing it again for every reader

**Kind:** performance  ·  **Severity:** medium  ·  **Platforms:** all (worst on wasm and low-end Android)
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftText.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraft.kt`,
a new `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftReading.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md` ("The draft"),
`documentation/plans/backing-track.md` (step 8, one sentence),
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftTextTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftTest.kt`,
`…/backing/BackingScreen.kt`, `…/backing/BackingEdits.kt`, `…/backing/BackingChordLaneHost.kt`, `…/backing/ChordLane.kt`,
`…/backing/BackingPreviews.kt` (only if `groovePreviewOf` is given the reading), `presentation/feature-backing/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/ChordLaneTest.kt`

(`…/backing/` is `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/`.)

**Challenged:** amended — (1) every write leaves its reading, not only `update`'s: `undo`, `redo`, and a text whose
key `withKeyNamed` had just written were parsed in composition; (2) `chordLaneOf(text)` stays as an overload, so plans
02, 03, and 25 (which edit `ChordLane.kt` and `ChordLaneTest` in other lanes) meet no changed signature; (3) the note on
the unbuilt Text mode goes into `documentation/plans/backing-track.md`'s step 8, not into a `CLAUDE.md`; (4) the
`remember` keys and what the cache may be asked from composition are spelled out.

One lane with plans 22 and 23, before them: all three change the parameters of `BackingScreen`'s parts,
`BackingChartPart`, and `BackingChordLaneHost`.

Related, not duplicated here: plan 10 (`ChordProGridSections.sectionsOf` in one walk, `:libs:chordpro`) and plan 04
(the player's arrangement memoized). This plan only stops the screen and the edit path from parsing one text several
times.

## Problem

Every reader of the draft parses the whole text itself, on the main thread. Traced at the reviewed commit:

**In composition, on every new draft text** (`BackingScreen.kt`):

```kotlin
val style = remember(draft) { BackingDraftText.styleOf(draft) }
val bpm = remember(draft) { BackingDraftText.tempoOf(draft) }
val timeSignature = remember(draft) { BackingDraftText.timeSignatureOf(draft) }
val key = remember(draft) { BackingDraftText.keyOf(draft) }
```

and in `BackingDraftText.kt`:

```kotlin
fun keyOf(text: String): String? = namedKeyOf(text) ?: keyOfGrid(text)
private fun namedKeyOf(text: String) = ChordProParser.parse(text).metadata.key?.trim()?.takeIf { it.isNotEmpty() }
private fun keyOfGrid(text: String): String? = inferredKeyOf(ChordProParser.parse(text))
fun tempoOf(text: String) = MetronomePattern.coerceBpm(gridOf(text)?.tempo?.let(ChordProTempo::parse) ?: MetronomePattern.DEFAULT_BPM)
fun timeSignatureOf(text: String) = gridOf(text)?.time?.let(TimeSignature::parse) ?: TimeSignature.COMMON_TIME
fun styleOf(text: String): BackingStyle? = ChordProBacking.styleNameOf(ChordProParser.parse(text).metadata)?.let { ChordProBacking.styleIn(text, it) }
private fun gridOf(text: String) = ChordProGrids.gridsOf(ChordProParser.parse(text)).firstOrNull()
```

That is 4 parses (5 where no `{key}` is named: `keyOf` parses twice), plus `styleIn`'s own line scan. Then
`BackingChordLaneHost.kt`'s `val lane = remember(draft) { chordLaneOf(draft) }`, where `ChordLane.kt`'s

```kotlin
internal fun chordLaneOf(text: String): ChordLane? {
    val sections = ChordProGridSections.sectionsOf(text).filter { it.bars.isNotEmpty() }.takeIf { it.isNotEmpty() } ?: return null
    val heard = ChordProGrids.gridsOf(ChordProParser.parse(text)).flatMap { grid -> grid.bars.map { HeardBar(grid.environment, it.line, it.bar) } }
    return ChordLane(sections = sections, heard = heard)
}
```

is one more parse plus `sectionsOf`'s walks (plan 10). A part on Preview adds `groovePreviewOf`'s `styleOf` (one more).
`remember(style) { stepGridOf(style) }` only reruns when the style changed (`BackingStyle` is compared by equality), so
the grid is rebuilt for a groove edit, not for a tempo or chart edit.

**In the edit path, before the screen recomposes** (also the main thread, `BackingDraft.update` says so):

- a groove edit, `BackingEdits.changeStyle`: `BackingDraftText.styleOf(current)`, 1 parse;
- a chart edit, `BackingChordLaneHost`'s `change`: `chordLaneOf(current)?.edit(current)`, 1 parse plus `sectionsOf`;
- every edit, `BackingDraft.update`: `BackingDraftText.withKeyNamed(change(current))`, which runs `namedKeyOf` (1
  parse) and, where none is named, `keyOfGrid` (a 2nd).

So one drum tap is 2–3 parses before the write and 5–6 after it: **7–9 full parses** of the draft, plus a new step grid;
a tempo keystroke (`withTempo`, no parse of its own) is 1–2 plus 5–6. On a 120-bar chart each parse is the whole text.
The planned Text mode (`documentation/plans/backing-track.md`, step 8: the whole draft typed into, heard from the next
beat) and step 9 (whole songs as drafts) make this per keystroke on far longer texts.

## Fix

**One reading per text, shared by the screen and the edit path.**

1. **`BackingDraftReading`** (new file in `presentation/music`'s `ui/backing`, beside `BackingDraftText`): a class
   built from one text, parsing it once (`val song = ChordProParser.parse(text)`) and deriving the rest from that song,
   each lazily so a reader pays only for what it reads:
   `style` (`ChordProBacking.styleNameOf(song.metadata)?.let { ChordProBacking.styleIn(text, it) }`), `tempo`,
   `timeSignature` (from `ChordProGrids.gridsOf(song).firstOrNull()`, computed once and shared), `namedKey`, and `key`
   (`namedKey ?: inferredKeyOf(song)`), with the exact semantics of today's `BackingDraftText` readers.
2. **`BackingDraftText`'s readers delegate to it** (`styleOf(text) = BackingDraftReading(text).style`, and so on), so
   every other caller and every existing test keeps working unchanged; `withKeyNamed` builds one reading and asks it
   `namedKey`, then `key`, instead of parsing twice.
3. **`BackingDraft` keeps the reading of its last text**: a `fun readingOf(text: String): BackingDraftReading` that
   returns the reading it already holds when `text` is the text it holds (a string `==`, far cheaper than a parse) and
   builds and keeps a new one otherwise. `update` uses it for `withKeyNamed` (a
   `withKeyNamed(reading)` overload reading `namedKey`, then `key`), and **`write` ends with `readingOf(text)`**, which
   both `update` and `move` (undo, redo) go through: so every text the draft writes has its reading before the screen
   asks, the one whose `{key}` `withKeyNamed` just wrote included (that text differs from the one read for it: a second
   parse, once in a draft's life). Main thread only, like `update` (its KDoc says so); no lock.
4. **The screen asks the draft for it**: in `BackingScreen.kt`,
   `val reading = remember(draft) { controller.backingDraft.readingOf(draft) }`, and `style`, `bpm`, `timeSignature`,
   and `key` read `reading.style` etc. with no `remember` of their own (`remember(style) { stepGridOf(style) }` stays,
   keyed by the style's equality, so a tempo or chart edit still builds no grid). After any write this is a lookup; it
   parses only for a text the draft did not write (the stored draft's first composition, a preference changed
   elsewhere). `readingOf` is the one thing composition may call on the draft: a memo of a pure function keeping the
   last text's alone, so calling it twice or from an abandoned composition changes no answer. The lazy values read
   there (`style`, the first grid) are worked out once per text, wherever they are first read.
   `BackingEdits.changeStyle` reads `draft.readingOf(current).style`.
5. **`chordLaneOf` takes the reading**: `chordLaneOf(reading: BackingDraftReading)` uses `reading.song` for `gridsOf` and
   `reading.text` for `sectionsOf` (plan 10 makes that one walk). `BackingChordLaneHost` gets the reading as a parameter
   (from `BackingChartPart`, which gets it from `BackingScreen`) in place of re-deriving, and its `change` uses
   `readingOf(current)` through `BackingEdits` exposing `fun readingOf(text) = draft.readingOf(text)`, handed down
   beside `onDraftChanged`. The host's `val lane = remember(reading) { chordLaneOf(reading) }` is keyed by the reading's
   identity (one per text, as the `draft` string was), and `litBar` / `litPass` stay keyed by `(lane, loop)`. **Keep
   `chordLaneOf(text: String)`** (`= chordLaneOf(BackingDraftReading(text))`): `ChordLaneTest` and the plans editing
   it are untouched.

After this a drum tap parses once: the new text, inside `update` (the reading of `current` was built when it was drawn);
the screen reuses it. A chart edit the same.

Keep the API change to these: one new class, one `BackingDraft` function, and `chordLaneOf`'s parameter. Do not move
the readers into `:libs:chordpro`, and do not cache by anything but the last text (an LRU would hold old drafts'
parses for nothing: undo writes the older text again, which is one parse).

**The Text mode** (step 8, not built): add one sentence to `documentation/plans/backing-track.md`'s step 8, where the
Text mode is described, and nothing to a `CLAUDE.md` (whose "The draft" section gets only what is built: one reading
per text, kept for the last text the draft wrote): "Typing never waits on a reading of the draft
(`BackingDraftReading`, one parse per text): the screen and the player read the text the field last held still on,
and the reading moves off the main thread only if one parse of a long draft is measured to drop frames."

## Tests

In `presentation/music`'s `commonTest`:

- `BackingDraftTextTest`: a reading answers what the old readers answered, for the starting draft, a draft naming no
  key (inferred), one with no grid (`tempo` 120, 4/4, null style), and one playing a built-in by id (null style); and
  `withKeyNamed` names the inferred key once, unchanged where one is named (the existing tests may already pin this:
  keep them passing).
- `BackingDraftTest`: `readingOf(text)` returns the same instance for the text `update` just wrote (`assertSame`), for
  the text an `undo` and a `redo` put back, and for the text of a draft naming no key once its first edit named it; a
  new one for another text.

In `:presentation:feature-backing`'s `ChordLaneTest`: the existing lane tests pass through the new `chordLaneOf`.

No parse counter is added to production code; the `assertSame` test pins the reuse.
