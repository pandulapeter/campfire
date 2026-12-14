<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/settings

Seven tabs under a tab row scrolling under the insets to the window's edges (the insets pad its ends) while the page
is at most `SETTINGS_TAB_ROW_MAX_WIDTH` + `SETTINGS_CATEGORY_PANE_WIDTH` wide (`settingsPage/PageWidthLayout.kt`), else
a category pane beside the selected page, each category with its icon (the Preferences' pages' own for theirs); the
layouts crossfade across the breakpoint, as do the wide layout's pages.

## Tab contents

- **General**, **Song**, **Chords**, **Metronome**, **Backing**: the Preferences' pages (`ui/preferences/CLAUDE.md`),
  each the same component and name as in the Preferences sheet, so Settings has one tab row and nothing nested. General
  (`SettingsTab.HOME`) is what the screen opens on, read only mode its first row. Song goes with the songs, Metronome
  once neither the metronome nor the backing tracks are on (a backing's click is set up there), Backing with the
  backing tracks (`settingsTabs`, tested); `settings/preferences` and `settings/songs` addresses open General and Song,
  and `settings/sharing` (a former tab's address) opens Library.
- Set up Campfire again leads About's Help.
- **Library**: Sync, Import / export, Shared links, then On this device, last since its rows can't be undone (Import /
  export comes before a shared links list that can grow long). Deleting the library wants `DELETE` typed in every
  language (into a capitalizing field). Its row's size is songs, setlists, styles, and `library/files` (listed, never
  read; pictures by `IMAGE_EXTENSIONS`, the rest attachments), with a line naming the parts once two take up space; its
  title counts styles only where there are any, and styles that could not be read count as none (`librarySummaryOf`).
- **Shared links** (in Library, before On this device): there only while an account is connected, Sync being where one
  is connected. Stages crossfade, except the list arriving over "Nothing shared yet". The Library tab settling into view
  (not being composed by the pager) reads the account's list once per visit; the mirror shows meanwhile and offline,
  saying so once a read fails. A row being stopped (every row, for Stop sharing everything) fades, its menu
  crossfading into a progress indicator until it shrinks in place, or back with a snackbar saying why where the stop
  fails. Stop sharing everything is the section's last row. A working share's line adds how many
  attachments its copy left out for their size (`leftOutAttachmentsText`, as the export screen says it).
- **About**: Help starts with Keyboard shortcuts on a desktop or web build, elsewhere only while a keyboard is attached.
- **Features**: a Screens group with one switch per tab in the navigation's order, an Extras group for the parts of the
  songs that are no screen (Random picks, Attachments), then an Online group, so the switches that make requests are
  found together (below); Pages from links is left out where the platform cannot read a page (the web, a desktop without
  WebView2 or WebKitGTK).

## Layout invariants

- No app bar; everything start-aligned. **Tabs stay flat**, no divider: pages fade into them; the tab row has no fade at
  its ends.
- The pressed tab's name lights at once; **the indicator follows the pages**, so swipe, press, and predictive back move
  it identically.
- **Each page is one column**, capped at `THEME_COLOR_CHOICE_WIDTH`, at every width: two columns made tabs look unlike
  each other and change with window width. Sections may sit side by side (`ui/settingsPage/`).
- Every section is titled, has no background, and no tab uses a card.
- A `verticalScroll`, not a lazy list: **every row is first composed in its current state**; rows that come and go use
  `AnimatedSettingsRow`, which keeps the last value while leaving. Controls that don't fit a row's end are a
  `SettingsSubsection`.
- Sync waiting for the user (a deletion question, another device's move notice, or a failed connection still stored:
  `isWaitingForUser`, `ui/sync`) puts a dot on the Library tab instead of opening it, and on Settings' navigation item
  (`ui/chrome`), read through a flow of its own so per-file progress doesn't recompose the screen.

## Navigation and scroll

- The tab and each page's scroll last the session (the tab is a state, since the web address names it), so Settings
  reopens where it was left; the tab row slides to the open tab on first layout. Only a press of its own item scrolls to
  the top, then goes to General.
- Back from any other tab goes to General first: `navigateBack` for Escape, a screen-owned `NavigationBackHandler` for
  gestures and browser Back, so predictive back previews General (one pager scroll for the whole gesture; the wide
  layout seeks a `SeekableTransitionState`).
- A wheel or trackpad scroll that runs mostly vertically stays in its page (`holdingVerticalWheelScrolls`): one the page
  cannot use, at its end, would reach the pager, which turns pages by a trackpad swipe's sideways drift.
- Scroll-to-top requests are collected with **`collectLatest`**: a touch interrupting the scroll throws
  `CancellationException`, which would end a plain `collect` and every later press.

## Sync

