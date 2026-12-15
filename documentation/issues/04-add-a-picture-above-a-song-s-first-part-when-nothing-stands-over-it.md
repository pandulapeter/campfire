<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Write a picture added over the first part above it when the song starts with that part's first line

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/VisualSong.kt`
(`SongGap`), `presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/state/editor/EditorImagePlace.kt`
(KDoc), `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProToolbar/ImageLines.kt`
(`insertImageLines`), `presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/backing/EditorBacking.kt`
(`fieldPlaceOf`), and `presentation/song-view/src/commonTest/.../ui/chordProToolbar/ImageLinesTest.kt`.
**Challenged:** amended — traced the writer (the picture does land inside the part, so the plan stands); the writer is
`ImageLines.kt` in `:presentation:song-view`, not `EditorImageInsertion.kt`, and `EditorBacking.fieldPlaceOf` would turn
`-1` back into `0` (`fieldLineOf` coerces) and anchor it to line 0, so it must pass `-1` through.

## Problem

Reviewed at `5c7fcc1c71`. The gap over a part offers Add → Picture, written after a line:

```kotlin
pictureAfter = after?.let { pictureLineAfter(parts.parts[it].songBlock) } ?: (parts.parts[block].songBlock.leadLine - 1).coerceAtLeast(0),
```

For the first part of a file that starts with it on line 0 (no `{title}` or other header: `{start_of_verse}` as the
first line), `leadLine - 1` is `-1`, coerced to `0`. Traced: the song editor's Visual pane hands the place to
`EditorBacking.fieldPlaceOf`, which makes it `After(0, anchor = <line 0's text>)`, and `TextFieldState.insertImageLines`
(`ImageLines.kt`) finds line 0 again by that anchor and calls `imageLinesAfter(text, 0, names)`, which writes the
`{image}` line **below** line 0: after `{start_of_verse}`, inside the verse, rather than above it.

## Fix

Let `EditorImagePlace.After` with `line = -1` mean "above the text's first line" (its KDoc says so; `anchor` null),
and:

- `VisualSong.kt` (`SongGap`): pass `parts.parts[block].songBlock.leadLine - 1` uncoerced.
- `EditorBacking.fieldPlaceOf`: keep such a place as it is, before `lineOf` and `textOf` run:

  ```kotlin
  is EditorImagePlace.After -> if (place.line < 0) place else lineOf(place.line).let { line -> … }
  ```

  (`fieldLineOf` coerces to 0, and `textOf(-1)` would read line 0, both turning it back into today's place.) A draft
  whose first part starts on line 0 has no header, so its field has none either: `-1` names the same place in both.
- `insertImageLines`, in the `After` branch: where the line is below 0, insert `names` as directives joined by `\n`
  plus a trailing `\n` at offset 0 (`imageLinesInsertion(text, 0, names)` already does exactly that for a non-empty
  text, and appends for an empty one), else as today.

`After` is `@Serializable` and may be saved with a restored dialog (`SavedDialog.PictureLink`); `-1` is never written
today, so no stored value changes meaning. A picture asked for by link, the user typing a `{title}` above the song
before it arrives, lands above that title: accepted (rare, and the picture is still in the song). Not a new `Before`
subtype: a third place to handle in every `when` for one corner.

## Tests

In `ImageLinesTest`: `written("{start_of_verse}\n[G]One\n{end_of_verse}", EditorImagePlace.After(-1), "a.png")` starts
with `{image: src=a.png}\n{start_of_verse}`, the verse whole under it; the existing `After(0)` cases stay unchanged.
See the new one fail once without the fix. `./gradlew :presentation:song-view:desktopTest` and
`:presentation:feature-editor:compileKotlinDesktop`.
