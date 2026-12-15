<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Roadmap

What's planned for Campfire, grouped by area.

## Top priority

- **A library exported on Windows cannot be opened** (Microsoft Store build, reported in
  [issue 27](https://github.com/pandulapeter/campfire/issues/27#issuecomment-7741208430)): WinRAR answers "Cannot open
  P:\campfire_library.zip", while the song files copied by hand out of the package's `LocalState` open fine. Not
  reproduced yet, and the cause is a guess. WinRAR's wording suggests Windows refused the file rather than that the zip
  is damaged (`ZipWriter` encrypts nothing).
  - Suspect: `putAt` in `FilePicker.desktop.kt` (`:presentation:foundation`) puts the archive in place with
    `Files.move` from the exports folder, inside `LocalState` in the Store build. A move keeps the source's permissions
    (Java is believed to copy them to another volume too), and perhaps its EFS encryption, instead of taking the
    target folder's. Against it: the user can read the other files of `LocalState`.
  - Reproduce first, with the Store build: export the library to the system drive and to another volume, try Explorer
    and WinRAR, and compare `icacls` and `cipher /c` of the zip with those of a file created beside it. If both open,
    the reporter's `P:` drive may be what matters (its kind is not known).
  - Likely fix, if that confirms it: write the contents into a file newly created at the target, streamed rather than
    held in memory, then delete the temporary one. Keep what `saveFile` does now: replacing an existing file, and
    falling back to the name as typed where the extended one cannot be created (the Mac App Store's sandbox). Every
    export saved from a temporary file takes this path, not only the library's.

## In progress 
- **The page model's retrain with Persian songs**: its corpus is ready, and the training runs on the owner's Mac, never in
  CI. Plan: [page-model-persian-retrain.md](plans/page-model-persian-retrain.md)

## Short-term

- Add ability to make notes / markups on music
- **External monitor support**: an audience screen (a projector, a TV, or a monitor) showing the song in big text,
  with the app as the controller. Plan: [audience-screen.md](plans/audience-screen.md)

## Long-term

- **Importing sheet music from MusicXML** (`.musicxml` and `.mxl`, which every notation app exports) as a song with
  its notation and, where the score has lyrics, a chord sheet of its verses; PDF sheet music stays out (it needs OMR).
  Plan: [musicxml-import.md](plans/musicxml-import.md)
- **Multi-cursor support in the editor**: multiple carets and column selection.
  Plan: [multi-caret-editor.md](plans/multi-caret-editor.md)
- **The sync engine as a library**: sync, its providers, and the storage they need moved into
  app-agnostic `:libs:sync:*` modules, so later apps (a diary, a notes app) could share it and a new provider would be
  one library module. Parked until a second app is being built.
  Plan: [sync-library-extraction.md](plans/sync-library-extraction.md)
- **An MCP server for a song's backing** (desktop only, off until switched on): the user's own assistant lists and
  reads songs, checks a text with the app's reader, and writes a backing, never a lyric line; what the `song-backing`
  skill does, without the repository. The running app serves it over the single-instance channel, and its own
  executable started with `--mcp` relays stdio to it. Starts with a spike answering `initialize` from Claude Desktop
  in the Mac App Store sandbox and from the MSIX: where the sandboxed one fails, it is not worth building.
