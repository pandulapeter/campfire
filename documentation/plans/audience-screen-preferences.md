<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the audience screen's own preferences

**Status:** not started. The audience screen's look is fixed (white on black, the theme's accent) and so is what it holds,
but for the pill's choice of lyrics with or without chords.

## Goal

An **Audience** page of the Preferences for how the audience's screen looks and what it leaves out, set once and kept. The
app bar's pill keeps what is live tonight: the mode, the blackout, and Stop. The mode still starts at the words alone on
every launch, so that a rehearsal's chords are never shown to a room by surprise.

## Where it is

- **A Settings tab** after Backing (`SettingsTab.AUDIENCE`, the ninth, in a row that scrolls already), there while the
  feature and the songs are on (`isAudienceScreenOffered`) and the platform can show an audience screen
  (`AudienceController.targets` not null), which `settingsTabs` and `preferencesPages` have to be told.
- **The same page in the Preferences sheet**, opened by a "Preferences" entry in the pill's menu, in a context of its own
  (`PreferencesContext.AUDIENCE`: General, whose theme colors the audience's headings and chords, and Audience).
- **Not a sixth button in song details' own Preferences sheet**: at 360 dp its five already leave the unpicked ones little
  more than their icons.

## What is on it

Every default is today's behaviour.

| Section | Row | Default | What it does |
|---|---|---|---|
| Appearance | Background: Dark or Light | Dark | Light is dark words on white with the theme's light accent, for a TV or a projector in a lit room. In a dark room it glares, which its description says. It does not follow the app's own light or dark mode, which can change by itself in the middle of a song. |
| Contents | Section names | On | Off, no headings, and a section that is only its heading goes with them. On a page as tall as the screen the words gain about a tenth in size. |
| Contents | Sections with nothing to sing | On | Off, "Solo" and "Interlude" are left out while the other names stay. Hidden while Section names is off. |
| Contents | Song title | On | Off, no title over a song's first page. A page with no words at all still shows the title alone, never an empty screen. |

Left out on purpose, since the page is always fitted to the screen:

- **Text size**: it is what the fit finds; a cap or a scale could only make the words smaller. Larger words come from showing
  less at a time ([audience-screen-views.md](audience-screen-views.md)).
- **Bold, line spacing, alignment, margins, and columns**: bold is wider and so set smaller, the fit already trades spacing
  against size, and centered lines pull chords and columns apart.
- **An accent of its own**: it follows the app's theme.
- **Chords and notes to the band**: that is the mode, in the pill.
- **Pictures and logos behind the words.**

## Technical shape

- **What is left out is left out by the sender** (`audienceSectionsOf`, `AudienceFrameSource.frameOf`), and a hidden title is
  a frame whose `isFirstPage` is false: the frame stays already filtered, so the web's window and a Chromecast need no
  preferences. `AudiencePublisher` combines the preferences beside `controller.mode`, so a change shows at once.
- **`AudienceFrame.isLight`** (false by default) is the one new field. `AudienceFrames.VERSION` stays: a receiver that does not
  know it draws the page on black. The sender picks the accent for the background: a light twin of `darkAccentColor`,
  through `legibleOn`.
- **Blackout and no song stay black** on a light page too: a blackout is there to darken the room.
- **The background is a color of its own under the pages** in `AudiencePageTurn`, animated only between light and black.
  Faded with its page, it would flash black at every page turn.
- **A kept text size hides the change**: `textSizeFor` keeps a song's size where it is within 12 % of the best, about what
  the headings take, so switching them off would seem to do nothing until the next song. A page with the same words in the
  same mode but other headings or title is fitted afresh; one that differs in `isLight` alone keeps its size.
- **Around the page**: the desktop window's, the browser page's, and Android's own backgrounds are black, and would frame a
  light page where it does not reach the edge or as a window is resized. They take the page's color.
- **Stored** as four `UserPreferences` fields and synced in the categories there are: the background with Light or dark, the
  rest with Song contents. Sync takes a new setting in by itself once `SyncedSettings` lists it.

## Steps

1. The four preferences: model, stored document, setters, and `SyncedSettings`, with the mappers' tests.
2. The contents: the builder, the publisher, and the fresh fit, tested in `AudienceFrameSourceTest` (each switch, both modes,
   and a page left with nothing to sing) and for the kept size.
3. The light page: the frame's field, the colors in `AudienceTypesetter`, the background in `AudiencePageTurn`, and the
   platforms' windows. Tests: a frame without the field is dark, and every theme's accent is legible on white.
4. The page, its tab, its icon, its context, and the pill's entry, with the strings in every language. Tests:
   `settingsTabs`, `preferencesPages`, `FeatureRows`, and one UI test from the pill's menu to a changed page.
5. The rulings in `CLAUDE.md`: the root's audience line and `presentation/feature-audience` (no longer always black, but black
   outside a song and in a blackout), `ui/preferences`, and `ui/screens/settings`.

## Decision for the owner

- Whether the background is worth its step: it is most of the work, and it changes the ruling that the words go on black.
  Without it, steps 1, 2, and 4 stand on their own with the three switches.
