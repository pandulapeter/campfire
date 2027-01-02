<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Plan: private notes, pictures, and drawings on a song

**Status:** steps 1 (`ChordProMovedPlaces`, in `:libs:chordpro`) and 2 (`SongNotes` in `:data:model`, `SongNotesRepository`)
are built, and nothing uses either yet; of step 3's three landings ("Sync and storage") the third is next.
Written on 2027-01-02 from reading the code, and reviewed twice by a second reader; the sync part reviewed again, and
changed, on the same day.

## Goal

A reader writes, draws, and puts pictures on a song for themselves. It works the same on two kinds of songs:

- **a followed song**, which is its sender's, whose later changes must still arrive under the reader's notes;
- **a song of the reader's own library that is shared**, where the reader says of each note whether it is theirs alone
  or goes out with the song.

**Decided by the owner (2027-01-02):** typed notes, pictures, and drawings are all in it; they sync between the
reader's own devices from the first release; a clearly visible choice says private or shared, on every song of the
reader's own, shared already or not; it may stand where the dock rests, in every layout the preferences can make; the
mode and its switch are called "Notes and drawings", the choice "Only me" and "With the song". It ships whole: the
steps below may land one by one, but nothing is offered in a release before all of them are in.

Everything else here is open to a better argument.

## The one rule

**A private note is never in a song's text.** It is kept beside the song, and only the page (and a PDF that asks for
it) is handed both. So whatever reads a song's text (a shared link, an export, Save a copy, search, the editor, the
comparison of a followed song with the library's) cannot leak one, with nothing to remember in each of them. The one
reader of the page itself is the audience screen, which "On the page" keeps clear of it.

Two simpler ways were rejected:

- **A `private` mark on a stroke in the song's file**, left out as a link is built. A version of the app that does not
  know it, on another device of the same user, rebuilds the link with everything in it (`shared/CLAUDE.md` accepts
  just that for drawings left out), and so does handing the file on. What was sent cannot be taken back.
- **Putting the private lines into the text as it is shown** (in `SongTextStore`). Every reader of that text would
  have to take them out again, the written line numbers that strokes, folded sections, and the editor use would no
  longer be the file's, and a note between two lines would cut a stroke that goes down over both (`DRAWING_FORMAT.md`,
  `down`).

## What the user sees

Wordings in quotes other than the decided names are suggestions.

- **One mode, the one there is.** The menu's "Draw on the song" becomes "Notes and drawings", and is offered on
  followed songs too. Its tools: pen, highlighter, eraser, and, new, **Note** and **Picture**. On a phone they are in
  the tool menu that is there already. Read only mode and import previews still offer none of it.
- **Who sees it, always on screen while the mode is on**, on a strip under the song ("Where the strip stands"). A phone's
  bar is full, and an icon alone would not be clear enough.
  - **A song of one's own**: a segmented choice with an icon and words, **"Only me" | "With the song"**, and with it what
    the pick means: "Stays on your devices"; "In the song, and in any copy you share"; or, for a song known to be shared,
    alone or in a shared setlist, "Goes out with the link you shared".
  - **What it starts on**: "Only me" where the song is shared, since sent by mistake cannot be taken back and kept private
    by mistake can be sent; "With the song" elsewhere, as drawing works today. A pick holds for that song until it is left.
  - **A followed song**: no choice, the strip says "Only you see this".
- **The tools work on the picked side only.** Strokes of the other side are faded to 60 % and cannot be erased or
  removed, so nobody rubs out the sender's. "Remove all" names the side it empties. The song's own comments and
  pictures do not fade; on a song of one's own, a tap on one with its tool opens it in the same sheet, to change or
  remove, so that what was added here can be put right here.
- **A note**: pick the tool, tap a line, type in a sheet, Done. The sheet is a small one of its own, sharing the text
  field of the editor's (`VisualNoteSheet`, whose style and order of lines mean nothing here). The note stands above
  that line, or above the whole tab, grid, or notation. Tapped on the header, it belongs to the song as a whole and
  can never lose its place. Notes open only inside the mode: outside it a tap turns the page, and must not open a
  sheet on stage.
- **A picture**: pick the tool, tap a line, then Photos or Files, through the editor's picker and `PictureFitter`
  (which also cuts the place a photo was taken at). A private one is no larger than a picture within a line may be (12
  em by 8 em, `ui/songView`), and a private note no longer than six lines on the page, the rest in its sheet, since
  either is part of its line, which cannot be cut between pages. A tap on the picture in the mode shows it whole.
