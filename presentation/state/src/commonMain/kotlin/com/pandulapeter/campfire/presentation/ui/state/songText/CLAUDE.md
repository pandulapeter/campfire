<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/state/songText

- `songTexts` holds only the texts of screens on the back stack, pruned once a navigation transition ends (a popped
  screen is still drawn while sliding). A sync run or rescan re-reads them all in one update. An untouched editor
  follows its file, a covered one as it is shown again (`EditorFileComparison`, so saving it never writes the old version back); an editor with its own text whose file changed or
  vanished has unsaved changes, keeps its text, and saving writes it back under its own name
  (`Message.EditedSongFileGone`). `onEditorClosed` leaves the draft alone while the editor is still on the stack, so a
  configuration change never loses it.
- **Inferred keys** (`InferredSongKeys`): every text read or written is walked on `Dispatchers.Default` before
  `songTexts` gets it, keyed by file name and never pruned (but for an import preview's pages), so the app bar's key is
  never a frame behind the lyrics.
- **`lyricsModels`** keeps the song pages' last built models by their inputs (`ui/songView/model`); never pruned with the
  texts, since an entry is only ever served for the text and settings it was built of.
- **`dockFacts`** keeps, by file name, whether a song has a diagram to draw and a scale to suggest and how wide its scale
  chips were when last measured (`SongDockFacts`), which song details' dock is laid out by (`screens/songDetails/dock`),
  so a song opened again has its dock right on its first frame, the page's own width correcting a stale one as data
  arriving.
- **Pictures' sizes** are read (`readImageSizes`) before `songTexts` gets a text, as inferred keys are, so a song is laid
  out with its pictures' room from its first frame (`ui/pictures`). `addMissingImage` is a write like the others.
- **Every write to a song file holds `songWriteMutex`** from the read it is built on until `songTexts` has the result,
  and (but the editor's Save, which keeps the other version instead, `EditorSongWriter`) passes `expectedText`: a file changed before the view model heard of it is re-read and the edit applied to it.
  `writeAttachments` (`SongAttachmentEditing.save`) is one of them.
- **A rename, a deletion, and a created song take their turn in `songWriteMutex` too**, a rename and a deletion until
  everything in memory names the new file or none (`followFileName`), so that no other song takes a name still held.
  Whatever writes by a song's name (an edit, a Save, a capo set) takes `following` before it waits and asks it once it has
  its turn, never writing under the name it was pressed with. An import does not wait: it only takes names no file has.
