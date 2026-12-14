<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Write a picture the Visual pane asked for at the line it was asked for, found again by its text when the lines moved

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/state/editor/EditorImagePlace.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/ImageLines.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/ImageLinesTest.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/backing/EditorBacking.kt`
(`fieldPlaceOf`), `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/CLAUDE.md`
(the `{image}` bullet), and the tests that build `EditorImagePlace.After`/`Replacing` (`EditorSessionTest`,
`SavedDialogRestorerTest`) only if they stop compiling. Lane: shares `presentation/song-view` with plan 03, runs first.
**Challenged:** sound

## Problem

The Visual pane names where a picture goes by a line number, taken when the picture is asked for:

- `ui/workbench/VisualPictureSheetHost.kt`: `val place = EditorImagePlace.Replacing(opened)`, handed to Replace (pick
  or link) and to Download of a missing picture.
- `ui/visual/AddMenu.kt`: `pick.onPick(source, EditorImagePlace.After(pictureAfter))` and
  `pick.onLink(EditorImagePlace.After(pictureAfter))`.
- `EditorBacking.fieldPlaceOf` converts the draft's line to the field's once, at that moment.

The picture arrives later (`EditorImages.insertImages` downloads or fits it in `scope`), and `EditOnRequest` then runs
`textFieldState.insertImageLines(insertion.names, insertion.place)` (`chordProToolbar/ImageLines.kt`):

```kotlin
is EditorImagePlace.After -> imageLinesAfter(text, place.line, names).let { insert(it.offset, it.text) }
is EditorImagePlace.Replacing -> names.firstOrNull()?.let { imageLineReplacement(text, place.line, it) }?.let { replace(it.first, it.last, it.line) }
```

Nothing checks that the line still is the one asked about. Download and Replace close the sheet, and the editor stays
editable while the picture is fetched, so with `{image: https://x/a.png}` on line 10 and `{image: b.jpg}` on line 11,
Download on the first and a line above deleted meanwhile, the download lands with `Replacing(10)` and rewrites
`{image: b.jpg}`: `b.jpg` is no longer named (and is pruned with the draft's pictures) while the link line still points
to the web. `After(n)` likewise lands after whatever line `n` now is, possibly inside an `abc` or tab block. The caret
form (`EditorImagePlace.Caret`) reads the selection on arrival and is fine.

Download (a network request) is never modal. A pick is modal while its dialog is up on every platform (desktop's
`FilePicker.desktop.kt` shows a modal `java.awt.FileDialog`; Android's and iOS's pickers cover the app), but the
fitting after it (`PictureFitter`: shrinking or converting a large photo) runs in the background, so the pick form is
narrower but possible too. The fix covers both, since both end in `insertImageLines`.

## Fix

1. `EditorImagePlace`: carry what the line held, with defaults so a value saved before (`SavedDialog.PictureLink`
   saves the place across process death; a saved value decodes with the defaults) keeps today's behaviour:

   ```kotlin
   /** After the line [line], which read [anchor] (null: written at [line] whatever it holds now). */
   data class After(val line: Int, val anchor: String? = null) : EditorImagePlace
   /** In place of the picture [src] the line [line] draws (null: whatever picture that line draws now). */
   data class Replacing(val line: Int, val src: String? = null) : EditorImagePlace
   ```

   Update the interface's KDoc ("A line is the field's, counted as it was when the picture was asked for" becomes: found
   again by what it held, see `insertImageLines`).
2. `EditorBacking.fieldPlaceOf`: after converting the line, fill in what the field's line holds now, from
   `editorField.textFieldState.text` (also where `session.draft.current` is null): `After(line, anchor = that line's
   text)` (none for `Int.MAX_VALUE`, the text's end), `Replacing(line, src = ChordProImages.attributesOn(that line)
   ?.get("src"))`. That is the one place that knows the field's text the line numbers refer to; the Visual pane's
   callers stay as they are.
3. `ImageLines.kt`: add a pure `internal fun lineOfPlace(text: String, line: Int, matches: (String) -> Boolean): Int?`:
   the stored line if its text matches, else the nearest matching line (ties going down, the way a line deleted above
   moves it), else null. Then in `insertImageLines`:
   - `After` with an `anchor`: the line whose text equals the anchor; none found, the text's end
     (`imageLinesAfter(text, Int.MAX_VALUE, names)`'s offset, i.e. `text.length`): the picture is new content the user
     asked for, so it is written rather than dropped, where it is easy to see. No anchor: as today.
   - `Replacing` with a `src`: the line whose `ChordProImages.attributesOn(it)?.get("src") == src`; none found (the
     line was removed, or its address retyped), nothing is written: the user took out the picture this replaced. No
     `src`: as today. No new message (none of `Message`'s fits, and the user's own edit explains it); the kept draft
     picture, named by nothing, is let go of by the existing pruning.
4. `visual/CLAUDE.md`, the `{image}` bullet ("written at a draft line the editor maps onto its field's"): add "and
   found again by what that line held when it arrives (the picture replaced, the line added after), since the field
   can be edited meanwhile; a replaced picture gone by then is not written".

## Tests

In `ImageLinesTest` (pure functions over `String`; `insertImageLines` itself needs a `TextFieldState`, which the
existing tests of this file avoid, so test the line resolution and the two writers through it):

- A `Replacing(10, src = "https://x/a.png")` resolved over a text whose line above was deleted (the link now on line 9,
  `{image: b.jpg}` on line 10) resolves to line 9, and the replacement written there keeps `b.jpg`'s line untouched.
- A `Replacing` whose `src` no line names resolves to null (nothing written).
- An `After(n, anchor)` whose anchor moved two lines down resolves to the moved line; one whose anchor is gone falls to
  the text's end.
- With two lines naming the same `src`, the stored line wins when it still matches.
- A place without `src` or `anchor` behaves as today (an existing test, or one for each).

If `insertImageLines` is easier to test whole with a `TextFieldState` in `commonTest` (Compose Foundation's
`TextFieldState` runs on the desktop target), test it there instead of exposing the resolver. Run
`./gradlew :presentation:song-view:desktopTest :presentation:feature-editor:desktopTest :presentation:state:desktopTest`.