- **A private note or picture carries a small lock** and is read out as "Only you see this". Private strokes have no
  mark of their own outside the mode: a lock beside each would cover the words.
- **Changing one's mind**: the sheet of a private note or picture on a song of one's own has "Put in the song", after
  which it is a comment or a picture of the song like any other. For strokes, the mode's menu has "Keep all drawings
  to myself" and "Put my drawings in the song", each one step to undo. Keeping to oneself what a link already carried
  updates the link, and says that copies already imported keep it.
- **Saving**: a private note or picture is saved by its sheet's "Done", since it changes no song; undo, redo, and
  Discard do not reach it. With the song picked, the button says "Add to song", and it waits for Save as strokes do,
  leaving with something unsaved asking as today. **Every Save that adds something to a shared song says "Saved, and
  goes out with the link"**, so that a choice left on the wrong side is noticed.
- **What lost its place**: where a line is gone, its notes are neither shown elsewhere nor deleted. A quiet line under
  the song's header says "2 of your notes have no place in this version"; it opens a sheet showing each with the words
  it stood over, where a note can be read, copied, or removed.
- **Share** (the Link format): where the song has private notes, one line says "3 private notes stay with you".
  "Include drawings" stays as it is, for what is in the song's file.
- **Files and PDF**: "Include my private notes" is offered where there are any, and is off each time. On, they are
  written into the exported file or drawn in the PDF. A followed song's PDF offers it; its link stays the sender's
  own.
- **Export library** is a backup, so there they are included unless unticked, and the line under the box says that
  whoever gets the zip can read them.
- **Unfollow** says how many notes go with it and offers "Save a copy" in the same question. **Save a copy** brings
  them along, still private.
- **The audience screen** never shows any of it, a private picture included.
- The Drawings switch in Settings becomes "Notes and drawings". Like every switch it only hides.

## Where the strip stands

**One rule: the strip is a row of its own at the bottom of the song's column, over whatever rests there, and the page
gives up only what that is too low for.** The dock's rows and the setlist's pager bar rest while the song is drawn on and
keep their room, so usually the page does not move at all. Only the preferences decide which case it is:

| Under the song | The strip |
|---|---|
| The dock, in one row or two | over it; the page stays |
| The dock and a setlist's pager bar | over the two together; the page stays |
| The pager bar alone, or with the dock's controls on it | over it; the page stays |
| A side panel, and the scale suggestions under the song | over the suggestions, as wide as the song; the panel rests as it is |
| A side panel and a pager bar | over the bar, as wide as the song; the panel rests as it is |
| A side panel alone | nothing to stand over: the page gives the strip its room |
| Nothing (every dock switch off, or a song with nothing for the dock), no setlist | the page gives the strip its room |

- "The page stays" holds while what rests there is as high as the strip. A low one (a dock of one row, the scale
  suggestions, or the largest text size) has the page give the difference.
- Where the page gives room, it does so at once as the tools open, before a pen can touch it, the reader kept at their
  line, as a song with no stroke already makes room for its chord rows; and takes it back as they close.
  Never a strip floating over lines, which could then not be drawn on. Strokes hang from words, so none moves by it.
- It is the same in pages, by the column, and in one column scrolling by itself, whose controls and step buttons stand
  above it, and mirrored where the app is written from the right. Fullscreen has no case: drawing is not in it.
- The strip covers the bottom inset as the dock does. Its explanation stands beside the choice where the width allows,
  else under it where the room it stands in does, else it is left to the tooltip and the screen reader (a short window):
  the two words of the choice are never cut short or made icons, at 320 dp and the largest text size included, where
  they take a line each.
- The layout is asked again whenever it changes under the tools: a device turned, a window resized, a preference synced
  from another device.

## What is stored

`library/notes/<name>.notes.json`, one document per song, and `library/note-pictures/<sha256 hex>.<ext>`, named by
content.

```json
{
  "version": 1,
  "song": "the_animals-house_of_the_rising_sun.cho",
  "title": "House of the Rising Sun", "artist": "The Animals",
  "bases": { "<hash>": "the song's text as it was when something was put on it" },
  "items": [
    { "id": "k3f9…", "base": "<hash>", "line": 14, "stroke": "tool=\"pen\" color=\"red\" at=\"6\" path=\"…\"" },
    { "id": "p81c…", "base": "<hash>", "line": 14, "note": "Wait for the drums" },
    { "id": "zz07…", "note": "Ask Anna for the intro" },
    { "id": "m2qa…", "base": "<hash>", "line": 30, "picture": "<sha256>.jpg", "width": "50%" }
  ],
  "removed": ["a91b…"]
}
```

