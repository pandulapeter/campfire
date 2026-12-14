<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Draw a Visual pane line's field from its own text and the line its edit wrote, so the keyboard never sees it change unasked

**Kind:** bug  ·  **Severity:** high  ·  **Platforms:** Android (any touch keyboard that writes by offsets; iOS and the web
may do the same, unverified)
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/LyricLineFieldWords.kt`
(`PaddedWords`, moved to `songView/PaddedWords.kt` and made `internal` for its test),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/LyricLineField.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/SongLineWithChords.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/RememberLyricLineField.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/VisualLyricLine.kt`,
new `presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/songView/PaddedWordsTest.kt`,
and the "Typing into a line" section of `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/CLAUDE.md`.
Lane V, after lane P (shares `ui/visual/CLAUDE.md` with plan 02, which lands first: add the bullet over its text);
shares `VisualLyricLine.kt` and `RememberLyricLineField.kt` with plan 12, which runs after it.
**Challenged:** amended — cause confirmed in Compose foundation 1.13's sources (below); the transformation is now keyed
on the field and reads the notation as state (a field remembered per session would otherwise pad from a stale line or
notation), the one remaining unnotified re-pad (a chord moved while typed into) is named, and the test's reach is stated.

## Problem

On Android with Gboard, after one Backspace in a line on the Visual pane, picking a suggestion writes it a few
characters to the left of the word it was for (three runs on the emulator):

| Typed (as shown) | After picking "the Starz" |
|---|---|
| `For [G]all of the [D7]cities so [G]bright ab teh starz` | `…bright abhe Starz rz` |
| `How [G]often at [G7]night when the [C]heavens are [Cm]bright teh starz` | `…bright tStarz arz` |
| `If their [G]glory ex[D7]ceeds that of [G]ours the Starz tonig the starz` | `…tonig theStarz z` |

The Text pane, given the same keys, is right. It garbles a user's lyrics silently.

**Cause: the line field's drawn text changes after an edit without the input method being told.** The field
(`LyricLineFieldWords`) draws the words padded under their chords through an `OutputTransformation`, `PaddedWords`,
which inserts characters: the padding and a `BREAK_OPPORTUNITY` (`​`, `songLayout/LyricsPadding.kt`) after every
chord's piece that ends at a word, but the last. What the input method is shown and what its offsets are read in is that
drawn ("visual") text: Compose's `TransformedTextFieldState.collectImeNotifications` hands the input method
`newValue = visualText`, and maps every offset it sends back through the same transformation.

`PaddedWords` reads the line from composition:

```kotlin
val words by rememberUpdatedState(line.text)
val padded by rememberUpdatedState(paddedText)
...
// A field one change ahead of the line it was handed draws its words unpadded until the line follows.
if (asCharSequence().toString() != words) return
```

