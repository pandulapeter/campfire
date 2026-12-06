<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: automated tests of whole flows

**Status:** all five steps done (`restart()` in `runAppTest`, the ten flows as `*FlowTest` classes in the packages of the
screens they drive, the three flows on Android, iOS, and the web after each release build's start check, `RandomWalkTest`,
long from a fresh seed on every push to main, and `ScreenTour`, in `ScreenTourTest` and in every release build's start check).
The goal is that a bug anyone meets in the
first ten minutes with the app fails a build instead.

**Every test runs on every push to main.** Releases come often, so there is no nightly run, nor any test kept for one: a test too slow
for a push is made faster or split over runners, never moved to a schedule. A release's run repeats them all from scratch.

## Why

The review of 2026-12-04 (before a paid bug bounty) ran the app on every platform and fixed some sixty bugs. Of the 44 fixes of code whose
lines could be dated, most were in lines weeks or months old that dozens of code reviews had read; they showed up only in use: a second
song shared while the first was open, a German keyboard, Hebrew. One of the review's own fixes brought the onboarding back at every start
and passed the unit tests, the UI tests, and two readings, since nothing ever started the app a second time.

## Steps

Each is worth having without the next.

1. **Restarting in the UI tests.** `runAppTest` (`tools/screenshots`) closes the app and starts it again on the same data folder, with
   new Koin definitions and a new view model, as a killed process comes back. The onboarding test then starts the app twice for real.
2. **Ten flows, as UI tests**, each restarting in the middle: the first launch skipped and finished; a song written, edited, renamed, and
   deleted; pictures added, removed, undone, and saved; a file imported, then another while the first is under review, then both again; a setlist filled,
   reordered, exported, and imported; a song transposed and back, with a tab and a capo; every Features switch turned off while its
   screen is open; the search, the editor, and a sheet with the keyboard up; the same in Hebrew and at the largest text size.
   They run on every push with the other UI tests, so they share a time budget: about five minutes. Each is a `*FlowTest` in the package
   of the screen it mostly drives, so the pre-commit hook runs it when that screen changes.
3. **Three of them on the real platforms**, on every push to main: the first launch with a restart, a shared or opened song with a
   second one behind it, and typing in the editor. `tests.yml` already starts each release build as it ships
   (`start_android_release_build.sh`, `start_ios_release_build.sh`, `start_web_release_build.mjs`); new steps after them drive it.
   No flow may wait for a fixed time. The spike: Maestro drives Android and iOS by what Compose tells screen readers, so one set of flow
   files (`.github/flows`) serves both; its web driver reads only the DOM and finds nothing on Compose's canvas, so the web's flows are a
   DevTools script over Compose's accessibility mirror (`run_web_flows.mjs`). How they run is `.github/CLAUDE.md`'s.
4. **A random walk, long on every push to main.** A UI test that taps, types, goes back, resizes, and changes the language at random from a seed it prints, failing on an
   exception or a screen with nothing to press. The review's ran 11,800 steps without a crash, so it guards against new ones. A failing seed becomes a
   flow of step 2. A push's seed, which its log names, is replayed with `-Pcampfire.randomWalk.seed=<seed> -Pcampfire.randomWalk.steps=<steps>`, and the walk
   presses nothing that leaves the JVM.
5. **Every screen, dialog, and menu, in every release build, on every push.** The tour is listed from the code, never by hand: every
   `CampfireDestination` and every `DialogType`, so that a new one is toured without anybody adding it. Each is opened, covered by another
   screen and uncovered, and its saved state written and restored, since a screen that only opens passes where coming back to it crashes.
   At every stop each menu composed there is opened and drawn (every menu and dropdown is an `OverflowMenu`, which registers itself with
   the tour), since a popup measures its content apart from the screen.
   It runs twice:
   - **In the UI tests**, on the debug desktop build with the others, which catches what breaks in every build (the tag color popup's
     unbounded measurement, 2026-12-05).
   - **Inside each release build `tests.yml` already starts** (Android's on the emulator, iOS's on the simulator, the web's in headless
     Chrome, the desktop's on Linux, Windows, and macOS), which catches what only the shipped binary breaks: ProGuard removed the desktop
     enums' `values()`, so restoring the editor's panes crashed a Linux user going back to the editor from an import's review (5.2.4 to
     5.8.1). The app tours itself when started with a launch argument only the start scripts pass, and exits with an error on any exception
     or a screen that did not appear: one implementation in the exact binary that ships, rather than a driver per platform. The argument
     does nothing else, and nothing a person can do sets it.

## Rules

- A bug somebody reports, the bounty's included, gets a flow or a step of one before its fix, where a unit test cannot show it.
- A change to the startup, the preferences, or anything saved is tested at a second start.
- A flaky flow is fixed or deleted the same day: one that is ignored hides the next bug.
- Not covered, so still tried by hand before a release: sync with a real account, the microphone, and real devices.