- `<name>` is the hash of the song's identity (`LibraryFiles.identityKey`, or the followed name `followed:<key>/<file
  name>`, which is no file name); `song` says it in words. This is the one stored place a followed name may be
  written, and the rule in `ui/state/following/CLAUDE.md` gains that exception.
- **An item never changes.** Editing one removes it and adds another under a new `id`. That makes two devices'
  versions mergeable with neither a clock nor a common ancestor: every item of either, but those either has `removed`.
  The same edit made on two devices leaves two notes, the safe direction. Everything else (`song`, `title`, `artist`,
  unknown members) is the folder's. Items and ids are written sorted by `id`, so that two devices merging the same two
  versions write the same bytes.
- **A document is emptied, never deleted.** What the user removes (an eraser's stroke, Remove, Unfollow, deleting the
  song) moves its ids to `removed`; a document left with no items drops its bases, `song`, `title`, and `artist` too.
  So a note added meanwhile on a device that was offline is all that comes back, and sync's question about many
  deletions is asked only where files are really lost. Only Delete library deletes the files. What is put back (an
  undone erasing, a restored song) gets new ids.
- **A move removes nothing.** A rename, or finding a song again, takes the items and `removed` along under the same
  ids, and leaves the old document empty without naming them in its own `removed`. Otherwise a song renamed there and
  back would find every one of its notes among the removed. At worst a device offline since brings the old document
  back, which is then merged into the new one and changes nothing.
- `removed` holds 10,000 ids, far past a song's. Over that some go, which ones being arbitrary, and the worst is an
  erased stroke back from a copy that still held it.
- **An item keeps the base it was made on for good**, so several may be there; one no item names goes. A few kilobytes
  each, and the strokes of one sitting share one. Bases are never moved on to a newer text: a line that comes back
  brings its notes back, and two devices never write one item differently.
- Unknown members and unknown kinds of items are kept. A later `version` is neither shown nor written.
- A stroke is written as `x_campfire_mark` is (`DRAWING_FORMAT.md`), so the drawing format does not change.
- **"With the song" needs no new format**: a stroke is today's directive, a note a `{comment}`, a picture an
  `{image}`, which other programs read too. Put above a line that a stroke goes down over, they cut that stroke, as a
  comment typed in the editor does today.
- Pictures get a folder of their own because a version that does not know the notes would find no song naming them in
  `library/files/` and delete them on every device. They are deleted once no notes document names them.

## Finding the place again

`ChordProMovedPlaces` does this, made once from a base and the text now: where each line is, and what its stroke is there.
It finds tabs, grids, and notation as `ChordProLyricMarks.withMarksMoved` does, which writes, and lyrics by their words.
What it does for each change:

| The song changes | |
|---|---|
| Chords, lines added or removed, sections reordered | followed (`MovedLines`) |
| A tab in another key | followed where as many tabs are there as before |
| The marked line is reworded | followed where at least half of the letters of both are the same: the lines not found between two that were are paired, in order, with the new ones there, so that the most of their words are kept (`RewordedLines`). Several alike are paired too, or a repeated line corrected everywhere would lose every note on it |
| A line split, or joined to another | what was on it goes with the half holding most of its words; of lines joined, one keeps its place |
| A line of chords alone (an intro) | the one in its place between the lines of words around it, whatever its chords |
| The marked line is removed | no place; it returns with the line |
| A repeated line, its twins moved | may land on a twin (accepted) |

**The reworded line is found for private notes only**, whose places are worked out at each reading and never written
down. The save of a library song's own drawings keeps matching exact words: a wrong guess there would be in the file
for good. Places are worked out off the main thread, once per pair of base and text, in time proportional to the song
(the usual proportion test).

## Sync and storage

- Two collections: `NOTES`, a document, and `NOTE_PICTURES`, content files named by it (`LibrarySyncRules.references`). Older
  versions leave folders they do not know alone, as they did `styles` and `files`. **They join `LibraryCollections.all` in
  step 7's commit, not before**: a release made in between would freeze how they sync while steps 4 to 6 may still change it.
  Until then the tests pass the collections of each device, which also gives them a device of an older version.
- **The engine does not learn to merge.** It keeps both versions of a document changed on both sides, as it does a song's, and
  `SongNotesRepository` folds the numbered copy into the document its name was numbered from (`SongNotes.mergedInto`), then
  empties the copy, at every load and refresh. A copy its document already holds all of is not emptied: sync may be about to
  replace that document, unchanged here, with another version, and the copy is then the last of this one. Nothing in
  `ConflictResolver` changes for songs and setlists; a kill in between leaves the notes in both; and it covers what an engine's merge could
  not: Google Drive has no conditional write, so two devices writing at once, or a second `notes` folder there, leave two
  files that the provider numbers itself (`DriveListing`). Copies are emptied without naming their items as removed, as a
  moved document is; an unreadable, newer, or too large one is left as it is, for a later load, and fails no run. For this
  **a numbered name has to be a notes document's**: `numberedNameExtension` has to know `.notes.json` and `isNotesFileName`
  to take ` (2)`, or the copy is a file no listing shows, and one side's notes are lost with it.
- **Names of content files are kept by collection** in all of the engine: the planner, the listing, `ImageTransfers`,
  `LostFileRestorer`, and what the app holds (`HeldContentFiles`). In one set for all, a picture both a song and a note show
  would be deleted and downloaded in turn for ever, one notes document that cannot be read would stop every deletion of a
  song's picture, and each change of a note would put those off to another run.
- What a notes document names is read by looking for names of content files in its raw text, never by decoding it, so that a
  later version's document neither fails a run nor loses a picture.
- **Notes do not count as the library.** Never deleted, they would stay when every song is gone, and hide that from the question
  asked first: four songs and one notes document, the songs gone from their folder, would be four of five. A collection says
  whether it counts, which the whole-library half of the deletion guard asks (`RunDeletions`, `SyncEngine`'s lost folder), and
  a joining device's demo library (`PlantedFiles`). Notes still count as a collection of their own, for a missing folder, and
  as something deleted in the cloud, or a `notes` folder moved away would take every note from every device unasked: they are
  judged as a whole of their own, so that even the only document asks, since nothing but Delete library deletes one.
- Notes' file names are hashes, so Settings never lists them among what could not be synced or was kept twice.
- **Accepted**: an emptied copy per conflict stays for good. So does one its document held all of already, with its notes
  and their pictures; what is taken out of the document stays out by its `removed`. A rename names nothing there, so it has to
  fold the old name's copies into the new document and empty them itself, or they would fill the old one again. Google Drive makes the folder of every collection at the first
  listing, notes or not. An offline device's changed notes outlive a Delete library made elsewhere, and may find a song
  imported again. An older version's Delete library or move to another service leaves the notes' folders behind.
- **A rename takes its notes along** in the same step (`RenameSongFileUseCase`, and the editor's Save that renames):
  written into the new name's document first, then emptied from the old, so that a kill between the two leaves them
  twice, never lost.
- **Notes whose song is gone find it again**, since an older version, or a sender, renames the song alone. They are
  merged into the notes of the song whose text shares the most lines with their `bases`, more than half of them, title
  and artist deciding between equals. Only within the library, or within the one link, never from one to the other;
  and only once the link's copy was read here, or, with sync on, a run has completed that failed on no song, since
  notes may arrive before their song. With no such song they wait. Two devices doing it at once move the same ids, so
  they agree.
- **Moving between private and with the song** is two files: the side it goes to is written first, so that a kill
  leaves it twice, never lost.
- **Deleting a song** puts its notes with it on the shelf for 30 days, and Restore brings both back, as does the
  delete's Undo.
- **An import of the library's zip** follows each song to the name it gets (`_2`, or the one it is skipped for), and
  gives its items new ids, leaving out those equal to one already there: under their old ids, notes removed since the
  backup would vanish without a word.
- **Never removed by inference**: a song the sender takes out of a setlist, or a link that ends, keeps its notes for
  when it is back. Only Remove, Unfollow, deleting the song, and Delete library take them, and on every device, which
  Unfollow's question says.
- **The system backup** includes both folders (Android's two XML files without the pictures, as for `library/files/`;
  iOS's `isInDeviceBackup`).
- **A process that is killed**: the drawing draft writes a library song's file by its name, which a followed song has
  none of. The private side gets a draft of its own, the items not saved yet, put into the notes document at the next
  start; merging makes that safe whatever arrived meanwhile.

## On the page

- **Notes are a layer beside the model, as the strokes being drawn are** (`LocalSongDrawing`), handed to the page by
  written line. A note or a picture is laid out as part of the line, run, or header it stands above, never as an item
  or a section of its own. So it takes room and may move a page's end, but breaks neither the section nor a stroke
  over several lines, and is never counted by section numbers, folding, the backing, or the chords found. The model's
  inputs and sections stay free of it.
- **Unlike a stroke it has a height**, so the layer is part of the keys measurements are cached by (`ui/songView`), or
  old heights would stand. A line's top (`SongRows.lineTops`), by which steps, scrolling by itself, and the backing
  go, stays that of its words, a page beginning at its note all the same. Checked first in step 5, since how a column
  finds the heights of its items was not read to the end.
- A note of any kind rebuilds the page as a saved drawing does today; `keepsChordRows` counts private strokes too.
- **The audience screen is handed the performer's own sections** (`AudiencePageReader`, `AudienceFrameSource`), drawn
  as they are where its chords are off, with places counted in items. That is why the layer may touch neither. It
  follows the performer's page, whose end a note may have moved, but a test holds that nothing private ever reaches
  its frame, chords on and off.
- `SongDrawing` holds the two sides, and takes what it draws on and what it may erase from the picked one.

## Steps

Each lands with its tests, and none is visible to users before step 7.

1. **Places** (done): take the finding of places out of `withMarksMoved`, and add the reworded line for the private side
   alone. Tests for each row of the table, and that what the save of a song's drawings writes stays the same byte for
   byte.
2. **The document** (done): model, format, merge, and its frozen fixture; the local source, the repository, and pruning of
   pictures; the system backup's rules, which the new folders could not do without.
3. **Sync**, in three landings, so that what could harm the libraries there are today lands alone:
   1. (done) Content files' names kept by collection, with nothing of notes in it and nothing changed for a library: the tests there
      are stay as they are, and the planner before and after gives the same plans for random libraries (checked once, not
      kept).
   2. (done) Numbered notes documents and the fold, and the collections that do not count as the library.
   3. The two collections, in the tests alone (see above): the pruning of private pictures held while a run downloads them
      ahead of their documents, the observer's refresh, and the cases in `TwoDeviceSyncTest` and `SyncSimulationTest` (both
      devices adding, one removing while the other adds, a rename there and back, by an older version and by a sender too, a
      killed run, a run failing or a fold made between the download of a copy and of its document, a lost answer, two writes at
      once and two `notes` folders on Drive). The simulated devices run the real fold and pruning, and once all are settled, every item added anywhere and removed nowhere is on every device, every one
      removed is on none, and no song's picture is gone. Thousands of seeds by hand.
      To settle there: a copy whose document is missing must not become it while a run is going (the document may be still to
      come, or both be on their way out after a Delete library elsewhere), and an emptied copy should not go up before the
      document that took its notes, or the folder lacks them until this device's next run.
4. **Library life**: rename, delete and restore (whose pictures the pruning has to spare), Delete library, unfollow, Save a
   copy, and the library's zip and its import.
5. **The page**: the layer, notes and pictures laid out with their lines, and the audience test in the same commit.
6. **The mode**: a stroke put on no line refused where it is made (read back, it is an item of an unknown kind), the two sides, Note and Picture, the strip, the draft, moving between the sides, an undo that puts a removed picture back (its file goes with the removal today), what lost its place;
   every platform, keyboard and screen reader included, at phone width and at 800 × 600. An offscreen test opens the mode in every row of "Where the strip stands", in
   pages and in one column, at 320 dp, on a short window, and at the largest text size, and holds that no line is
   covered, that the page stays where what rests is high enough, and that every line can still be reached and drawn on.
7. **Offered**: the collections joining `LibraryCollections.all`, after one live run per service on the test accounts with a device on the
   released version, the menu entry on followed songs, the Share screen's line, files and PDF, Settings' name for it,
   strings in every language, and the documentation: the root `CLAUDE.md` (drawings on a followed song, what sync
   carries), `ui/drawing`, `ui/state/following`, and `data/CLAUDE.md`.

## Not in it

- Notes seen by some people only, or answered: it would need accounts and a server.
- A private note inside a line, or one per setlist entry (a setlist has its own note on a song's place).
- Private changes to the words or chords of a followed song: that is Save a copy.
