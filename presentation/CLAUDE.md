<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation

The UI's shell, the thin per-platform shells, and (in the modules below it) the rest of the UI. Every module of it
depends on `:domain:api` and `:libs:chordpro`, never on repositories or local sources.

- **Shells** (the `ui` package of each platform source set) only do what common Compose cannot; anything non-trivial
  belongs in `commonMain` (`expect`/`actual`, `:presentation:foundation`'s `ui/platform/`). Each provides `LocalFilePicker` (on Android and iOS
  with the photo library too), a `Flow` of files the OS handed over ("open with", share), and drops; Android's also
  shared texts, iOS's the share extension's `InboxShare`s.

## Modules

`:presentation` is the shell: the `ui` package itself (`CampfireApp`, `CampfireScreens`, the view model, the holders
each screen gets) and `chrome`, on top of the shared modules and one module per feature. The shared modules, each
depending on the one before it (`api`, so a module sees all of them below it): `resources`, `foundation`,
`design-system`, `state`, `music`, and `song-view` (each module's `CLAUDE.md` says what it holds). `:presentation:testing`
holds what the tests of several modules share. The module graph refuses an import up that order or from one feature
into another; `.github/scripts/check_layers.py` keeps what the graph cannot say: each package lives in one module, and
only the shell's `ui` package takes the view model.

**A feature** is `presentation/feature/<name>` (`:presentation:feature:<name>`, dashed), applying
`campfire-presentation`, which hands it the shared modules through `song-view` and fails a dependency on another feature
or on the shell. Its packages keep their names. Its destination's entry file (`*Screen.kt` directly in
`ui.screens.<a>`, or `ExportHost.kt`) takes its screen's `*Holders`, which the shell's `ui/ScreenHolders.kt` builds from
the view model, and the shell registers it in `CampfireScreens` and depends on the module; a feature opens another by
its destination. A feature with Koin definitions has a `@Module @ComponentScan` object of its own, named in `:app:di`.
Its tests sit in it; a test that drives the shell or two features sits in the shell. Its `CLAUDE.md` says what it holds;
its packages keep theirs.

## Text and document imports

- A pasted, dropped, or shared text goes down the import as a `.txt` (`isNewSongFromText`), marked as a page's
  (`ImportedFile.isPageText`) where it is one text, so its page clutter is cropped on the device before it is converted
  (`PageCropperImpl`: two page models, each read once on its first need, off the main thread: `files/page-model-marked.bin`
  for a page that came with its lines' structure marks, `files/page-model.bin` for everything else, and for such a page
  too, its marks left out, where the marked one cannot be read; any failure, unreadable weights included, keeps the whole text; a PDF's or Word file's lines are scored there too, for the converter to crop each
  song). Several shared texts are not cropped. One song the library does not hold (a taken name included) opens the editor on it, unwritten (`EditorSession.openNewSongEditor`), read only mode too when shared,
  with a snackbar saying how the text was read (chords over lyrics, ChordPro, lyrics only, or an ABC tune's or block's
  notation kept), and **Use the whole page** where the crop left lines out; one the library holds is opened; anything
  else (several ABC tunes among them) is the ordinary review. Both drafts declaring no key are given the one song details
  would infer (`withInferredKey`, `writtenKeyOfText`), where the chords make one clear: the key of the chords as written,
  so over a `{capo}` the shapes', as a typed `{key}` is.
- The editor waits, as the import screen does (`ImportReportState.awaitNothingInTheWay`), for any open dialog, unsaved
  editor text, and the onboarding; replaces an editor with nothing unsaved; and holds the queue until no editor is left,
  so texts arriving together (an iOS inbox drained at once) open one after another.
- A paste, and a drop on Android and the desktop, is read with its HTML flavour too, and is that HTML's chord sheet
  where it draws chords the plain text lost (`pastedText`, `:libs:chord-sheet`'s `ChordSheetHtml`), else the text as it
  is. The web's Paste button reads `clipboard.read()` (`readText()` only where there is no `read()`, never after a
  refused one, which would ask twice); iOS reads `public.html` or Safari's web archive in a single `items` access, since
  each access may ask Allow Paste.
- A share's subject (a page title) fills in, selected, the title the text does not declare, and the artist only from
  `<title> Chords by <artist>` (`:libs:chord-sheet`'s `PageTitle.of`): a bare " by " or a dash is never split. A cropped
  page's own title and artist lines, read by the same rule (`SongEntry.pageTitle` / `pageArtist`), come first, field by
  field (`pageHeaderOver`); Use the whole page, which keeps those lines, gets only the subject's.
- A blank, links-only (an address, alone or beside a one-line title), or over-8 MB paste or share is a snackbar before
  anything is prepared, except that a blank share goes to the import, reported as skipped; several shared texts are one
  import.
- **A shared link is read once on the device when the switch allows it**: a text that is one page's address
  (`pageAddressIn`: alone, or among at most three short lines of a call to action or a title; never Campfire's own
  site) is `ImportSource.Page`, read by `LoadPageUseCase` (an offscreen web view, `PageSource`) with the import screen's
  loading stage up ("Reading the page…", Cancel), then cropped and converted as a pasted page (but with its lines'
  structure marks, `LoadedPage.Read.marks`, as a Safari page shared on iOS has too), titled by the share's
  subject, else the page's title; its song's editor takes the loading screen's place. A page that never arrived (no
  network, a host not answering, nothing drawn in time) is the failure stage's `PAGE_UNREACHABLE` sentence (check the
  connection); one not read otherwise (a bot check, an empty page), or one the page model finds no song on (asked before
  conversion; a model that cannot run throws, and the page is converted whole), is `PAGE_NOT_READ`'s (open it in the
  browser, bring the page itself); both with Try again, which reads it again. With Pages from links off it is the
  links-only snackbar as before.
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
- What the review chose is written by `ApplyImportUseCase`, with what it records for the demo and each shared link;
  the link's trust rule (`sharedLinkChoices`) is `:data:model`'s.
- Summaries report unreadable documents separately and append the number of converted songs actually written.
- Pictures arriving alone (`ImportPlan.imageFiles`, nothing else in the batch, read behind no screen) are one new song
  in the editor (`pictureSong`): titled by the first file's name, a directive per picture in order, each kept as a draft
  picture as the editor opens, a refused one said why (none kept, no editor), one over 40 MB among them (unread, so an
  oversized name, never a review for it). A picture beside anything else, or with
  the songs off, is reported as skipped. A review row counts the pictures its song brings and the ones it names but
  leaves out.
