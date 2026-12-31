<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :domain:implementation

A failure a use case notes but does not throw goes to the injected `Logger`. `importing`, `library`, `export`, and
`songs` have a `CLAUDE.md` of their own.

## Import review (product rule)

- **Every import the user starts is reviewed before it writes** (`CampfireDestination.ImportReport`): every entry
  listed and ticked; names taken by something *different* each get keep-both or replace, plus one choice for all
  (`ImportChoices`); unticking leaves an entry out. A batch that is one song is previewed instead, on the song details
  screen, and written only by its Import.
- **A song finds its files** (`LooseSongFiles`): pictures and attachments imported outside an archive go with the
  batch's song naming them (where the platform says which folder each file lay in, first where the desktop looks beside
  it, and never by name alone one another song finds there; then by name, or by content under any name), then with the
  library song missing them (by content alone), which an import holding nothing else to tick puts back with no review.
  The desktop also looks beside each song on the disk, never outside its folder (`FilesBesideSong`).
- `ImportChoices.tags` go into every song written (new, numbered, or replacing) in the text it is written with, so a
  file is written once; identical songs, which are never written, are left untagged.
- **Replacing is the only overwrite in the app**: a choice on that screen plus a confirmation, and only
  `ImportConflictResolution.REPLACE` overwrites. `ImportFilesUseCaseImpl` re-checks the rule at the write.
- A song already in the library under its name, a numbered sibling (`x_2.cho`), or the exact name it arrived under is
  disregarded, compared after `ChordProPrettifier`, notation normalization, and one spelling per directive. Both sides
  are prettified, so files imported before formatting was automatic still match.
- Two different files of one batch wanting one name are never a question: the second is numbered. A library file the
  batch brings back unchanged is never offered for replacement (found in a first pass over the whole batch, since the
  unchanged copy may come after the song wanting its name); a different one wanting that name is numbered.

## Renames and references

- **A file is only renamed by the app when the user asks, or when nothing is lost.** A setlist's file follows its title,
  since nothing in the library points at a setlist by name. A song's does not: its name may title it, setlists point at
  it, and the user may have chosen it. **Update file name** is offered where name and metadata drift apart beyond case
  or Unicode form (`Song.canUpdateFileName`).
- **Only the use case that renamed or deleted a file can tell the two apart** (sync sees a deletion plus a new file), so
  it tells `SharedLinksRepository` once the new file is written or the file is gone, not cancellably: a song's rename, a
  setlist's new title, either deletion, and Delete library (before its run starts). A shared item's link then follows it
  or stops.
- **A restored song or setlist is a new file to everything else** (`Restore…UseCaseImpl`, for the message's Undo and
  Settings alike), never a rollback: a deletion takes effect at once, for sync and the shared link too, and what changed
  since stays. A stopped link is not brought back. Delete library empties what could be restored too. What waits to be
  restored follows a song's new name (`RecentlyDeletedRepository.followRename`), as the setlists in the library do, and a
  setlist's, by a new title or a restore (`followSetlist`); a setlist among it takes a restored song back
  (`updateSetlist`), and so does the place of a song deleted beside it (`updatePlaces`), so all of them come back in any
  order; one deleted as the last of its setlist, whose place names no other, comes back at the end of what the setlist
  holds by then. A rename a sync run brings is a deletion here, and is not
  followed; a setlist made here under the name it freed is another one (`forgetSetlist`).
- **A deletion keeps its copy before the file goes** (`Delete…UseCaseImpl`), a song's with its setlists, its settings,
  and what was typed in it and never saved, which is gone for good only when the song is: a page reloaded right after
  may find it in both places, never in neither, and a restore leaves what is still there as it is.

## Others with logic

- `SetChordProTagUseCaseImpl` is the one `:libs:chordpro` wrapper, for the NFC fold (tag matching ignores case).
- `NormalizeTextUseCaseImpl` is `:domain:api`'s `foldedForSorting`, which the labels are sorted by too, never a folding of
  their own: `:data:model`'s `withoutAccent` table (shared with file names), no combining marks, and the marks, the word-final
  forms, and the letters, digits, and apostrophes two keyboards type as different characters from `ScriptFolding`, which
  file names never use.
  `NormalizeSearchTextUseCaseImpl` also strips spaces, punctuation, and symbols, so it must never be used for sorting
  (`a b` would sort after `ab c`). Every title order (songs, setlists, a chart's songs, style names) compares by
  `:domain:api`'s `NaturalOrder`, numbers by value; never a plain `compareTo` on a title.
- Connecting and restoring at startup start a sync run at once (not debounced) and do not wait for it.
- `CreateShareLinkUseCaseImpl` answers an existing share of the item (never one whose copy is gone,
  `ShareState.COPY_MISSING`, which the new share replaces), else leaves the share to `SharedLinksRepository.share`,
  which builds the copy as every sync run builds it again, and answers a missing item or a copy too large.
