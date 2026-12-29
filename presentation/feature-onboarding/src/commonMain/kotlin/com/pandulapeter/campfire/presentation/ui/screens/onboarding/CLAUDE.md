<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/onboarding

A few questions, one a page, each shown on what it changes. A first run opens it; "Set up Campfire again" in Settings
opens it again.

## The pages

- **Short is the point** (the owner's): a newcomer wants to see the app rather than set it up.
- Welcome's message carries the one note that everything can be changed in Settings; no later page repeats it. It asks
  the theme and its color, so that the first tap already changes the app.
- **I only sing** on the instrument's page is the chords switched off (with their diagrams and the Chords tab), never a
  preference of its own nor an entry of the instruments, which the tools pick from too. It takes the two chord pages;
  the metronome, the tuner, and the scales stay, each a switch in the place of the instrument, which goes entirely, never
  dimmed (the owner's). Both are always laid out, so that the switch above them does not move from under the finger, and
  the message is one that is true of either answer. It has the tuner read every note, unasked, a voice having no strings.
  Playing after all restores the tools and that mode as they were before the switch, since a player is not asked.
- **Chords** and **Notation**, only with chords on, are two pages, never one: a page asks one question with one answer.
  Chords comes first, since every reader has a taste in how they look and few need another notation: its answers are
  Settings' own two switches under one preview, never a card per look with a preview in each. The preview stays put as
  the two pages turn into each other. The accent is asked here, under the switches, since chords are what it colors, and
  only beside a theme color that takes one. The preview is drawn by the song view itself (`SongLinesPreview`), never by
  a copy of it. It is in E so German turns B into H and a C#m shows the accidentals; accidentals aren't asked, but the
  preview uses Settings'.
- Not asked: which features to keep (the owner's: nobody switches off what they have not seen; a singer's tools above
  are the one exception), the sepia, the song
  layout (the first song opened asks it, where the choice can be seen), the chord names (once a capo matters,
  `screens/songDetails`), and song card details (their defaults follow the features). **Sync** only where the build can
  connect a service: a button for each it offers, the message naming every one, so none reads as the way.
- Whichever page is last carries the iOS clipboard link card (`ui/firstRun/CLAUDE.md`) under its answers; an onboarding
  skipped before that page offers the link in a snackbar instead.
- Pages are about equally long, each fitting the desktop's default window (split or use columns).

## Every answer is written as it is given

No draft: each tap goes through the settings screen's setter and each page shows the current setting. So every way out
only closes the screen, picked colors restyle the onboarding itself, and a second visit needs no state (drop D stays
drop D).

## Steps and footer

- The steps are recomputed from preferences every recomposition (I only sing removes the chord pages and their dots at
  once); next and previous count by step order so removed pages still lead on.
- Every step has a dot, shown or not, so dots shrink out / grow in between neighbours. The pill follows the pager
  position, so swipes and predictive back move it continuously.
- No summary page. The last page's Next is Start playing (Done from Settings), or Next while an import waits, whose
  screen (or the one song a first run opened with) takes the onboarding's place in the same back stack change, so the
  celebration zooms it in rather than a push cutting the zoom short.
- **Finishing is celebrated**: the onboarding zooms away under rising embers; other ways out slide.
- The way out (Skip on a first run, Close from Settings) is in the window's top corner on every page but the last, whose
  own button leaves too: skipped from there, the clipboard's link would be lost. It never shares a line with a page's
  text: a strip above the pages is kept for it wherever the window has no room beside them.
- Back's slot stays empty on the first page, so the dots and Next never move. Slots are as wide as their widest label on
  any page; dots shift toward the narrower slot; where slots and the widest dots cannot share the line (large text,
  longer languages), the dots go to a line of their own above, so a label is never broken.

## One screen, one pager

- Back steps through pages first (`isOnboardingBackToPreviousStep` for Escape; a screen-owned `NavigationBackHandler`
  for gestures and browser Back, following predictive back as the settings' pages do).
- Left and Right turn the pages (a focused slider keeps them), and never skip or finish the onboarding.
- The page a swipe settles on becomes the step, but not one passed while the pager is heading to the step, or a second
  Next would be turned back.
- The step is saved with the back stack, so process death resumes on the same page.
- Web: one history entry at the address of the screen under it. A reload while still owed reopens it on page one over
  the songs; once finished, skipped, or closed, neither reload nor Forward opens it.

## Start up and sync consent

- Opened as the demo library settles, behind the launch screen; not while a dialog is up or an import waits. It opens on
  every start until finished or skipped (`ui/firstRun/CLAUDE.md`).
- A sync consent answered while it is on top does not open Settings; the Sync page shows the result. Also when the app
  didn't survive the consent page: Android restores onto that page; the web puts the onboarding back on it, or moves an
  owed onboarding opened meanwhile to it.

## Layout and motion

- Pages sit above center, or scroll with faded edges. A window both taller and wider than a phone lifts the bar off the
  bottom edge (never while the bar spans the window, so not on an upright phone). The mark is dropped under
  `ONBOARDING_MARK_MIN_HEIGHT` (animated when resized, absent from the start in a short window).
- Page turns follow the pager position, never timers (a held gesture holds the mark halfway); the question layer only
  moves sideways, never scales, since the mark tracks its place.
- The mark is one shared element over the pager; neighbour pages are composed so it knows its target on the first frame.
  It fades into the top edge with the page under it as that scrolls, never cut off there.