- **No action takes another's place as its state changes** (a double tap's second half would hit the opposite action):
  "Sync now" stays, disabled during a run, "Stop syncing" appears under it, a connection failure's reason sits under
  Connect. A run's progress takes the status line under the account, not a row of its own. Connecting keeps a row per
  service where its Connect was (the one connecting says so, the others' Connect disabled), Cancel under them all; the
  onboarding's Sync page does the same.
- **One Connect row per service the build offers** (Dropbox, then Google Drive), with no description (Drive's O2 caveat
  is the support page's). Connected, the row names the service with the
  account ("Connected to Dropbox as …"), in every build, as the Disconnect confirmation does. A failed connection is
  drawn as the invitation with the reason. While its credentials are stored (`ConnectionFailed.isStored`) it offers
  only the failed service (`providersToConnect`, `ui/sync`) and, with two services, Disconnect, which forgets them and
  brings the other row back: switching is Disconnect, then Connect. It asks the connected Disconnect's confirmation,
  naming only the service and offering neither a stop of the shares it cannot reach nor a move, whose note would go
  up with the refused credentials. A first connection that failed stored
  nothing, so every service is offered and there is no Disconnect. Connecting is left through Cancel whether or not the
  attempt still runs (on the web it never does).
- A disconnect still going after its confirmation closed (a move's note waits on the network) says "Disconnecting…" on
  the status line, and the rows acting on the account, and a failed connection's Connect rows, are disabled until it
  ends (`SyncController.isDisconnecting`): a connection started meanwhile would be forgotten by it.
- A build with no key says so instead of offering a button that can't work.
- A finished run shows how long ago (recomputed when the words would change), never a count of what moved.
- Another device's move shows under the account with its day and "Keep syncing here" (`LibraryMovedSettings`). The
  Disconnect confirmation offers "Move to another service", and a sentence saying what it does, only where the build
  has a second service; the notice shows in every build, since a
  device that cannot connect the new service must still be told. While anything is shared the confirmation offers to
  stop sharing everything first: the disconnect then waits for every stop, and does not happen where one fails.

## About

- The app says nothing about the other builds but where to find them: "Website" first opens campfire-songbook.com
  itself; "Every version of Campfire" links to its `#download`, which can change without a release. **The website** is
  downloads, support, and privacy policy; **GitHub** the source and issue tracker, after it.
- A null `Distribution.listingUrl` means not on that store yet. The store is the one of the platform the app **runs**
  on (a hand-built Mac build is still a Mac build); it decides the one "Rate Campfire" row (absent on Linux, the web,
  and with no listing) and donations (never on Apple platforms, guideline 3.1.1). The row says *rate*, never *install*:
  a second copy would have its own library.
- "Share Campfire" sends the website's address, never a listing, only where the platform shares (elsewhere it would
  repeat the download row). Never rewarded (Apple 3.2.2, Play's incentivized installs).
- **Check for updates** (`UpdateCheckListItem`, after the version row; `ui/update`) only where the check can send and
  its switch is on. It sends the day's request at once, never a second one on a day that had an answer (the owner's
  ruling: the check stays one request per installation and day), saying that answer instead; a newer version known is
  named, Later or not, and the row opens the build's store page.
- Every About row has a description and a leading icon, none a trailing mark.
- The log row (Help, last) is named for what it does here (email, share, or save) and opens the confirmation that
  carries the privacy warning.

## What each Feature takes

Features (Settings → Features):

- **Songs** (`areSongsEnabled`, Settings only, never the onboarding): takes the Songs and Setlists tabs, every song and
  editor screen, and paste (a dropped text too); disables the Setlists, Attachments, Online song details, Cover art,
  Pictures from links, and Pages from links rows. Imports still happen, always through the review and under a warning
  atop it (as do setlists with Setlists off, `ImportFeatureWarning`), but no preview or editor starts
  (`ImportController`'s `areSongsEnabled`).
- **Random picks** (`isRandomPicksEnabled`, disabled with the songs off): also answers the question under them.
- **Metronome**: its tab, a song's tempo chip and Tempo sheet, the M and T keys, and tempo and time wherever a song is
  read. The Song page's Dock section takes the song's part alone (`isDockMetronomeEnabled`, device-local), and its Tuner
  (`isDockTunerEnabled`) moves the tuner between the dock's instrument card and the song's menu.
- **Backing tracks** (`areBackingTracksEnabled`, after Tuner): the Backing screen, the Backing page (count-in and
  mixer, `ui/backing`'s `BackingSection`), and the backing on the editor's Visual pane, which stays
  (`ui/screens/songEditor`).
- **Tuner**: its tab and the sheet's entry, song details' (the dock's card, the menu, U), and with them every way to ask
  for the microphone.
- **Chords** (`isChordLibraryEnabled`): the Chords tab and the scale sheet's chord rows, whatever songs show.
- **Scales** (`areScalesEnabled`): the Scales tab and the scale sheet, and with them the scale suggestions.
- **Setlists**: their tab and every way into one; files still travel through import, export, and sync. Off with the
  songs too (`FeatureSwitches.areSetlistsEnabled`).
- **Attachments** (`isAttachmentsEnabled`, after Setlists, disabled with the songs off): About the song's Attachments
  group (the editor card's too) and the editor's Attachment button; the files songs name still sync, export, and import.
- **Online song details** (`isSongDetailsLookupEnabled`): the lookup button. **Cover art** (`isCoverArtEnabled`):
  fetching, drawing, and search. **Pictures from links** (`isPictureLinkDownloadEnabled`): an import's downloads of the
  pictures its songs name by address; From a link and a missing picture's Download stay. **Pages from links**
  (`isPageLinkLoadingEnabled`, only where the platform can read a page, `CanLoadPagesUseCase`): a shared or pasted
  page's address read once on the device (`ui/state/importing`); off, the links-only snackbar.
- **Update check** (`isUpdateCheckEnabled`, the Online group's last row, never disabled with the songs off): the daily
  request for the newest version and its prompt (`ui/update`). Not on the web at all (`hasUpdateCheckSwitch`): its
  own daily `build.json` check is how it updates itself, so nothing switches it off.
