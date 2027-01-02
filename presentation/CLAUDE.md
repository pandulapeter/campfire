<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# presentation

The UI, as the modules in this folder; the folder is not a module itself. Every module of it depends on `:domain:api`
and `:libs:chordpro`, never on repositories or local sources.

## Modules

`:presentation:shell` is the shell (its `CLAUDE.md`), on top of the shared modules and one module per feature. The
shared modules, each depending on the one before it (`api`, so a module sees all of them below it): `resources`,
`foundation`, `design-system`, `state`, `music`, and `song-view` (each module's `CLAUDE.md` says what it holds).
`:presentation:testing` holds what the tests of several modules share. The module graph refuses an import up that order
or from one feature into another; `.github/scripts/check_layers.py` keeps what the graph cannot say: each package lives
in one module, and only the shell's `ui` package takes the view model.

**A feature** is `presentation/feature-<name>` (`:presentation:feature-<name>`, dashed), applying
`campfire-presentation`, which hands it the shared modules through `song-view` and fails a dependency on another feature
or on the shell. Its packages keep their names. Its destination's entry file (`*Screen.kt` directly in
`ui.screens.<a>`, or `ExportHost.kt`) takes its screen's `*Holders`, which the shell's `ui/ScreenHolders.kt` builds from
the view model; the shell registers it in `CampfireScreens` (a tool's in `PlayingEntries`) and depends on the module. A
feature opens another by its destination. A feature with Koin definitions has a `@Module @ComponentScan` object of its
own, named in `:app:di`. Its tests sit in it; a test that drives the shell or two features sits in the shell. Its
`CLAUDE.md` says what it holds; its packages keep theirs.

## UI rules

- **Every user-caused change is animated** (fade, size, crossfade, morph). Data arriving or a wrong initial value is
  fixed at the source so the first frame is right, never animated over.
- **A resized window moves nothing abruptly**: what a new width or height rearranges (a column count, chips wrapping
  onto another line, a tab row or chrome coming or going) travels or at least crossfades, never jumps
  (`components/PlacementAnimation.kt` for wrapping rows, `SettingsPage`'s sliding sections for columns). Deliberate
  exceptions: `SegmentedChoice`'s labels and `LabeledControlRow`, whose form is only known while they are measured, and a
  label whose neighbour comes and goes by an animation of its own (`SetlistSummary`'s running time).
- **A whole-page rearrangement is staged** (a song preference switched behind the Preferences sheet): what leaves fades
  out with the old layout held, everything glides by position (never size: `animateBounds` re-wraps chips at every
  in-between size) on one spring, then what arrives fades in. Never a crossfade, nor every element at once; the
  fullscreen mode alone moves its bars with the song, on that one spring (`ui/screens/songDetails`).
- **What scrolls runs edge to edge** under the navigation bar (not the keyboard: sheets pad above it outside their
  scroll), its last item kept clear only by content padding inside the scroll, the bottom inset plus 16 dp; no padding
  around it and no spacer after it. A gap above a list is its top content padding, so rows scroll under what is above.
- **Content scrolled under a bar fades out** (`fadingTopEdge` / `fadingVerticalEdges` in `components/EdgeFade.kt`,
  `ListTopFade`); bars never gain elevation, shadow, or a divider.
- **Every modal with a text input is a bottom sheet** (`TextFieldBottomSheet` over `CampfireBottomSheet`), the date
  picker too (calendar only). Save, Create, Done, Delete, sorting, and Add link sit in the sheet header; its close
  button cancels. Ctrl/Cmd + S presses Save, Create, or Done (never Delete).
- **A single-line Material text field's style takes `forSingleLineField()`** (`ui/components`), or it shrinks a little
  as its first character is typed on the desktop, iOS, and the web; one of several lines never does.
- **Pinned height budget**: a 360 × 640 dp phone with the keyboard up leaves ~330 dp. Pin only the header, tabs, and
  a field typed into throughout; set-once controls scroll; finishing actions go in the header.
- **A short window** (`SHORT_WINDOW_HEIGHT`, 480 dp: a phone on its side, or the smallest with the keyboard up) gives
  the keyboard everything it can; each screen's own short-window rules are in its package `CLAUDE.md`.

## Feature switches and preferences

Every switch is a `UserPreferences` field, never exported, synced only as the user picks (`PreferenceCategory`), and
only hides (root `CLAUDE.md`). What a switch
takes is gone everywhere, Song defaults and About the song included; an override nobody is shown is
neither named nor reset. How a disabled feature leaves the chrome and the back stack: `navigation/`.
The Features are listed in `ui/screens/settings`, the song preferences in `ui/preferences`.

## Read only mode

- `UserPreferences.isPerformanceModeEnabled` (first row of the Preferences' General page, `ui/preferences`, shown only
  while the songs are on; with the songs off it is off in effect, `isReadOnlyInEffect`, the preference kept). Song
  details' bar shows a mark while it is on, as do the pills of Songs, Setlists, and Backing (`ReadOnlyPillMark`, the
  owner's: wherever the mode hides something), each opening the Preferences on General with the switch pointed out.
- Hides every way to change the library: both "New" buttons, song menus (and their long press / right click), setlist
  header actions, reorder handles and row menus, "Add to setlist", "Choose songs", Edit song file (every way into the
  editor), the Playing and Tempo sheets the dock's chips open, the Backing screen's three saves, New style, Start over, Undo,
  and Redo (and their keys), and the style picker's Rename and Delete. Search, sorting, filters, text size, and the chords switch stay.
- The Backing screen's draft is locked too, though it is the device's: it is played, mixed, and given another style or
  chart to play, its key, tempo, and time signature standing as plain text. What a pick would discard is asked about, there being no Undo.
- Folds nothing in a song: every section is shown whole and no fold toggle is offered, so nothing goes missing on
  stage; the saved folds are kept, and come back once the mode is off. Setlists fold as ever.
- Settings keeps every row; its two library actions are disabled, not hidden.
- Files opened with, shared to, or dropped on Campfire are still imported, and a shared or dropped one-song text still
  opens the editor (`PastedSongController.isNewSongDropAvailable`): each is the user bringing something in on purpose.
  Only paste is refused (`isNewSongPasteAvailable`), so a stray Ctrl / Cmd + V makes no song.

## Haptics

- Only what the eye cannot easily follow, through `LocalHapticFeedback` (no app switch; nothing on desktop). Felt: the
  fast scroller, setlist and Backing section reorder lift/pass/drop, each repeat of a held stepper (not a tap), a
  `SwitchListItem` flip, and a song row's long press (a missing song's too).
- Not felt: plain buttons, menus, sheets, checkboxes, and **Tap tempo** (a buzz would compete with the beat).

## Accessibility

- A `Stepper`'s buttons both carry its value as state description (`valueDescription` for a spoken form).
- A part of a clickable row (a key, an icon) is spoken with `Modifier.readAs`, never a content description: the web
  reads one merged into a row in place of all its texts.
- A name drawn by itself (a title, an artist, a key, a chord) takes its style from `nameStyle`, so that it reads in its
  own direction in a Hebrew interface and a Hebrew one in any other.
- Section titles use `heading()` on their own `Text` so it merges into a clickable header.
- A notice that appears on its own is a polite live region (`SettingsMessage(isAnnounced = true)`); one present from the
  start is not.
- A row of `Role.RadioButton` chips is a `selectableGroup()`.
