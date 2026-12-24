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

Nine tabs under a tab row, else, past `SETTINGS_TAB_ROW_MAX_WIDTH` + `SETTINGS_CATEGORY_PANE_WIDTH`, a category pane
beside the selected page; the layouts crossfade across the breakpoint.

## Tab contents

- **General**, **Song**, **Chords**, **Metronome**, **Backing**, **Audience** are the Preferences' pages, the same
  component and name as in the Preferences sheet, so Settings has one tab row and nothing nested. Which show is
  `settingsTabs` (tested);
  old addresses (`settings/preferences`, `settings/songs`, `settings/sharing`) still open a tab.
- **Library**: On this device last, since its rows can't be undone (Import / export comes before a shared links list
  that can grow long). Deleting the library wants `DELETE` typed in every language. Its size lists `library/files`,
  never reads it; styles that could not be read count as none. **Recently deleted** is there only while it holds
  something, and not in read only mode or with the songs off.
- **Shared links**: there only while an account is connected. The list is read once per visit as the Library tab
  settles into view (not as the pager composes it); the mirror shows meanwhile and offline. A row being stopped shrinks
  in place, or comes back with a snackbar saying why where the stop fails.
- **About**: Help starts with Keyboard shortcuts on a desktop or web build, elsewhere only while a keyboard is attached.
- **Features**: the switches that make requests are found together in an Online group; Pages from links is left out
  where the platform cannot read a page.

## Layout invariants

- No app bar; everything start-aligned. **Tabs stay flat**, no divider: pages fade into them; the tab row has no fade at
  its ends.
- The pressed tab's name lights at once; **the indicator follows the pages**, so swipe, press, and predictive back move
  it identically.
- **Each page is one column**, capped at `THEME_COLOR_CHOICE_WIDTH`, at every width: two columns made tabs look unlike
  each other and change with window width. Sections may sit side by side (`ui/settingsPage/`).
- Every section is titled, has no background, and no tab uses a card.
- **A section's title is pinned** while its rows are read (the owner's, as the lists' section headers are; the
  Preferences sheet's pages and the Metronome's too, `ui/settingsPage`'s `StickySectionTitles`): it paints the page's
  color behind itself and fades it out below, so the page has no top fade of its own. A press takes the page to the
  section's start, with no feedback and no focus stop: a title, never a control.
- A `verticalScroll`, not a lazy list: **every row is first composed in its current state**; rows that come and go use
  `AnimatedSettingsRow`, which keeps the last value while leaving.
- Sync waiting for the user puts a dot on the Library tab instead of opening it, read through a flow of its own so
  per-file progress doesn't recompose the screen.

## Navigation and scroll

- The tab and each page's scroll last the session, so Settings reopens where it was left. Only a press of its own item
  scrolls to the top, then goes to General.
- Back from any other tab goes to General first, so predictive back previews General.
- A wheel or trackpad scroll that runs mostly vertically stays in its page: one the page cannot use would reach the
  pager, which turns pages by a trackpad swipe's sideways drift.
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
