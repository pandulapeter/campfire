<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Work out the Shortcuts row's caret context once typing rests, not on every key typed

**Kind:** performance · **Severity:** low · **Platforms:** web (main-thread `Dispatchers.Default`); all, less
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/RememberCaretContext.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/CLAUDE.md`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/CaretContextRestTest.kt` (new)
**Challenged:** amended — the first test contradicted the third (the first place is worked out at once, so three texts
from nothing make two calls, not one): it now settles a first place before the three texts and expects two calls.

**Drop this plan if** the measurement in step 0 shows the chord context of the 2,000-line song costing under 8 ms per
call on wasmJs (headless Chrome): then a keystroke inside a chord costs less than half a frame there and nothing is
worth changing.

## Problem

The song editor's and the Backing Text view's second Shortcuts row follows the caret (`rememberCaretContext` in
`RememberCaretContext.kt`):

```kotlin
snapshotFlow { textFieldState.text to textFieldState.selection.max }.collectLatest { (text, caret) ->
    value = withContext(Dispatchers.Default) { editorCaretContextOf(text.toString(), caret, isBackingShown, notation) }
}
```

`collectLatest` cancels a computation only at a suspension point, and `editorCaretContextOf` has none, so every key typed
runs it to the end; on the web `Dispatchers.Default` is the page's one thread. With the caret in a chord bracket (typing
a chord), `chordSuggestionsOf` (`EditorCaretContext.kt`) parses the whole song each time:
`ChordProSongBlocks.blocksOf(standard)`, `ChordProGridSections.sectionsOf(standard)`, `BackingDraftReading(standard).key`,
then `ChordSuggestions.atLyricPlace` (and, in another notation, `ChordProNotation.convertText` of the whole text first).

Measured on the desktop JVM (probe, deleted; a song of verses of chorded lines and grids, warmed up, 50 calls each):

| Song | Caret in a chord | German notation | Caret in a lyric (no chord) | Caret in a grid row |
|---|---|---|---|---|
| 60 lines | 1.2 ms | | | |
| 200 lines (7 k chars) | 1.8 ms | 2.9 ms | 0.06 ms | 0.05 ms |
| 2,000 lines (71 k chars) | 6.9 ms | 7.7 ms | 0.26 ms | 0.22 ms |
| 5,000 lines (179 k chars) | 12.8 ms | 16.1 ms | 0.53 ms | 0.52 ms |

At 2,000 lines: `blocksOf` 2.3 ms, `BackingDraftReading.key` 1.6 ms, `sectionsOf` 0.7 ms, the rest the suggestions. Only
the chord path is costly; `kindAt`'s whole-text scan is not. Wasm is typically two to four times slower than the JVM,
so typing a chord into a long song on the web would block the page for one or two frames per key (the 34th sweep's
yardstick: 5.5 ms for the web preview of a 50 k song).

## Fix

0. Measure first: a throwaway test in `presentation/song-view/src/commonTest` timing `editorCaretContextOf` with the
   caret in the last chord of a 200-line and a 2,000-line song (as the table above: verses of `[G]… [C]… [D]… [Em]…`
   lines, a grid after each), run with `./gradlew :presentation:song-view:wasmJsBrowserTest --tests '<the class>'`
   (fall back to `:app:web` in a browser if the filter is not honoured); delete it. Apply the gate above.
1. `RememberCaretContext.kt`: wait for typing to rest before the work, never for a caret move alone. Extract the flow
   logic into an internal, testable function in the same file:

   ```kotlin
   /**
    * The caret context of each (text, caret) of [places], worked out by [contextOf]: at once where only the caret moved,
    * and only once the text has held still for [restMillis] where it changed, so that a run of keys typed into a long
    * song is worked out once, for the last of them.
    */
   internal fun caretContextsOf(places: Flow<Pair<CharSequence, Int>>, restMillis: Long, contextOf: suspend (String, Int) -> EditorCaretContext): Flow<EditorCaretContext>
   ```

   implemented as `channelFlow` (or `flow`) over `places.collectLatest`, remembering the last text worked out: where the
   text differs from it, `delay(restMillis)` first (`collectLatest` cancels the wait on the next key); then
   `send(contextOf(text, caret))`. `rememberCaretContext` collects it into its `produceState`, with
   `contextOf = { text, caret -> withContext(Dispatchers.Default) { editorCaretContextOf(text, caret, isBackingShown, notation) } }`
   and `private const val CARET_CONTEXT_TYPING_REST_MILLIS = 120L` (under the editor's own typing rest, so the row has
   caught up by the time a player looks up from a word).
2. KDoc of `rememberCaretContext` (worked out once typing rests, a caret move at once, and why) and
   `ui/chordProToolbar/CLAUDE.md`'s "Worked out off the main thread (`rememberCaretContext`)" → "…, once typing rests
   (a caret moved at once): typing a chord into a long song would parse it per key".

No caching of the parsed song: while typing a chord the text changes with every key, so a cache keyed on the text would
never hit then; the rest is what saves the work.

## Tests

New `CaretContextRestTest` (`runTest`, virtual time, a `MutableSharedFlow` of places, a `contextOf` counting its calls
and answering `EditorCaretContext.Chord(listOf(text))`):
- a first place emitted and worked out (`runCurrent`), then three new texts emitted 30 ms apart, then 200 ms of rest:
  `contextOf` ran twice in all, once for the first place and once for the last text (without the first place settled
  beforehand the first text is worked out at once by the rule below, so "ran once" could not hold);
- a caret moved with the text unchanged: worked out at once (no `advanceTimeBy` needed beyond `runCurrent`);
- the first place (nothing worked out yet: the field just shown) is worked out at once, with no rest (say so in the
  KDoc; implement it by starting with no last text and treating that as "only the caret moved").

The existing UI tests that read the second row after typing (`tools/screenshots`: `EditorBackingSungTest`,
`EditorVisualChordPickerTest`, `BackingTextTest`, the editor tests that tap a row value after a caret move) wait with
`waitUntil` and must still pass: run `./gradlew :presentation:song-view:desktopTest` and
`:tools:screenshots:test --tests '*Editor*' --tests '*BackingTextTest*'`; compile `:app:web:compileKotlinWasmJs`.
