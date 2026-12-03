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

**Status:** steps 1 to 4 are done, and none has run in a release yet; the rehearsal (step 5) is next.

**The button is the one there is today: publishing the GitHub release.** It takes the latest `main`, regenerates every
screenshot, updates every store listing, and submits every store. The owner presses it and leaves. Nothing has to be
prepared, chosen, or watched, and a release may take a few hours on a bad day, but it finishes by itself.

5.8.0 did not: GitHub had no macOS runners for some of the screenshots, the release gave up on them after an hour and a
half, and Windows would have been left unpublished (Partner Center creates no listing in a new language without images).

## Decisions

- **A release waits instead of giving up.** What got no runner, and the stores that waited for it, run again for up to a day,
  at most five macOS jobs at a time.
- **No store goes out with old screenshots.** Each waits for its own new ones, and for nothing of another store's.
- **Running it again is always safe.** GitHub's "Re-run failed jobs" finishes a release whatever stopped it, and a store that
  is done stays as it is.
- **One message at the end**: what was submitted, and links to the few images no store API takes (the iPhone Duo's, Apple's
  header and search results image, Play's Chromebook ones).
- **No self-hosted runner**: the repository is public, and a pull request could run its code on the owner's Mac.

## Steps

Each lands by itself and leaves releases working.

1. **Safe to run again** (done): a release Play has and a build App Store Connect has are kept, never sent twice.
2. **Build and submit apart** (done): Apple's submission is a job of its own on Linux (`submit-app-store.yml`), retried without
   building again. The other stores build in minutes on runners that are always there, so they stay one job.
3. **Wait for runners, up to a day** (done): `finish-release.yml` looks at the latest release every hour and presses "Re-run
   failed jobs" where a store is missing. A store waits for its own new images.
4. **The closing message** (done): `publish-all.yml`'s last job says which stores have the release and where the images no
   API takes are, and fails only if one is missing.
5. **A rehearsal**: the whole release by hand with every store's last call left out, with a missing runner, a failed render,
   and a failed store caused on purpose, then finished with "Re-run failed jobs". Before a real release depends on this.

## Done when

The owner publishes a release while no macOS runner is free, does nothing else, and finds every store submitted with its
new listing and screenshots.
