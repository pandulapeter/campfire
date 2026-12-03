<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a release is one button

**Status:** not started; the next thing to build once 5.8.0 is out.

**The button is the one there is today: publishing the GitHub release.** It takes the latest `main`, regenerates every
screenshot, updates every store listing, and submits every store. The owner presses it and leaves. Nothing has to be
prepared, chosen, or watched, and a release may take a few hours on a bad day, but it finishes by itself.

5.8.0 did not: GitHub had no macOS runners for some of the screenshots, the release gave up on them after an hour and a
half, and Windows would have been left unpublished (Partner Center creates no listing in a new language without images).

## Decisions

- **A release waits instead of giving up.** A job that gets no runner is tried again for up to a day
  (`find-unacquired.yml`, with more tries and longer waits), at most five macOS jobs at a time.
- **No store goes out with old screenshots.** Each waits for its own new ones, and for nothing of another store's. Today a
  failed render ships the app with the images the store has.
- **Running it again is always safe.** GitHub's "Re-run failed jobs" finishes a release whatever stopped it, and a store that
  is done stays as it is. Today Play refuses an APK it already has.
- **One message at the end**: what was submitted, and links to the few images no store API takes (the iPhone Duo's, Apple's
  header and search results image, Play's Chromebook ones).
- **No self-hosted runner**: the repository is public, and a pull request could run its code on the owner's Mac.

## Steps

Each lands by itself and leaves releases working.

1. **Safe to run again**: `play_store_release.py` uses the APK Play already has and leaves a finished release alone, and the
   iOS and macOS uploads skip a build App Store Connect already has. Tests for each store script's second run.
2. **Build and submit apart**: each `publish-*.yml` builds in one job and submits in another, so that a submission is retried
   without building again. Apple's submission, which is only API calls, moves to a Linux runner.
3. **Wait for runners, up to a day**, and for each store's images before it is submitted.
4. **The closing message**: a last job with the summary and the links, which fails only if a store was not submitted.
5. **A rehearsal**: the whole release by hand with every store's last call left out, with a missing runner, a failed render,
   and a failed store caused on purpose, then finished with "Re-run failed jobs". Before a real release depends on this.

## To find out first

- Whether a caller gets a called workflow's outputs when one of its jobs failed. `publish-all.yml` relies on it, and GitHub's
  documentation does not say; a throwaway workflow answers it.
- Whether the App Store scripts run on Linux as they are.

## Done when

The owner publishes a release while no macOS runner is free, does nothing else, and finds every store submitted with its
new listing and screenshots.
