<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: releases prepared before they are published

**Status:** not started; the next thing to build once 5.8.0 is out. Today publishing a GitHub release starts the tests, the
store builds, and the screenshots, so whatever goes wrong in those hours goes wrong in the middle of a release. 5.8.0 lost
its Apple screenshots to a shortage of GitHub's macOS runners, which would have left Windows unpublished (Partner Center
creates no listing in a new language without images), and was finished by hand.

The goal: **everything slow or unreliable is done before the release is published**, and publishing only hands finished
files to the stores, in minutes, from Linux and Windows runners.

## What it looks like

1. **Prepare**: `prepare-release.yml` runs on the commit to be released, started by the `prepare-release` skill or by hand.
   It runs every test, makes every store's signed build, and renders, frames, and checks every screenshot. Nothing in it is
   public. Its last job says that the version is ready, or what is missing.
2. **Publish**: publishing the GitHub release finds the prepared run of the tag's commit. Where there is none, or it is not
   ready, the release stops at once and says so, before any store is touched. Otherwise each store gets its build, notes,
   listing text, and images.
3. **Repeat**: any store's job can be run again at any time, alone, and ends where a first run would have.

## Decisions

- **A commit is prepared, not a version.** The prepared run is found by the tag's commit, so a release can never ship files
  made from other code. A fix means a new commit, prepared again; Gradle's caches stay off, as for a release today.
- **The Apple builds are uploaded while preparing.** Uploading needs a Mac, and Apple's processing refuses some builds
  minutes later. They wait in TestFlight; publishing only attaches them to the version, which is API calls. A build number
  App Store Connect has seen cannot be used again, so preparing a fixed commit needs a higher `campfire.buildNumber`, checked
  first.
- **macOS work has hours, not minutes.** Nothing waits on it, so a job that gets no runner is tried again for as long as a
  day (`find-unacquired.yml`, with longer waits and more tries), at most five at a time.
- **Screenshots are part of being ready.** A release no longer falls back to a store's old images in silence. Publishing
  without new ones is still possible, with `screenshots: false` in the description.
- **No self-hosted runner.** The repository is public, and a pull request could run its code on the owner's Mac. The owner's
  Mac stays the way out by hand: step 5 makes it one command.
- **Prepared files are artifacts of a public repository**, which anyone signed in to GitHub can download. They hold nothing
  the published apps do not; keys, profiles, and `local.properties` never go into one.

## Where it hooks in today

- `tests.yml` and `screenshots.yml` already run in two parts (`part`), and `passed_tests.py` says which stores' tests passed.
- Each `publish-*.yml` builds and publishes in one job. The split is between its build steps and its store script.
- `app_store_submission.py` already writes a version around an uploaded build, and the iOS and macOS workflows have `upload`
  off for it, but still on a macOS runner.
- `.github/actions/screenshots` takes another run's images and checks the commit they show.
- `play_store_release.py` uploads the APK every time, and Play refuses a version code it has: the one store script that
  cannot be repeated after a success. `microsoft_store_submission.py` and `app_store_submission.py` say they can be.

## Steps

Each lands by itself and leaves releases working.

1. **Make every store job repeatable.** `play_store_release.py` uses the APK Play already has under the version code, and
   leaves a finished release alone. Tests for each script's second run.
2. **Split building from publishing.** Each `publish-*.yml` gets a build job that uploads its files as an artifact and a
   publish job that takes them, from its own run or a named one. The App Store scripts move to Linux.
3. **Add `prepare-release.yml`**: the tests, the build jobs, the Apple uploads, and the screenshots, ending in the job that
   says whether the commit is ready, with a summary of each store and of the images left to upload by hand.
4. **Publish from the prepared run.** `publish-all.yml` looks it up and only publishes. The build and test jobs go from it,
   and so does what only served them.
5. **One command for a rendering made elsewhere**: frames made on the owner's Mac are checked and handed to a run as its
   screenshots artifact, in place of the temporary branch used for 5.8.0.
6. **A rehearsal**: `publish-all.yml` by hand with everything but the last call of each store. Play validates its edit and
   drops it, and App Store Connect and Partner Center are only read. Run on the commit of an earlier release, and again
   with a macOS job, a screenshot, and a store made to fail, before the first real release uses any of this.
7. **The docs**: `.github/CLAUDE.md` and the `prepare-release` skill, which starts the preparation and waits for "ready".

## To find out first

- Whether a caller gets a called workflow's outputs when one of its jobs failed. Today's `publish-all.yml` relies on it, and
  GitHub's documentation does not say. A throwaway workflow answers it; if not, the verdict is an artifact.
- How GitHub names the legs of a matrix whose job has a plain name. The 5.8.0 screenshots run by hand shows
  `Render Others (ubuntu-latest, false, 0, 4)`; with that, the skipped jobs that show a raw expression get plain names too.
- Whether the App Store scripts run on Linux as they are (they sign their tokens with `openssl`).

## Done when

A release is published with no macOS runner free, every store gets its build, listing, and screenshots, and the owner has
done nothing but press Publish and upload the images no API takes.
