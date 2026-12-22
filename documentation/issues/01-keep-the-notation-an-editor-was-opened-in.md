<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Keep the notation an editor was opened in until it is left

**Kind:** bug  ·  **Severity:** high (wrong chords saved)  ·  **Platforms:** all
**Files:** `presentation/state/.../ui/state/editor/EditorSession.kt`, a new `EditorNotation.kt` beside it, `EditorSessionTest.kt`, `ui/state/SavedStateStore.kt` (a key), `presentation/shell/.../ui/CampfireViewModel.kt` (wiring), `presentation/state/.../ui/dialogs/PreferencesPage.kt` (KDoc), `presentation/feature-editor/.../ui/screens/songEditor/LoadedSongEditor.kt` and its `CLAUDE.md`

**Challenged:** amended — released last and answered from the held value, not from the stack; taken from the source state; constructor and file limits; the suspension in `openNewSongEditor`; why it is saved.

## Problem

The editor's field is in the reader's notation, and Save converts it back:

```kotlin
// EditorSession.kt:155
val editorNotation get() = (userPreferences.value?.chordSpelling?.notation ?: UserPreferences.Notation.STANDARD).forTyping
```

Its KDoc and the package's `CLAUDE.md` ("Nothing changes the notation under an open editor") rest on Settings being the
only way to change it. Preferences sync is a second way: a run while the editor is open may bring another device's
notation. The field still holds the old spelling, and Save reads it in the new one. With the field in standard and
German arriving, `[B]` is read as German B and saved as `[Bb]`; the reverse turns a German `[H]` into something that is
no chord. `FollowFileWhileUntouched`, `hasUnsavedEditorText`, the stored draft (`fileTextOf`), and `SongMetadataEditing`
read the same getter, so an untouched editor also starts to count as unsaved.

## Fix

A small class `EditorNotation(backStack, savedStateStore, preferences: () -> UserPreferences?)` in a file of its own. Its
`current` is the **held** notation where there is one, and otherwise the preference's `forTyping` (standard for none),
which the sheets opened with no editor go on reading. `EditorSession.onBackStackChanged` drives it (called
synchronously by `Navigator.updateBackStack`, so before the editor composes):

- **take**, as its first line: with an editor on the stack and nothing held, hold the preference's notation. Nothing is
  held while the preferences are null. An editor replacing another, a first Save renaming the destination, and a second
  editor over the first all keep what is held.
- **release**, as its last line, once no editor is left: `images.onEditorsChanged` asks `hasUnsavedEditorText` as the
  last editor leaves, and in the arrived notation a saved text would read as unsaved and its draft pictures stay. For
  the same reason `current` never asks the stack.

`preferences` is `{ preferencesController.userPreferencesState.value.data }`, as the `Navigator`'s is: the view model's
`userPreferences` may lag behind it as the web opens `song/{song}/edit`, and nothing would be held.

The held notation is saved by its `id` in the `SavedStateStore` whenever it is taken, and read back at construction only
where the restored stack has an editor. An Android process restored has its field in the notation of the process before
it, while the preference that arrived in that process is on disk already. With nothing saved (state of an older build)
the preference answers, as today. The draft on disk is in the file's notation and needs nothing.

`EditorNotation` takes the place of `EditorSession`'s `userPreferences` parameter (its constructor is over the limit and
may not gain one), so `hasUnsavedEditorChanges` no longer combines the preferences; `editorNotation` stays, forwarding
to it. `CampfireViewModel.kt` is past the file limit too: one line for one line there.

`openNewSongEditor` converts the draft and then suspends for the whole page's `newSongDraft` before it pushes: make both
raw drafts first, so that nothing suspends between the first `editorTextOf` and `updateBackStack`. `recoverEditorDraft`
already converts and pushes without suspending.

`LoadedSongEditor` reads it as `remember(textFieldState) { editorSession.editorNotation }`: its screen is still composed as
it slides away after the release, and would build its Visual pane's draft anew in the arrived notation.

Left live on purpose: the accidentals preference, which changes no chord's meaning, and the Visual pane's chord names,
whose draft is in the standard notation whatever they are shown in or typed as.

## Tests

`commonTest` in `:presentation:state`, on `EditorSession` with a real `SongRenderer`: open a song holding `[B]` in
standard, change the preference to German, save: the file still holds `[B]`, and before the save
`hasUnsavedEditorText()` is false. The same the other way with `[H]`. A second editor opened after the first is left is
in German. An editor saved and left after the change lets go of its draft pictures. A session built over a restored
stack with a saved notation uses that one, its recovered draft included.

Update the three places that say nothing changes the notation (`editorNotation`'s KDoc, the songEditor `CLAUDE.md`,
`PreferencesContext`'s KDoc): it is now held.
