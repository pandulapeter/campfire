<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/update

## Play in-app updates

Android only; the gate wraps the whole app inside `CampfireApp`, so it uses the in-app theme and language.

- **The Play release's `updatePriority` is the entire policy**, chosen per release, not in code: 0–1 Play's own
  schedule, 2–3 a dismissible flexible update, 4–5 a blocking screen until installed. The priority also tells which flow
  an in-progress update is (Play's answer does not), so a recreated Activity resumes the download rather than offering
  it again. Set by `publish-android.yml`'s `update_priority` input, from a `<!-- play-store update-priority: N -->`
  comment in the release description, default 0.
- Offline (no validated network), the blocking screen also offers Continue offline, lifting it until a connection
  returns and Play answers again; online there is no way past it. A screen that comes back waits for unsaved editor text
  again.
- The blocking screen is drawn **over** the app, so a required update that fails to install leaves the user where they
  were. Back on it closes the app (the gesture must be taken, not passed through).
- Dialogs, sheets, and menus are separate windows on Android that it cannot cover, so none is composed while it is up
  (`LocalIsCoveredByRequiredUpdate`); their state survives and they return if it goes.
- The blocking screen (and the immediate flow) and the flexible update's Restart wait for an editor with unsaved text.
  Restart also waits for a sync run, an import (its unanswered review included), and a playing click; a required update
  does not (a cut-off run or import is reported as interrupted).
- What Play last said is saved with the activity, so a rotation keeps the blocking screen up; a carried-over state the
  first check cannot confirm is dropped. Continue offline is saved too.
- Play is first asked once the app is on screen (`LaunchState.isAppOnScreen`), so a cold start does not bind its service
  under the splash; a recreated activity asks on resume.
- A build Play did not install (debug, sideloaded) answers every check with an error: test from an internal track.
- Play's update flows are Android's alone: iOS has no API, and desktop and the web answer to no store.

## The update check

Every native build (Android, iOS and iPadOS, macOS, Windows, Linux) learns from the website whether a newer version
is out (`UpdateChecker`, one per process, built in `PresentationSettingsModule`; the rule in `CheckForUpdateUseCase`).
The web build sends none and has no switch: it updates itself from its own deployment (`app/web`).

- **At most one request per installation and UTC calendar day**, counted by the website as one active device: asked as
  the app comes on screen (`LaunchState.isAppOnScreen`) and on every return to the foreground (`ON_START`), sent only
  while `UpdateCheck.lastEpochDay` is not today (UTC). Any answer stores the day, one naming no version too (a 404 for a
  version before its `latest/` file exists, a 5xx, a body that does not parse), since the website counted it; only a
  request no answer reached (a transport failure, a timeout) does not, and the next foreground asks again. Each case is
  a breadcrumb of its own; never retried by itself, never two in flight.
- **Nothing asks by hand**: the day's request is spent before anyone reaches Settings, so a button could only say so.
  About's Update row is there only while a newer version is known, Later or not (the way back to the store while the
  prompt rests); `LocalUpdateChecker`, provided by `AppUpdateGate`, tells it whether this launch checks at all.
- `GET https://campfire-songbook.com/latest/<platform>/<versionName>.json` (`latestVersionUrl`, the one place the path
  is built), the client's defaults only; `{"version": "…", "minimumOs": "…"}`, other keys ignored.
- **A version this device's operating system is too old for is never prompted for**: only About's Update row says which
  system it needs, opening nothing. `minimumOs` is compared on the device and the running system's version never sent;
  one not known or not readable (Linux names none) counts as supported. Versions before 6.3.0 cannot compare, so the
  website tells them of the last release for their systems instead (`live_versions.py`).
- Never from a debug build (`isDebugBuild`), and not while Settings → Features → Update check
  (`isUpdateCheckEnabled`, device-local, absent on the web) is off; off also hides a prompt already found. Android's
  description of the switch adds that Google Play's own offers stay, as they do.
- **Automation is never counted**, release builds included: every script that starts the app marks its launches, which
  turns the check off for the rest of that process (`isLaunchMarkedWithoutUpdateCheck`,
  `UpdateChecker.turnOffForThisRun`). Android: the intent extra `--ez com.pandulapeter.campfire.NO_UPDATE_CHECK true`
  (`start_android_release_build.sh`, `run_android_flows.sh`, the Baseline Profile generator); iOS: the launch argument
  `-CampfireNoUpdateCheck YES` (`start_ios_release_build.sh`, `run_ios_flows.sh`); both in the Maestro flows'
  `launchApp` arguments (`.github/flows`); desktop: `CAMPFIRE_NO_UPDATE_CHECK=1` in the environment
  (`start_release_build.sh`, and the packaging's training run, `RecordClassDataArchive`). The screen tour's start is offline whatever its launch says (`loadOfflineDefinitions`).
  A new script that starts a release build passes it too. The Android and iOS scripts check at their end that every
  process they started but the tour's logged `Update check: off for this launch` (`marked_launches.py`), so a script or
  flow added later is held to it too; that line is printed once the app composes, so a script waits for that before
  ending a launch. `tools/screenshots` (UI tests,
  flow tests, the random walk, renders, the benchmark, the promo video's footage) never reaches the remote source: its
  `fakes` bind an `UpdateCheckRepository` that answers nothing.
- The version an answer names is stored (`UpdateCheck.latestVersion`), so every launch can offer it, a launch on a day
  that sends nothing too. One newer than the running one (numeric, part by part, `isNewerVersion`) is offered in the
  flexible update's dialog, "Campfire 5.8.3 is out", unless Later was said to it or a newer one in the last three days
  (`dismissedVersion`, `dismissedAtEpochMillis`, `DISMISSAL_LIFETIME`). Update opens the build's store
  (`updatePageUrl`: the App Store on iOS and macOS, the Microsoft Store, the GitHub release on Linux, Play) and puts the
  prompt away for this process; a tap outside, back, or Escape does the same (`hideForThisRun`), being as likely an
  accident, so the next launch offers it again. Only once the app is on screen, and never with another dialog (What's
  new), the onboarding, or an editor holding unsaved text in front of it (`isNewVersionPromptShown`).
- The listing is opened in the store's app where the platform's opener can tell a failed launch and fall back to the
  https page: iOS (`itms-apps`, `app/ios`), macOS (`macappstore` through `open`, which fails for an unclaimed scheme),
  and the Microsoft Store build (`ms-windows-store://pdp`, only once the scheme is registered and the launch reports
  success), the last two in `ui/platform`'s `StoreAppLink.kt`. Windows' prompt asks to close
  Campfire before updating (`isClosingBeforeUpdateAsked`): the Store cannot finish while it runs, and the app never
  closes itself, having no proof from outside that the Store's page really opened.
- **Android keeps Play's flows**: the prompt shows there only once Play's check failed saying it cannot update this
  installation (`hasStoreCheckFailed`: not owned, no Play or no in-app updates, install unavailable;
  `isPlayUnableToUpdate`), so one update is never offered twice (`isUpdatePromptAllowed`). A passing failure (no
  connection, Play busy, an internal error) leaves it as it was.
