<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# .github

The workflows that test and publish Campfire. The `campfire.*` properties and `local.properties` are the root
`CLAUDE.md`'s `## Build`.

## Secrets

- Every workflow writes `local.properties` with `.github/scripts/write_local_properties.py`, each value passed through
  `env:` — never `-P` (visible in the process list) or interpolated into `run:` (the shell re-reads `$`, backticks, and
  quotes). Each job removes what it wrote in a last `if: always()` step, "Clean up credentials".
- Every build passes the Dropbox key and its platform's Google Drive values; each workflow refuses to start without its
  own, and `publish-all.yml` first without any (a build without them silently lacks that provider). The check lives in
  the workflows, not Gradle, so the empty checked-in defaults keep building a fresh clone.

## Releases

- **Publishing a GitHub release is the release** (not a pre-release). Before any build `publish-all.yml` checks that the
  tag equals `campfire.versionName` and that `campfire.buildNumber` is higher than the last published release's (stores
  would refuse a reused one only after the other builds went out).
- **Every store waits for every test of every platform** (`gate`): a real failure anywhere stops all six, with no time
  after which some go ahead. A job that got no runner is not a failure: it is run again and the stores keep waiting.
- **A release relies on the push run of its commit**: it waits for that run rather than competing with it for runners,
  and runs only what it did not pass (`only`, the jobs' names); a commit no push tested is tested from scratch
  (`fresh`) (what the run leaves is `release_push_run.py`'s, tested). A commit differing from an ancestor only in what
  `tests.yml`'s push ignores has the same code, so the ancestor's run counts, and what alone reads those paths runs again
  (`push_run_commits.py`, which reads the paths from `tests.yml`).
- **Nothing is built, uploaded, or rendered before the gate**: no early App Store upload, no screenshots. Every store
  that shows images (all but the web and Linux) waits for both store artifacts where the release asked for screenshots;
  the website's are framed after, waited for by none.
- **Verdicts are read from the API** (`job_verdict.py`: a job and its later tries are one unit), never from
  `needs.<job>.result` (dependents are told the undocumented `abandoned`) nor from a called workflow's outputs, which a
  caller may not be handed after such a job (6.1.0's Apple stores were skipped with every test passed). So the judging
  jobs (`gate`, `images`, `finished`, `tests.yml`'s `Every test passed`) run `always()`. A cancelled run's skipped jobs
  count as untried (`--cancelled`): GitHub lists a calling job the cancel kept from starting as skipped.
- A hand dispatch builds the tag's code, but `.github/scripts` and `.github/actions` come from the commit the workflow
  runs from: dispatching from a branch with `release_tag` set is how a script fix reaches an existing tag.
- **A release carries only what no official channel offers**: the Linux `.deb` and AppImage. The MSI and the DMG still
  build but nothing publishes them.
- **A macOS job GitHub finds no runner for gets two more tries**, except on `main` (below): `find-unacquired.yml`
  (`unacquired_jobs.py`), 10, then 30 minutes later, since a retry made at once is cancelled too. A split job's legs are
  a workflow each (`ios-tests.yml`, `render.yml`), so a leg is tried again as soon as it is cancelled, not after its
  siblings; a job another one retries has a name unique in the run, which is how it is found.
- **A release finishes itself**: `finish-release.yml` dispatches what is missing, about every half hour, for a day: the
  tests without a runner from the tag (only those), the screenshots, and each store from `main` with `release_tag`, so
  a fix on `main` reaches it. Never "Re-run failed jobs" of a release (the tag's workflows, and it repeats legs a later
  try passed). Every store job must stay safe to run again. It restarts itself by `workflow_dispatch`, since scheduled
  runs come hours late or never; the runs it dispatches are found by their run names.
- **A commit on `main` is not left red for want of a runner**: any cancelled check is a red X, whatever a later job
  passed, and only another attempt of the same run replaces it. So a run on `main` tries nothing twice itself, and
  `finish-tests.yml` runs its failed jobs again as soon as it ends (`finish_tests.py`), for a day, never after a real
  failure, for an older commit, or while a release runs. A run is run again only once it has ended, so
  the X can stand until the attempt's other jobs do.
- **No more than five macOS jobs at once**, GitHub's limit for an account, past which jobs wait and are cancelled. A
  push or a pull request holds its macOS jobs back while a release of another commit runs (`ios-release-inputs`).
- Every desktop leg starts the built app image before publishing (ProGuard breaks things only running them shows) in an
  empty data directory, and walks it through the app links; `tests.yml` starts every one of them too.

### Release notes and per-store switches

`publish-all.yml` reads hidden comments in the release description (format in its header).

- `whats-new` blocks are named by the language alone: a country in the tag stops the release, since each store's
  locales are filled in from the language. `submit: false` leaves a draft, except on the Microsoft Store.
- **Anything unreadable is not taken as absent**, since every default is the stronger action: it stops the release
  before any build. Notes over App Store Connect's 4 000 or Partner Center's 1 500 characters stop it; over Play's 500
  is a warning.
- Text is carried as is; only the hand-dispatched form's `\n` is expanded. A language without a block gets the English
  notes.
- Play's `update_priority` decides whether the old version announces the new one: `ui/update/CLAUDE.md`.

### Store listings are written by the release

- Every store's listing text comes from `documentation/store-listings/<store>/<language>.md` (`store_listings.py`). **The
  files are the only source of truth**: text edited in a console is overwritten by the next release.
- **Keyed by language, locales from the store**: a language is written into every store locale of it, so a regional copy
  added in a console is filled with no code change; a store locale of a language the app lacks is left alone.
- **A language's first listing is created by the release** where a store lacks it (asked of the store, never worked out
  from git). Partner Center takes no listing without screenshots, so there a run without the rendered images stops
  before changing anything. A new app language turns `screenshots` on where absent and stops the release where it says
  `screenshots: false` or a store's `listings: false`.
- **Never touched**: the Mac's App Sandbox Information (not in the API). A language's Microsoft title is reserved in
  Partner Center before its listing is first written.

### Screenshots are rendered and published by the release

- **`<!-- screenshots: true -->`**: the one switch whose default is the weaker action (false), since the render costs an
  hour of macOS runners and replaces what every store shows.
- `screenshots.yml` renders Apple's chrome on macOS (SF Pro is only there), the rest on Linux, each job two processes
  with a timeout and the build's daemons stopped first (a macOS runner has 7 GB). Every part is checked against its
  store's rules (`store_images.py --check`) before upload. It publishes nothing and needs no secret.
- **Every store that shows images waits for the new images**: a failed render holds them back until finish-release.yml
  renders again. Each store script replaces a set by emptying and refilling it (idempotent on a rerun); a set the run
  has no images for is left alone; a store whose `listings` are off keeps its images. App Store Connect submits only
  once every image is processed.
- Still by hand: `store_images.py`'s `MANUAL`. Microsoft's poster and box art are rendered into every language's folder,
  since Partner Center keeps images per listing.
- `website-images.yml`'s website job fails on an image no page shows and shares `publish-web.yml`'s concurrency group.
- **A store dispatched by hand** publishes images only from a `screenshots_run` that rendered the commit being built.

## The workflows

- **Every Gradle build goes through `gradlew_retrying.sh`**, which retries a failed download (Central answers the
  runners' shared addresses with 429 now and then, which Gradle does not retry) and a daemon that died; any other
  failure ends the step. `ios-release` links the framework through it before `xcodebuild`, whose build phase starts
  Gradle on its own.
- **The jobs that start a release build are bounded** (`timeout-minutes`, about twice their longest run), and the steps
  that drive the app more tightly, so a hang fails the step and its screen is still uploaded (a job that times out is
  cancelled, its `if: failure()` steps skipped); raise a bound when a job's usual time grows, never remove it.
- Claude Code, on the Anthropic credits: `fix-issues.yml` and `roadmap-item.yml` by hand, skipping work needing iOS or
  `.github/workflows/`; `ui-test-gaps.yml` daily, failing on a bug it leaves unfixed but never on the API
  credit running out. Each rebases onto main and pushes it (a branch on a conflict) and dispatches `tests.yml`.
- The desktop's web view helper compiles only for the machine Gradle runs on, so `tests.yml` compiles each operating
  system's on its own runner; `CI` makes a missing toolchain fail it (`app/desktop/CLAUDE.md`). The MIDI helper needs no
  step of its own: `desktopTest` compiles it on macOS and Windows.
- `android-release` is the only run of shrunk Android code before a release. It cannot press a widget's button, so
  `check_reflected_constructors.py` reads R8's `seeds.txt` for every `ActionCallback`'s constructor, which Glance calls
  by reflection, and WorkManager's database's, which nothing on the emulator opens. The start checks' links name the demo library's files, so a renamed demo song is renamed in all three
  scripts.
- **Every release build's start check also has it tour itself** (`ScreenTour`), waiting, bounded, for its verdict
  before its last links (the editor's draft they leave has the app ask before later ones).
- **The release builds' flows**: Android and iOS share Maestro flows (`.github/flows`), which find what they press by
  what the app tells screen readers; the web's are `run_web_flows.mjs` over DevTools, since Maestro's web driver reads
  only the DOM, never Compose's canvas. Every launch is marked as automated, checked of every process at the end.
  Maestro is a pinned release checked against its SHA-256, its analytics off. **A wait is for a condition, bounded,
  never a time**, and a failure prints the screen. The flows find English texts, so a string they press is renamed there
  too.
- **The random use of the Android release build** (`random_android_run.py`) goes red only for the app: a fault of the
  emulator's own is a warning (`excuse`), since a run red for nothing teaches people to rerun. A crash known to be
  Compose's gets an excuse naming its ticket, never a workaround. So it is with the text gestures on the iOS one
  (`run_ios_gestures.sh`), an XCUITest in a project of its own: a scheme in the app's would replace its automatic one.
  The iOS flows run once more from the fresh install where Maestro lost its driver, never where a step of theirs failed.
- `check_regexes.py` stays beside the device tests: it reads every expression in seconds, a device only those a test
  builds. Test tasks run unqualified, so a new module's tests run with no workflow change.
- **iOS tests run debug test binaries**, split over two runners; only runs from scratch (a release no push run tested)
  use the release ones, over three, since linking every module's keeps the runner busy for well over an hour.
  `tests.yml` asks for no more than five macOS jobs. `simctl openurl` waits on a confirmation nothing answers, so each
  link is a start of its own.
- **The UI tests are split over two Linux jobs by time** (`campfire.uiTests.part`): `ui-tests-slowest` runs the few classes
  `tools/screenshots/build.gradle.kts` names, `test` every other one, a new one included. The Mac runs them whole.
- `ios-tests.yml` runs no link of its own: its tests compile every module's iOS code, and `ios-release` links the
  framework the store gets.
- **`ios-release` is left out where it could only repeat itself**: its release link is not cacheable and takes about an
  hour. A push to `main` whose build started leaves a cache entry keyed by the hash of every file that may reach the iOS
  app (`ios_release_inputs.py`: everything but what it names as never read, so a new folder counts until named there);
  a run that finds it skips the job, and `job_verdict.py` counts that as passed. Content decides, never what a push
  changed; a run from scratch never looks.
- `publish-web.yml` `rsync --delete`s the distribution over the website's `app/`, a folder holding only the
  distribution.
- **`live-versions.yml`** writes `latest/` from what each channel serves now (`live_versions.py`), chained, since
  scheduled runs come rarely and Apple's review takes days. **Requests stay apart**: the website only ever requests
  `versions.json`, the apps only their own `<platform>/<versionName>.json`, so the stats dashboard counts daily active
  devices from those paths alone. A Play edit is deleted, never committed, and not read while a job publishes to Play,
  which keeps one edit open. **Before a release raises a platform's oldest operating system, the release before it has to
  be live in that platform's store**: every older version is told of that one from then on. A channel that cannot be read keeps its entry and the run ends red after writing the rest;
  while every entry already names GitHub's latest release, only GitHub is asked, so a store's outage between releases
  cannot turn a run red. Its concurrency group is its own (in `campfire-website` a waiting scheduled run would cancel a
  release's waiting job), so every job pushing to the website takes a refused push again.

### Gradle's caches

- **Plain `actions/cache` entries only** (MIT). Never setup-gradle's caching (its default provider is proprietary; it
  stays only to check the wrapper jar) nor any other closed or paid cache service.
- **Each `tests.yml` job has a build cache entry of its own** (the screenshots' render and `ui-tests-slowest` only read
  the unit tests'), restored as the newest of its job's, so a changed build file still starts warm. Only a push to `main`
  saves one, holding only the entries its tasks read or wrote this run.
- `prune-caches.yml` is a workflow of its own for `actions: write`, which the call from `publish-all.yml` cannot grant.
- **Budget**: within the 10 GB past which GitHub evicts the least recently used (about 7 GB in use).
- **A cached result cannot differ from a run**: every test task declares the files, variables, and platform it depends
  on (`gradle/build-logic/CLAUDE.md`). A release's tests from scratch use no build cache.
  The publish workflows name no build cache.

### `publish-linux.yml`

- appimagetool and the AppImage runtime are pinned releases checked against their SHA-256. The AppImage is built after
  the `.deb` is attached, so its failure withholds only the AppImage.
- Runs on the **oldest** supported Ubuntu: a `.deb` depends on the system libraries it was built against.

### `publish-windows.yml`

- Submits the unsigned `.msix` (the Store signs it), building on the last published submission. Green means submitted,
  not certified.
- **A draft started in Partner Center stops the run**, untouched: the API cannot change a submission it did not create.
- **Always submitted, no `submit` switch**: Partner Center applies nothing in an API-made draft until the API commits
  it, and one changed in Partner Center may never be committed by the API again.
- A committed submission with this version is left alone (reruns succeed).
- Auth: a federated credential trusting GitHub's OIDC token for the `microsoft-store` environment, **no secret**:
  nothing expires.

### `publish-macos.yml` and `publish-ios.yml`

- A store-signed Mac build only starts under TestFlight, so the start check runs on an ad-hoc-signed copy with the same
  entitlements minus the two naming the App ID.
- `pkg_allowed_os_versions.py` re-signs the `.pkg` allowing only `LSMinimumSystemVersion`: jpackage adds 10.11, which
  App Store Connect refuses (90264). A workflow step, not a build task, so a hand dispatch fixes a package built from an
  existing tag.
- iOS profiles are `app_store_signing.py`'s, never one Xcode made, which manual signing refuses. Xcode starts Gradle
  without properties, so the sync key goes into `local.properties`. The extensions' App IDs are registered in the
  developer portal by hand, once each.
- An existing draft is used as is, release option kept. Another version still waiting for Apple leaves the build in
  TestFlight and the run red. Green means submitted, not approved.

### Apple signing

- **Nothing Apple signs with expires.** Secrets hold only keys; `app_store_signing.py` creates certificates and profiles
  for the same key when none exists or the newest has under two months left.
- **xcodebuild never gets the API key** (no `-allowProvisioningUpdates`): automatic signing makes a certificate on every
  runner, its key lost with the runner, until the team's limit refuses the archive. Kubriko's iOS workflow too.
- **Kubriko shares the same key and secrets**: Apple allows two Apple Distribution certificates per team, one shared and
  one free for renewal. A certificate made by hand in Xcode takes the free slot (a 409 on creation means that).
- **Never revoke the signing key's certificates**: any build not yet approved becomes an invalid binary (ITMS-90238).
  **Never revoke a Developer ID certificate** either: that breaks every downloaded copy.

### `publish-android.yml`

- `play_store_release.py` does everything in one Play edit, one review; standard library only, the JWT signed by
  `openssl`.
- **An APK, not a bundle**: the Play listing predates the bundle requirement, so an App Bundle would be rejected.
