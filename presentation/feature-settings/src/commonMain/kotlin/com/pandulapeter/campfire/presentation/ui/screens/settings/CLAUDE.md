<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/settings

Eleven categories in three groups (App, Playing, Campfire): a list whose pages open in its place, else, past
`MAX_COLUMN_WIDTH` + `SETTINGS_CATEGORY_PANE_WIDTH`, a category pane beside the open page; the layouts crossfade across
the breakpoint. **Never a row of tabs** (the owner's): a phone's showed three of them, and none says what it holds. No
search either: the list's lines show where everything is, and a search would need synonyms in every language.

## Contents

- **General**, **Song**, **Chords**, **Metronome**, **Backing**, **Audience** are the Preferences' pages, the same
  component, name, and icon as in the Preferences sheet: the sheet is General and the Playing group. Which show is
  `settingsCategories` (tested); old addresses (`settings/preferences`, `settings/songs`, `settings/sharing`) still open
  one.
- **Sync** is a category of its own, never part of Library (the owner's): it syncs the preferences too. Shared links are
  on it, under the account they live in. Its line in the list is its status, never a description.
- **Library**: On this device last, since its rows can't be undone. Deleting the library wants `DELETE` typed in every language. Its size lists `library/files`,
  never reads it; styles that could not be read count as none. **Recently deleted** is there only while it holds
  something, and not in read only mode or with the songs off.
- **Shared links**: there only while an account is connected. The list is read once per visit, as the page opens;
  the mirror shows meanwhile and offline. A row being stopped shrinks
  in place, or comes back with a snackbar saying why where the stop fails.
- **About**: Help starts with Keyboard shortcuts on a desktop or web build, elsewhere only while a keyboard is attached.
- **Features**: the switches that make requests are found together in an Online group; Pages from links is left out
  where the platform cannot read a page.

## Layout invariants

- No app bar; everything start-aligned. A narrow window's page has a header naming it, with the way back, which takes the
  screen's own insets (an app bar would add the window's).
- A page is dealt over the list as song details is over the songs (the owner's; `components/CardTransitions.kt`), the
  navigation chrome staying; the pane's change in place. Predictive back seeks either.
- **Each page is one column**, capped at `THEME_COLOR_CHOICE_WIDTH`, at every width: two columns made pages look unlike
  each other and change with window width. Sections may sit side by side (`ui/settingsPage/`).
- Every section is titled, has no background, and no page uses a card.
- **A section's title is pinned** while its rows are read (the owner's, as the lists' section headers are; the category
  pane's groups, the Preferences sheet's pages, and the Metronome's too, `ui/settingsPage`'s `StickySectionTitles`): it
  paints the page's color behind itself and fades it out below, so the page has no top fade of its own. A press takes
  the page to the section's start, with no feedback and no focus stop: a title, never a control.
- A `verticalScroll`, not a lazy list: **every row is first composed in its current state**; rows that come and go use
  `AnimatedSettingsRow`, which keeps the last value while leaving.
- Sync waiting for the user puts a dot on the Sync category instead of opening it, read through a flow of its own so
  per-file progress doesn't recompose the screen.

## Navigation and scroll

- The open category (in the saved state, so that a page's saved question is not asked later over another) and each page's
  scroll last the session, so Settings reopens where it was left. Only a press of its own item scrolls to the top, then goes to where the screen starts: the list, or General beside the pane.
- Back from a category goes there first, so predictive back previews it. **The wide layout never keeps General as the
  open category** (`Navigator.settingsCategory` is null then), or Back would have a step that changes nothing.
- Scroll-to-top requests are collected with **`collectLatest`**: a touch interrupting the scroll throws
  `CancellationException`, which would end a plain `collect` and every later press.

## Sync

- **No action takes another's place as its state changes** (a double tap's second half would hit the opposite action):
  "Sync now" stays, disabled during a run, "Stop syncing" appears under it. A run's progress takes the status line, not
  a row of its own. Connecting keeps a row per service where its Connect was; the onboarding's Sync page does the same.
- **One Connect row per service the build offers**, with no description (Drive's O2 caveat is the support page's).
  Connected, the row names the service with the account in every build. While a failed connection's credentials are
  stored it offers only the failed service and, with two services, Disconnect: switching is Disconnect, then Connect.
  That Disconnect offers neither a stop of the shares it cannot reach nor a move, whose note would go up with the
  refused credentials. Connecting is left through Cancel whether or not the attempt still runs.
- A disconnect still going after its confirmation closed disables the rows acting on the account until it ends: a
  connection started meanwhile would be forgotten by it.
- A build with no key says so instead of offering a button that can't work.
- **Sharing the preferences is one row here** (the owner's): its switches and the question where devices differ are in the
  sheet it opens (`PreferenceSyncSheet`), never in the section. It stays off by default, but the sheet comes up by itself
  once an account is connected here or in the onboarding (`offerPreferenceSync`), so that it is found (the owner's); never
  on the way to a shared link.
- A finished run shows how long ago, never a count of what moved.
- "Move to another service" is offered only where the build has a second service; another device's move notice shows in
  every build, since a device that cannot connect the new service must still be told. While anything is shared the
  confirmation offers to stop sharing everything first, and does not disconnect where a stop fails.

## About

- The app says nothing about the other builds but where to find them: "Website" opens campfire-songbook.com itself;
  "Every version of Campfire" links to its `#download`, which can change without a release.
- A null `Distribution.listingUrl` means not on that store yet. The store is the one of the platform the app **runs**
  on; it decides the one "Rate Campfire" row and donations (never on Apple platforms, guideline 3.1.1). The row says
  *rate*, never *install*: a second copy would have its own library.
- "Share Campfire" sends the website's address, never a listing, only where the platform shares. Never rewarded (Apple
  3.2.2, Play's incentivized installs).
- **Update** shows only while a newer version is known, and opens the store; no row checks by hand (`ui/update`).
- Every About row has a description and a leading icon, none a trailing mark.
- The log row is named for what it does here and opens the confirmation that carries the privacy warning.

## What each Feature takes

- **Songs** (Settings only, never the onboarding): takes the Songs and Setlists tabs, every song and editor screen, and
  paste; disables the rows of the features that hang on songs. Imports still happen, always through the review and
  under a warning atop it, but no preview or editor starts.
- **Setlists**: every way into one; files still travel through import, export, and sync.
- **Backing tracks**: the Backing screen, the Backing page, and the backing on the editor's Visual pane, which stays.
- **Metronome**: its tab, a song's tempo chip and Tempo sheet, the M and T keys, and tempo and time wherever a song is
  read.
- **Tuner**: and with it every way to ask for the microphone.
- **Chords** and **Scales**: their tabs whatever songs show; Scales takes the scale suggestions too.
- **Attachments**: the files songs name still sync, export, and import.
- **Pictures from links** takes only an import's downloads; From a link and a missing picture's Download stay.
- **Update check** is never disabled with the songs off, and absent on the web: its own daily `build.json` check is how
  it updates itself, so nothing switches it off.