Checked in `androidx.compose.foundation:foundation-android:1.13.0`'s sources: `AndroidTextInputSession`'s
`platformSpecificTextInputSession` gives `EditorInfo` `state.visualText` and its selection, its `TextInputSession.text`
(what `StatelessInputConnection`'s `getTextBeforeCursor` and friends read) is `state.visualText`, and every offset the
input method sends (`setComposingRegion`, `setSelection`, `deleteSurroundingText` in `ImeEditCommand.android.kt`) goes
through `TransformedTextFieldState.mapFromTransformed`, the current padded mapping. `visualText` is a `derivedStateOf`
over `textFieldState.value` and whatever the transformation reads, so a recomposition writing `words` / `padded` changes
it, but `updateSelection` is sent only from `collectImeNotifications`, i.e. from the field's own edits. The direction
fits too: the input method counting in unpadded text while Compose maps through the padding lands a range `k` to the
left (the reverse error, Compose mapping through a stale unpadded transformation, would land it `k` to the right).

So right after a keystroke, while Compose notifies the input method (inside the edit, before any recomposition),
`words` still holds the line before the keystroke: the field is "one change ahead" and the input method is told the
unpadded text, with its selection and composition counted in it. One frame later the recomposition updates `words` and
`padded`, the field draws the padded text again, and nothing tells the input method: a `TextFieldState` notifies only
on its own edits. From then on the input method's offsets are `k` characters short, `k` being the characters the
padding inserts before them.

A keyboard that writes through its composing region (`setComposingText`, `commitText`) never feels it, since Compose
keeps that region itself; that is why typing and picks without a Backspace were right. After the Backspace, Gboard held
no composition any more (the tester saw `mComposingText=null` and the strip turn to icons; presumably Gboard read the
padded text before the cursor, found it unlike its own, and let the word go), so a pick is written by absolute offsets:
the stretch that differs is made the composing region (`setComposingRegion`) by Gboard's count, then replaced with the
suggestion and a space. Read `k` characters on, the stretch lands `k` characters to the left. Counted on the lines
above (no chord there is wider than its piece, so only break characters are inserted):

- `[G]all of the ` and `[D7]cities so ` end at words, so `k = 2`. Gboard replaces `eh starz` with `he Starz `; shifted
  two left that stretch is ` teh sta`: `…bright ab` + `he Starz ` + `rz` = `…bright abhe Starz rz`. As observed.
- `[G]glory ex` ends inside a word, `[D7]ceeds that of ` at one, so `k = 1`. Gboard replaces `starz` with `Starz `;
  shifted one left that is ` star`: `…tonig the` + `Starz ` + `z` = `…tonig theStarz z`. As observed.
- `[G]often at `, `[G7]night when the `, and `[C]heavens are ` end at words, so `k = 3`. Shifted three left, `starz` is
  `eh st`: `…bright t` + `Starz ` + `arz` = `…bright tStarz arz`. As observed, given that Gboard replaced `starz`
  alone here (its own text evidently already read `the`); which stretch it replaced is read from the result, not seen.

Ruled out by tracing: `VisualLineFieldState.follow` never replaces the field on these keys (each `written` a
composition reads is the draft right then, which `change` wrote synchronously, so it is `lyrics` or in `unread`; a
stale effect is cancelled by the next composition's key), `change` rewrites the buffer only for a filtered character or
a moved `WORDS_START`, and `typedEditOf` applied to `lyrics` always gives back the field's words. The state class keeps
the field's text and selection right throughout; the divergence is only between the field and the input method.

## Fix

Make the field's drawing a function of what the edit itself wrote, never of what a later recomposition hands it:

1. `SongLineWithChords`: build the padding once as a remembered function, `padOf: (ChordProLine.Lyrics) ->
   ChordProLine.Lyrics` (keyed by `textMeasurements`, `density`, `paragraphDirection`, the body of today's
   `paddedLine` remember: `chordLayouts` measured from the line it is given, `padLyricsToFitChords`), and compute
   `paddedLine` with it. `SongTextMeasurements` caches its chord and fragment measurements, so calling it outside
   composition (from the output transformation, on the main thread) costs a lookup per piece.
2. `LyricLineField` gains `line: () -> ChordProLine.Lyrics`: the line the field's words are, as state the field's own
   input transformation writes. `VisualLyricLine` passes `{ shownIn(state.lyrics, notation) }` (memoize on
   `state.lyrics`, so a recomposition does not re-map every chord name), the notation read through
   `rememberUpdatedState`, since `rememberLyricLineField` remembers its `LyricLineField` per `state` and a captured
   notation would go stale; `VisualLineFieldState.change` and `follow` already set `lyrics` before the buffer is
   committed (`change` inside the input transformation), so the line is current when the input method is notified.
3. `PaddedWords` (moved to its own file, `internal`) takes `line: () -> ChordProLine.Lyrics`, `padOf`, and the
   `background` for `formattedText`, and in `transformOutput` pads `line()` itself: after dropping the `wordsStart`
   characters, if the buffer's words equal `line().text`, insert what `padOf(line())` inserts and add its formatting
   spans (`formattedText(padded.text, padded.formatting, background)`); otherwise (only the `oldValue` Compose maps for
   the notification, whose words are the edit's previous ones) leave them unpadded as now. Keep it one instance for the
   field's lifetime: `remember(field)`, not today's `remember(field.wordsStart)` (a constant, so the transformation
   would outlive the field and read the previous session's `line`; a new `field` brings a new `TextFieldState`, whose
   input session restarts anyway); `padOf` and `background` read through `rememberUpdatedState`. The comment on
   `LyricLineFieldWords` says why a new transformation would restart the input session. Reading state there is safe:
   Compose re-runs the transformation only when a state it read changes (no per-frame work), and
   `SongTextMeasurements`' caches are plain `HashMap`s, so measuring inside it writes no snapshot state (no loop). Memoize the last
   `(line, padded)` pair inside it, since Compose runs the transformation for both values of every notification.
4. Drop the `words` / `paddedText` parameters `LyricLineFieldWords` no longer needs, and rewrite its KDoc and
   `PaddedWords`' to say the rule: the drawing follows the field's own text and the line its edit wrote, so a touch
   keyboard is never left counting in a text that changed without an edit. Add one bullet to `ui/visual/CLAUDE.md`'s
   "Typing into a line": **A field's drawing changes only with its edits**: the words are padded from the line its own
   edit wrote, never from a recomposition, or a keyboard writing by offsets lands them where the padding moved them.

A measurement change while typing (the text size, the notation) still re-pads without an edit, and so does a chord
moved or renamed on the line while it is typed into (`follow`'s first branch takes the draft's chords with the words
unchanged); both are rare and not caused by typing, so they are left (say so in the KDoc): a programmatic no-op edit
would not help, since Compose maps its old and new values through the same, already re-padded transformation.

Not chosen: drawing the field unpadded while typed into (the chords would jump on every focus, against "the backdrop
moving nothing"); a no-op edit after each recomposition to re-notify (a programmatic edit commits the composition, the
very thing the 76th sweep fixed).

## Tests

`PaddedWordsTest` (`commonTest`), pure, driving the real `VisualLineFieldState` the way `VisualLineFieldStateTest`'s
`Field.type` does (copy its helper: `state.text.edit { edit(); state.change(this, typing) }`):

- Field over `For [G]all of the [D7]cities so [G]bright`, caret at the end; `PaddedWords(line = { state.lyrics },
  padOf = { it.padLyricsToFitChords(chordWidths = it.chords.map { 0f }, gap = 0f, paddingWidth = 1f, measureWidth = { 0f },
  paragraphDirection = null) }, …)`: zero widths insert no padding, only the two break characters, so it needs no
  measurer.
- Type ` abc`, then Backspace (`delete(selection.start - 1, selection.start)`), then ` teh`; after **each** step, with
  no other call in between (no recomposition exists in the test), the drawing of the field's text (apply
  `transformOutput` in a `TextFieldState(state.text.text.toString()).edit { }`) equals
  `"For all of the ​cities so ​bright" + typed so far`, and the field's selection maps to the drawing's end.
  Under today's code, whose transformation reads a line handed by composition, the drawing after each step is the
  unpadded words: the divergence.
- What this pins is the invariant (the drawing is padded from the line the field's own `change` wrote, with no
  recomposition between), not the input method's side, which no desktop test can show; an implementation that pads from
  a line handed by composition fails it, as today's would if given the composition's line.
- The previous value: the transformation applied to the text before the last step (words no longer `state.lyrics`)
  gives the words unpadded, so no stale padding is drawn from the wrong line.

Run `./gradlew :presentation:song-view:desktopTest --tests '*PaddedWords*' --tests '*VisualLineFieldState*'`, and
`:tools:screenshots:test --tests '*EditorVisual*'` since every Visual typing test goes through the field.

Hand check (only a device shows the keyboard's side, and a mistake garbles lyrics): on an Android emulator with Gboard,
tap the end of `For [G]all of the [D7]cities so [G]bright` on Visual, type ` abc`, Backspace, type ` teh starz`, pick
"the Starz": the line reads `… ab the Starz`.
