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

## Bugs

- **Typing in long songs on the web**: letters can change places on slow computers, as they also did before 6.1.0: a
  regression of Compose 1.13, reported and reproduced there (CMP-11260, CMP-11268, CMP-11238). Not to be worked around
  any further: it waits for a Compose release that fixes it, which then lets the page's own scripts go
  (`app/web/CLAUDE.md`). Safari on a Mac and on an iPhone (simulator) keeps every letter, line break, and Backspace in
  order in a song of 2,000 lines.
- **An iPhone's suggestions and autocorrection on the web**: a suggestion tapped above the keyboard, or a word iOS
  corrects on a space, stays as it was typed, and what is typed next can land in the wrong place, inside a chord too.
  A regression of Compose 1.13 (CMP-11034), fixed in 1.14 and not expected in 1.13.1. Not to be worked around: it
  waits for 1.14. Compose also leaves autocorrection on in fields that switch it off (reported as CMP-11299), which
  1.14.0-alpha01 does not change: once corrections apply again, check on that bump that iOS does not rewrite chords and
  directives in the editor.
- **Compose 1.13.1, once it is released**: it fixes a crash on iOS where a text field loses focus with text still being
  composed, as Japanese and Chinese keyboards do (CMP-11242, met by about 1% of another app's users). Take it with the
  Skiko it names; the sibling crash on returning to the app (CMP-11241) waits for 1.14.

## Short-term

- **A first-time-user study of a shared link**: the app met as a bandmate meets it, who opens a link to a setlist or a
  song without having seen Campfire before: from the link through installing or the web app to the review, the first song
  read, and the setlist found again. What confuses them is fixed, or gets an entry here. Best done once shared links can
  be followed (below), as that changes the same path.
- **A language review of the most read screens**: the songs and setlists lists, song details, the editor, the import, and
  Settings read in all 16 languages for wrong, unnatural, or inconsistent wording, and for text cut off where a language
  runs long.

## Long-term

- **Following a shared link**: a setlist or song received by link can be followed instead of imported: the sender's
  changes arrive by themselves, it is marked and read only, and a copy can be saved to the library. The sender sees what
  is shared and that it stays current. One way only: setlists edited together by several people stay out (a second sync
  path). Plan: [followed-links.md](plans/followed-links.md)
- **Undo after deleting a song**: the message after a deletion offers Undo, which brings back the file with its pictures
  and attachments, its place in every setlist (with the key, capo, and tempo set there), and its saved overrides and
  folds. To settle first: a setlist changed since the deletion, a sync run that already carried the deletion to other
  devices, and a shared link, which ends with the deletion (its address cannot return). Until then the confirmation says
  that it cannot be undone. Setlists could follow the same way.
- **Notes and markups on music**: the ability to make notes and markups on a song's music.
- **External monitor support**: an audience screen (a projector, a TV, or a monitor) showing the song in big text,
  with the app as the controller. Plan: [audience-screen.md](plans/audience-screen.md)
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
