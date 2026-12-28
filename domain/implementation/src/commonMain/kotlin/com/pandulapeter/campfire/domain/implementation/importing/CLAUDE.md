<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# domain/implementation/importing

### Preparing

- A loose file goes through `ArchiveRepository.songsIn` first: another app's document of songs (JSON, OpenSong, OpenLyrics,
  `.onsong`, ChordPro Manager's `.cpm`), a MusicXML score (`.musicxml`, or `.xml` by its root), or an ABC file (`.abc`,
  or text that reads as ABC) is those songs (an OpenSong set its setlist), before a setlist is tried or an unknown name
  skipped.
- A file under an unknown name whose bytes read as text (`isPlainTextByContent`) is a song only with
  `ChordSheetStructure.hasSongStructure`, else reported skipped. In a bytes-only archive such an entry, and a `.txt`,
  count toward the gate only with structure (a `.txt` also when too large), so an e-book or a licence stays one skipped
  file. One known only by its bytes that holds nothing importable is reported as the one unsupported file it was, since
  OpenDocument files, e-books, and spreadsheets are zips too; a bare `.json` does not count (inside another app's
  container it is that app's configuration).
- Each song is named by `SongRepository.importFileName` from its own header. The arrival name is only a fallback
  *title* (and a match for a library file of exactly that name with the same text: exports carry library names).
- The planner raises one conflict per library file and leaves numbering to the write. A song arriving as a numbered
  sibling of its header's name that the library lists (`x_2.cho`) is held against that file, so a backup restored with
  Replace goes back onto the files it came from; a hand-named loose `x_2.cho` then asks too. Setlists likewise by
  their titles, but never against one whose own title ends in the number (`Route 66`). Recorded names are the
  library's own spellings (case / Unicode form), so no setlist points at a name the song list lacks.
- **Songs of one archive with the same text are one song, unless a setlist of that archive names several of them**
  (`SongCopies`): a setlist names a file once, so a song played twice in a set is a copy of its file. Such copies are
  matched with as many library files, or written numbered, and a second import finds them all there.
- Songs compare by text, setlists by fields, never by stored document. An undated setlist file is compared without
  date or countdown (parsing gives it today; a replacement keeps the library's), so re-importing the demo setlist finds
  it unchanged. Setlist entries compare as they will be written, resolved first among songs of the same picked file
  (`SongEntry.origin`), since names are unique only within an archive.
- A setlist naming songs only by title (OpenSong) points each at a batch song of that title, else a library song's,
  else leaves it missing. The library is read only for such a setlist.
- An archive reaches the preparation staged and goes to the streaming unpack; the received archive stays with its
  request for Try again. An archive that cannot be opened (damaged, cut off, or with nothing but entries protected by a
  password), nested ones too, is reported as that (`UNOPENED_ARCHIVE`), never as unsupported; one past the entry or
  directory caps (`ArchiveLimitException`) or a text past `ChordSheetLimits` as too large; a file or entry that is there but could not be read (no
  permission, a cloud file offline, damaged) as `UNREADABLE_FILE`;
  a setlist in a later version's format as `NEWER_VERSION`, which asks for an update; lack of space and past 4 GB without ZIP64 end the preparation.
- **Pictures** (`IncomingImages`): a song's `src` values are rewritten to the library names of the pictures it brings
  when it is planned, so the review, the duplicate check, and the write all see the text the song will have; that is the
  one change an import makes to a song's text. A picture missing, too large, or refused leaves its directive as it
  arrived. A file chosen on its own that is a picture by its bytes is `ImportPlan.imageFiles`, never a song; one left
  unread for its size is oversized.
- **Attachments** go the same way: read from the archive only for a song naming them (never read as a document of its
  own, nor is any entry a song takes). One missing, too large, or of a refused type keeps its line as it arrived, so
  sync can bring the file later; the review counts brought and left-out attachments apart from pictures. A file a song
  both shows and attaches is read once, as a picture.
- **Pictures by address** (only with their switch on) are downloaded as the batch is prepared, never re-encoded, and
  written only on Import. One that brings nothing is left out unreported, its directive kept.
- Plain text (a `.txt`, so every paste and share) is first asked `AbcText.isAbc`: ABC is one song per tune, since the
  converter would read its note groups (`[CEG]`) as chords; ChordPro holding an ABC block is no ABC. Of a page the app
  read (`pageMarks`), the tunes among its lines are the songs (`AbcTunes.among`), unless those lines are a song
  themselves; a paste keeps every word beside its tune. ChordPro extensions never go through the converter. A page's
  text (a paste, a drop, or a one-text share; never a file) is cropped first by the page model, by the marked model only
  where the marks count the text's lines. ChordPro is cropped only from a page the app read by its address
  (`pageMarks`), and only before and after its song. No song, a crop keeping everything, one the converter finds nothing
  in, or a failure converts the whole text, and so does one leaving out only the lines over the song the whole text's
  header reads, where it finds no other title. The converter's own header reading wins, except where the title it reads,
  declared by no label, is what the model names the artist beside a title of its own: of two bare lines the converter
  only guesses which is which. There, and where it reads no title, the crop is converted again guessing no title (which
  could then only be a lyric). Where both name the same title and the converter read no artist, the model's is
  suggested; and where it names none, a line left out right under the title is still the artist if the converter reads
  it so and the model hardly takes it for clutter, whatever else the crop leaves out. The page's own title and its lines
  left out settle what the heading runs together or puts the other way round (`PageTitle.witnessed`, `ordered`). A line
  set apart over the song that the page's own title sets apart too (`PageTitleLines`) names it only where no title or no
  artist was read, or where the title read stands on smaller lines and shares no word with it: anywhere else the model's
  line is right more often. Over both stands the song the page's own data for search engines states (JSON-LD,
  `PageStatedTitle`), where its own title names it too, since a page states the songs it links to the same way; `og:title`
  is not read, as it only repeats the page's title or holds an address's words. No site's words are listed for it. A tempo
  beside the song is its own only over a strumming pattern's beats (`PageStrumming`): elsewhere it is a player's
  default. No readable text is `UNREADABLE_DOCUMENT`, not unsupported, and an encrypted PDF `PROTECTED_DOCUMENT`.
- A PDF or Word document's lines are scored by the same `PageCropper`'s plain model (`PageDocumentCrop`), and the
  converter crops each of its songs by them; no model or a failure converts it whole. Its review offers no whole page.
- All incoming songs are prettified after conversion, splitting, and notation normalization. No origin info survives in
  the library.
- **Styles** are planned by the style they hold: a name the library gives another style is a conflict, raised once
  per library file. A `.style` entry is read by its name, never sniffed as a song.

### Applying

- A plan is held against the library as prepared. Only two things are re-checked at write time: setlists are
  re-planned on the names songs actually got (`ImportPlanner.replanSetlists`), and an identical song whose library file
  sync deleted meanwhile is written after all, unless it is listed only to get its files back (`isRestoringFiles`): that
  one stays deleted, its files unstored and unreported. A replacement is not re-checked: the user confirmed it by name.
- Everything is written inside one `ImageRepository.withImagesKept`, each song's pictures just before it and the songs
  adopted before the block ends, so no prune falls between a picture and its song. Inside it, before anything is
  written, every staged file the plan names must still be there whole (`ImportStagingRepository.isIntact`), else
  `StagedFileMissingException` with nothing written. Past `MAX_STAGED_BYTES_PER_HOLD` the block is let go of after a
  song, the songs written so far adopted first, and taken again: on the web a move writes the file, and sync's
  deletions and Save wait for the block. An import of files in memory stays one block. A picture whose planned
  name a different one took meanwhile is stored under a longer one, which the written text names. An identical song
  stores its pictures too: a library restored without them (Android's backup leaves them out) gets them back.
- Songs before setlists. A disregarded duplicate maps to the library copy; a renamed collision (`x_2.cho`) makes the
  setlist naming it a different setlist, numbered rather than disregarded. A setlist that becomes a conflict only at
  re-plan is written numbered (no choice was offered), unless unticked; so is one whose conflict is by then about another library file.
- An unticked entry is left alone with its repeats; a new song left out is still pointed at by its batch's setlists
  under its arrival name (shown as missing). Identical entries are disregarded whatever the choices say.
- The result lists songs naming files the batch left out (`songsWithFilesLeftOut`, the review's counts); what the
  batch wrote is never also a duplicate.
- Styles are written last (`ImportStyles`, from `ApplyImportUseCaseImpl`), by the songs' rules, nothing after a
  failure; nothing points at a style, so its plan is never redone at write time.
- A write failure stops before any dependent setlist. What was written is adopted in one change (`adoptImported`, also
  after failure or cancellation), from the models built, not by rescanning.
- `ApplyImportUseCaseImpl` writes the plan and then its records (the demo's names, each shared link's) whole, even for a
  cancelled caller. A link's review starts on Replace only for names that link wrote here (`SharedLinkChoices.kt` in
  `:data:model`), never for the recipient's own songs.
