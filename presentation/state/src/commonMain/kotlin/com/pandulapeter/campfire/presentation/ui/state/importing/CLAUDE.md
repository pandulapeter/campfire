<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/state/importing

How files, texts, links, and pages become an import.

## The work

- The import is parked on the import screen and dropped however that screen leaves the back stack.
- **The import's work belongs to the app** (`ImportWork`, a `@Single` on `ApplicationScope`, the one holder Koin builds;
  `ImportController` is its view): the next view model's `startQueue` takes a preparation left behind first and waits
  out a write. A review waiting for the user is not work and goes with its view model. What a batch staged (its
  received or downloaded archive and the files unpacked from it, `ImportRequest.stagedFiles`) is deleted once
  it is `finished`, never before, so Try again reads the same staged archive. An Import that finds a
  staged file gone (`StagedFileMissingException`, nothing written) turns into the failure stage, whose Try again reads
  what of the batch and of every batch that joined its review was staged (`ImportRequest.readAgainAfter`) again, the
  joined ones sent back into the queue to join the new review. An archive still being received
  (`ImportedFile.receiving`, see `ui/platform`) is awaited first, as `RECEIVING` with its bytes, and the batch's source
  becomes its staged copy; a Cancel then, or a batch settled before its preparation took it, discards it. One refused
  for space fails with no Try again (`ArchiveNotReceivedException`), there being nothing left to read again.
- **What a batch owes is kept in one place** (`ImportBatches`): `handedOver` once its content is safe (written, in the
  editor's draft, or let go of by the user), which completes `settled`, and `finished` once the queue is done with it.
  The mark the next start says "cut off" by is derived there from those alone; nothing else writes it.

## Text and document imports

- A pasted, dropped, or shared text goes down the import as a `.txt` (`isNewSongFromText`), marked as a page's
  (`ImportedFile.isPageText`) where it is one text, so its page clutter is cropped on the device before it is converted
  (any failure, unreadable weights included, keeps the whole text). Several shared texts are not cropped. One text is
  read with the import screen's loading stage up, since the crop takes seconds on a phone, kept up at least half a
  second so that its editor never replaces it mid-slide. One song the library does not hold (a taken name included) opens
  the editor on it, unwritten (`EditorSession.openNewSongEditor`), read only mode too when shared, with a snackbar
  saying how the text was read (chords over lyrics, ChordPro, lyrics only, or an ABC tune's or block's notation kept),
  and **Use the whole page** where the crop left lines out; one the library holds is opened; anything else (several ABC
  tunes among them) is the ordinary review. Both drafts declaring no key are given the one song details would infer
  (`withInferredKey`, `writtenKeyOfText`), where the chords make one clear: the key of the chords as written, so over a
  `{capo}` the shapes', as a typed `{key}` is.
- The editor waits, as the import screen does (`ImportReportState.awaitNothingInTheWay`), for any open dialog, unsaved
  editor text, and the onboarding; replaces an editor with nothing unsaved; and holds the queue until no editor is left,
  so texts arriving together (an iOS inbox drained at once) open one after another.
- A paste, and a drop on Android and the desktop, is read with its HTML flavour too, and is that HTML's chord sheet
  where it draws chords the plain text lost (`pastedText`, `:libs:chord-sheet`'s `ChordSheetHtml`), else the text as it
  is. The web never falls back on `readText()` after a refused `read()`, which would ask twice; iOS reads in a single
  `items` access, since each access may ask Allow Paste.
- A share's subject (a page title) fills in, selected, the title the text does not declare, and the artist only from
  `<title> Chords by <artist>` (`:libs:chord-sheet`'s `PageTitle.of`): a bare " by " or a dash is never split. A cropped
  page's own title and artist lines, read by the same rule (`SongEntry.pageTitle` / `pageArtist`), come first, field by
  field (`pageHeaderOver`); Use the whole page, which keeps those lines, gets only the subject's.
- A blank, links-only (an address, alone or beside a one-line title), or over-8 MB paste or share is a snackbar before
  anything is prepared, except that a blank share goes to the import, reported as skipped; several shared texts are one
  import.
- **A shared link is read once on the device when the switch allows it**: a text that is one page's address
  (`pageAddressIn`: alone, or among at most three short lines of a call to action or a title; never Campfire's own
  site) is `ImportSource.Page`, read by `LoadPageUseCase` with the import screen's loading stage up, then cropped and
  converted as a pasted page, titled by the share's subject, else the page's title. A page that never arrived (no
  network, a host not answering, nothing drawn in time) is the failure stage's `PAGE_UNREACHABLE` sentence (check the
  connection); one not read otherwise (a bot check, an empty page), or one the page model finds no song on (asked before
  conversion; a model that cannot run throws, and the page is converted whole), is `PAGE_NOT_READ`'s (open it in the
  browser, bring the page itself); both with Try again, which reads it again. With Pages from links off it is the
  links-only snackbar.
- **Every page left unread is brought over by hand** in one sheet (`DialogType.PageLink`): where the platform cannot
  read pages (the web, a desktop without WebView2 or WebKitGTK) a pasted, dropped, or shared address opens it at once,
  and both page failures offer it under their sentence. Open the page (the system browser, a new tab on the web), select
  everything and copy it, then Paste (or Ctrl / Cmd + V in the sheet), which makes the song as a pasted page
  (`PastedSongController.newSongFromCopiedPage`); a clipboard still holding an address keeps the sheet up with a
  sentence, and a paste over the failure closes that import screen first, since a text waits behind a failure on
  screen. Only the web also offers the app (the website's downloads), which reads the song from the link alone.
- A text that is one Campfire link and nothing else (`sharedLinkIn`) is that link's import; a link beside other words
  stays text. Every way ends in `ImportController.importSharedLink`: a newer version's link is a snackbar, any other is
  downloaded from the address `SharedLink.Readable.downloadUrl` builds (never one the text names) and reviewed, unless
  the library holds all of it as it is: one song is then opened, one setlist scrolled to (`librarySetlist`), and a
  snackbar says it is already there.
- **An import that is one setlist opens it** (`itemToOpen`), from a link or files, whatever screen it was started from:
  the only setlist of a batch with no songs but its own, never the demo library's, nor once the import screen was left
  while writing. A result with something left out stays up, and is left to the setlist.
- **Only what the app itself offers is written with no review** (`ImportRequest.isOffer`: What's new's card, never a link
  that arrived): its contents are Campfire's own and asked for by name. A taken name still brings the review up.
- What the review chose is written by `ApplyImportUseCase`, with what it records for the demo and each shared link;
  the link's trust rule (`sharedLinkChoices`) is `:data:model`'s.
- Summaries report unreadable documents separately and append the number of converted songs actually written.
- **Loose files find their songs** (`LooseSongFiles`, `domain/implementation`): a batch that only puts back files the
  library's songs were missing is written with no review, there being nothing to tick (`isInLibrary`).
- Pictures arriving alone (`ImportPlan.imageFiles`, nothing else in the batch, read behind no screen) are one new song
  in the editor (`pictureSong`): titled by the first file's name, a directive per picture in order, each kept as a draft
  picture as the editor opens, a refused one said why (none kept, no editor), one over 40 MB among them (unread, so an
  oversized name, never a review for it). A picture no song names beside anything else, or
  with the songs off, is reported as skipped. A review row counts the pictures its song brings and the ones it names but
  leaves out.
