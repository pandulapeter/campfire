<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# A song's title and artist: created, edited, and sorted by

For the next release. Three complaints, one design:

- New song opens a sheet of ten fields, of which only the title is needed.
- The editor's Visual pane offers no visible way to change the title or the artist.
- `{sorttitle}` and `{sortartist}` (standard ChordPro) already order the lists, but can only be set by typing them.

## The design

- **New song asks for Title and Artist**, the title alone required. The rest is in Edit song details, afterwards.
- **The Visual pane starts with the song's title and artist**, scrolling away with the page. A tap opens the existing
  Edit song details form over the draft, with the tapped field focused.
- **"The" is moved to the end by itself, only for sorting**: "The Beatles" stands under B, still shown as written.
  Nothing is written to a file, so it follows every rename and syncs nothing.
- **The two directives are the override**, edited at the end of Edit song details and nowhere else. An empty field
  shows the automatic value as its placeholder.

All of it is shared code, the same on every platform.

## Steps

Each lands on its own, in this order.

### 1. New song asks for two fields

- `NewSongDialog` takes the list of its fields: Title and Artist for a new song; Title, Subtitle, and Artist for a
  duplicate, whose subtitle is what tells a "Live" copy apart. A duplicate writes only what was changed over a full copy,
  so the fields not shown stay in it.
- The keyboard's Done belongs to the last field of the list shown; `SongMetadataField` now compares with
  `SONG_METADATA_FIELDS.last()`.
- Tests: `NewSongDialogTest` (the fields of both, Done on the last one, a duplicate keeping its album).
- Docs: `NewSongDialog`'s KDoc, `ui/songInfo/CLAUDE.md`.

### 2. The title and artist on the Visual pane

- A heading as the first part of `EditorBackingPage`, above the parts and never pinned (only tempo, time, and capo are).
  A missing artist reads as a call to add one.
- `DialogType.SongMetadata` gets an optional field to focus. Everywhere else the form still opens unfocused.
- One undo step per Done, as for every sheet over the draft. The app bar's title keeps opening About the song.
- The app bar names the song too, so it is on screen twice at the top of the page. Accepted: the bar's title is cut to
  one line and does not say that it can be edited.
- The Visual / Text toggle's place keeping and the page's part positions must count the new first part.
- Check whether the editor can be open while read only mode is on; if so the heading is plain text there.
- Tests: a UI test in `tools/screenshots` (tap the artist, type, Done, Undo), and the toggle's place with the heading.
- Docs: `ui/screens/songEditor/CLAUDE.md`, Visual.

### 3. "The" moved to the end when sorting

- One pure function beside `NaturalOrder` (`domain/api/.../text`): a leading "The" and a space, in any case, goes to the
  end ("The Beatles" → "Beatles, The"), if something is left. It reads the text before accents are folded, so the French
  "Thé" is not taken for it.
- In `SongSorting`, for a title without a `{sorttitle}` and for an artist whom no song gives a `{sortartist}`. The section
  header and the fast scroller follow from the sort key.
- `ChartSongs` and `ImportReviewSections.byTitle` sort by title without looking at sort names: both use the same key, the
  Backing screen's songs their explicit names too.
- Existing lists move their "The" songs once. No switch, no migration.
- Tests: the function ("The The", "Thé", "Theatre", "The" alone), `SongSortingTest` (order, header, initial, an explicit
  name winning, `{sortartist: The Beatles}` keeping the T).
- Docs: a line in the root `CLAUDE.md`'s product rules.

### 4. The override in the form

- **Writing** (`ChordProMetadataFields`): `Field.SORT_TITLE` and `Field.SORT_ARTIST`. ChordPro pairs several
  `{sortartist}` lines with several artists by position, and Campfire reads the first. `set` would drop the others as it
  does a credit's: it has to rewrite the first and keep the rest, and clearing the first while others follow leaves
  it empty, or the second artist's would become the first's.
- **Renaming** (`SongDetailsText`): a sort name still goes with a title or artist given another name, since one stale
  `{sortartist}` misplaces every song of the new artist. One typed in the same Save must stay; the current filter would
  remove it.
- **The form**: "Title for sorting" and "Artist for sorting", after Copyright. Never prefilled, or Save would write the
  automatic value. Once the draft's name is a rename and the sort field is untouched, it shows empty, as Save will leave it.
- **The Text pane**: both in the toolbar's More details, under the same labels.
- Two strings in all 16 languages.
- Tests: `ChordProMetadataFieldsTest` (later lines kept, the first cleared, the `{meta: sortartist …}` spelling kept),
  `SongDetailsText` (a rename with and without a sort name typed), `DuplicateSongUseCaseImplTest`,
  `SongDetailsReviewTest`, and the form's UI test.
- Docs: `ui/songInfo/CLAUDE.md`, the KDoc of `withSongDetails` ("no form shows it" stops being true).

## Decided against

- **Opening the editor straight from New**, with no sheet: a newcomer's first sight would be the whole editor over
  placeholders, and every Close would ask whether to save. Two fields are less to face.
- **Typing the title in place on the Visual pane**: a second control for the same field, one undo step per letter, a
  sort name lost at the first letter of a rename, and more typing where CMP-11291 and CMP-11331 are still open.
- **Writing the automatic sort name into files**: it would rewrite much of the library, sync all of it, and go stale.
- **Other articles** ("A", "An", "Die", "Los", "Les"): most songs name no language and an artist's is unknown, so
  "Die Another Day" and "Los Angeles" would be misfiled. The override covers them.
- **Sort names in search, the New song sheet, or a tile of About the song**: too much room for what few will use.
