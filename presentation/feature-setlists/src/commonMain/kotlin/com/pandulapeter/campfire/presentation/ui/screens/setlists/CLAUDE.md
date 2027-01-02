<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/setlists

## The screen

- Setlists are listed whenever any exist, an empty library included; the library's empty state belongs to the songs
  screen. A screen whose every setlist is archived says so, rather than claiming there are none.
- The include-archived toggle sits at the end of the list, only while one is archived, off by default.
- The summary under the header row: the countdown, the running time ("… running time", not to be read as the start
  time), then the description; the countdown turns over at midnight on a screen left open. In a short window (a
  search's keyboard counted) the description starts at two lines and opens on a tap, or four lines push the first song
  out of sight.
- The archived icon fades with the archiving.
- Ctrl / Cmd + S shares or exports the setlist the screen is about (`ListedSetlists.shortcutSetlist`): the one being
  reordered, else the open one; with none open it does nothing, and only that one's menu entry names it.
- "New setlist" opens the song picker right after creating, only if nothing else was opened meanwhile and the library
  has songs.
- A search sends the list to the top when the list narrowed by it arrives (the folded query travels with the setlists),
  so the screen never reads the field's text.
- An import that is one setlist, or finds it in the library as it is, brings that setlist to the top (`SetlistRevealEffect`): the
  reorder mode and the search end and an archived one's toggle turns on first; a screen already on top scrolls, one
  arriving starts there.

## One setlist open at a time

- The rest fold to their header, countdown, and running time (the description folds with the songs). A header's click
  (its summary's too, one row with it, sharing its press) opens its setlist and folds the open one, or folds its own,
  leaving none open (`SetlistFolding`); on the open one scrolled into, it goes to the setlist's top first, and folds
  only from there, its chevron gone meanwhile. Staged so that nothing moves over a song still drawn (the headers and summaries
  are transparent): the songs fade where they stand, then leave as the new ones take their room invisibly, in one glide
  of everything else, headers too; then the new ones fade in as the header scrolls up. A fold that would clamp a
  scrolled list holds room after its end, only as much as it needs (so the fast scroller holds still).
- Which is open is one device's view: `SetlistsController.setlistExpansion`, in the saved state as the
  list's position is, never in the file.
  Until one is chosen the first listed is. A chosen one the search or the archive filter hides leaves none open, never a
  guess, and is open again once listed (`ListedSetlists.openSetlistFileName`).
- Always open, with no chevron and the click scrolling to it: a setlist listed alone, and the one being reordered (open
  after Done too). Read only mode folds as any other.
- Opened for the user: a new setlist (behind its song picker), one revealed by an import, one entering reorder
  mode, and one a search narrows the list to, which stays open once the search is closed or widened; an edit renaming
  the open one keeps it open.

## Rows are dragged only in reorder mode

- For a non-archived setlist of 2+ rows, a break being one. While on, the screen shows that setlist alone (scrolled to its header first,
  with temporary room after the list so one near the end gets there).
- It ends on Done, Back / Escape / web Back (its own history entry there), leaving the screen, performance mode, the
  setlist dropping below two rows or being archived or deleted, and opening Edit, Duplicate, or Export: editing may
  rename the file the mode is keyed by.
- Remove from setlist uses a list-minus icon, not the bin (the song stays in the library).
- A song opened from a setlist keeps that setlist's box disabled in Choose setlists: unticking it would pull the screen
  out from under the reader.
- The screen keeps the dragged order until the library agrees, or the write fails, is refused, or the setlist is
  archived, so nothing snaps back mid-write. One write at the end deals the dragged songs back into the slots they held,
  so an entry that reached the file meanwhile keeps its place; a write per move would make quick drags jump. Move up /
  down are the same single write.
- Other setlists' rows are not drop targets: the reorderable state locks after each move until the list answers, and a
  cross-setlist move is never answered, freezing the drag. Rows are `ReorderableItem` only in reorder mode: it is too
  costly for every row.

## Breaks and notes

- **A break is a row like a song's**: dragged by its handle or a long press, moved by its menu, and written in the same
  single write. Every order of the rows goes through `SetlistItem` ids, never song names alone, or a break is lost or
  left behind as the songs around it move.
- It takes the grid's whole width and no number: the songs are numbered across it, as the pager bar numbers them.
- Removing one asks nothing, as the message offers it back; a song taken out leaves its breaks where they stood.
- A note is of the song's place in the setlist, never of the song, and travels with the file to whoever it is shared with
  (the owner's).

## An archived setlist is read only

- Only unarchive, duplicate (the copy is not archived), export, and delete. The view model enforces it too, checking the
  archived state inside the serialized update; `updateSetlist` stays open, since unarchiving goes through it.
- Edit writes only the details the sheet changed; a setlist gone by the time Edit or Duplicate is saved is reported as
  failed, not recreated.
- A song opened from it reads like performance mode (only Edit and Export in its menu).

## Setlist files

- A setlist shows every song it names whatever the filters hide (`songLookup`, `ui/state`).
- Archived, description, date, and countdown are fields of the file (not preferences), so they travel through export,
  import, and sync. Every setlist has a date (`data/repository/implementation/CLAUDE.md`).
- The countdown (off by default) is the only place the date shows outside the sheet, so the only way in performance
  mode. A tap on it opens the calendar alone (writing only the day), outside read only mode and on a setlist not
  archived; its pressed pill is drawn in an outset, so the label stands where it would without it. The running time
  sums the songs' `{duration}`s, a song writing none counting its backing's length (`Song.shownDuration`) unmarked, as
  the rows show it (`+` where some have neither), **and the breaks' lengths** (the owner's: how long the evening is). The
  sets' own times leave the breaks out, and show only where there are several, each with a known time. A break without a
  length never makes either a minimum.
- Sorting by date puts the latest day first, same-day setlists by title.
- An entry finds its song by identity (case and Unicode form folded): the app reads every setlist with its entries
  respelt as the library's files (`state/SetlistSpellings.kt`), and every write finds the entry by identity in the
  file, whose spelling stays.
