<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->


# :presentation — ui/songInfo

The About the song body, its sheet's, which song details' title and the editor's (over the draft) open. No page shows
the song's details in place: the song starts on a phone's first screen and every editor is the sheet's.

- **The one place a song's description is edited**: each group is a tile opening its own sheet. Key, capo, tempo, and
  time stay on the page; the sheet only reads what the file declares and opens Song defaults. No menu lists the sheet's
  editors one by one. **New song asks for the title and the artist alone**, Duplicate for the subtitle too (what tells a
  "Live" copy apart): never another field there.
- Read live from the song's text (over the editor, the draft as typed, no overrides) and closed with the song.
- Group titles are always plural, so a title does not change wording under the finger adding the first item.
- Chips in a tile are labels; the tile takes the tap. An empty group's call to action is exactly `tagPillHeight` tall,
  so the tile keeps its height as its first chip arrives.
- **No tile is shorter than the links tile with one link**. Link buttons report their height without the touch target
  slack, or their tile's centering would be off.
- **Attachments** follow the links (`SongInfoGroupKind.ATTACHMENTS`): one full-width outlined row each, as tall as a
  link button (the same slack taken out), its type's icon (`AttachmentKind`), its name (else the type's), and its size;
  a press opens it (`SongAttachmentEditing.open`, read only mode too). A file this device lacks (sync not done, a song
  copied in by hand) says "Not on this device" in the error color, and a press offers Add file, which takes its place in
  the song at once (`addMissing`), and Remove, which asks first (disabled in read only mode); the song's title marks it
  too (`hasMissingAttachments`). Presence and size are `LibraryFileSizes.fileSizes`, the draft shelf's included. The
  group is left out where `SongInfoEditing.onEditAttachments` is null (the Features switch), and then they do not count
  towards `hasSongInfo`, which offers read only mode the sheet only where it has something to show.
- The Attachments sheet (`SongAttachmentsDialog`) is the links' sheet's twin: Add file in the header
  (`SongAttachmentEditing.pick`, kept on the draft shelf, arriving through `picked` for the sheet of its target), a name
  field and Remove per row, keyed by file, Save writing once (`SaveSongAttachmentsUseCase` for a file, the draft's text
  over the editor), the close button cancelling; attachments synced in while it was open are kept. It closes once the
  write is done: one that fails (a full disk) leaves it open with its rows and picks, the failure said over it.
- Song details: the duration's digits fill from the right like a timer (`428` is `4:28`, since a number pad has no
  colon), at most `99:59:59`; a duration it cannot read is left alone on Save. Opens unfocused. **Writes only the fields
  changed**, so a field synced in meanwhile survives. A blank field removes the directive. A new title or artist is not
  a rename.
- **The two sort names are never prefilled**, nor hinted at: an artist whose field is empty may still be sorted by the name
  another of their songs gives. An untouched one shows empty once the draft's name is another name, as Save drops it.
- **A backing's length is never a field's value**: the form's Duration stays empty for a song writing none; the sheet
  shows the length under its own label, "Duration (backing)", so nobody takes it for the file's.
- Links: a draft written once on Save. Rows are keyed by an id of the dialog's own, so a moved row slides rather than
  two rows trading contents. Duplicate or unusable addresses and a named row without one block Save; empty rows are
  dropped; links synced in while open but never offered are kept.

## What a song carries in its file

- **Tags**: `{tag}`; the library's tags are whatever the songs carry. The tag sheet writes every tap as it happens (no
  Save), removing only tags it offered and left unticked. Tag and language sorting are shared by filters and sheets.
- **Languages**, a category of their own: `{meta: language en}` each, lowercase ISO codes, 639-2 folded to 639-1 where
  one exists (`eng` → `en`, `rom` kept). The filter group appears only with more than one language in the library, with
  "No language" for songs declaring none.
- A song shows its first `MAX_TAGS` tags and `MAX_LANGUAGES` languages; the file keeps the rest, and no edit drops them
  (a sheet takes off only what it offered).
- **A tag's color is the library's** (`UserPreferences.tagColors`, keyed by `tagKey`: case and Unicode form share one),
  written at once from the tag sheet's popup.
- **Cover**: the first `http(s)` `{meta: cover …}`. Any address is kept; only public `https` ones are fetched; the
  search only recommends.
- **Links**: `{meta: link https://… Optional name}` each; nothing is ever fetched from them. Shown in their saved order
  (tags and languages always alphabetical), edited with order in Manage links, written on Save.
