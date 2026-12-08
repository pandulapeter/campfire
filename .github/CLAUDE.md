<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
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
  quotes). Each job removes what it wrote of them (`local.properties`, the keystore, keys, keychains, and profiles) in a
  last `if: always()` step, "Clean up credentials".
- Every build passes `campfire.dropbox.appKey` from `DROPBOX_APP_KEY`; each workflow, and `publish-all.yml` first, refuses
  to start without it (a build without it silently has no sync). The check lives in the workflows, not Gradle, because
  the empty checked-in default must keep building a fresh clone.
- Google Drive's values (`GOOGLE_DRIVE_*`) go only to the platforms that use them (the key everywhere, a client per
  platform, none on Android), and nothing refuses to start without them until the release that turns Google Drive on;
  until then a build without them simply offers no Google Drive, and one with them neither, while
  `campfire.googleDrive.offered` stays off in `gradle.properties` (that release turns it on).

## Releases

- **Publishing a GitHub release is the release**: `publish-all.yml` answers a published release (not a pre-release).
  Before any build it checks that the tag equals the commit's `campfire.versionName` and that `campfire.buildNumber` is
  higher than the last published release's (stores would refuse a reused one only after the other builds went out),
  runs the tests, and calls the publishing workflows.
- **No store waits for another platform**: each waits for the shared tests and its own (`passed_tests.py`, in `tests.yml`'s
  `passed`), and for its own images. A caller hears of nothing before every job it called is done, so `publish-all.yml`
  calls `tests.yml` and `screenshots.yml` twice, `part: others` and `part: apple`: a shortage of macOS runners delays the
  App Store, the Mac App Store, and the website's and README's images, nothing else.
- Each workflow can be dispatched by hand. It builds the tag's code, but `.github/scripts` and `.github/actions` come
  from the commit the workflow runs from — dispatching from a branch with `release_tag` set is how a script fix reaches
  an existing tag.
- **A release carries only what no official channel offers**: just the Linux `.deb` and AppImage. The Mac App Store build is the Mac
  build (Apple silicon only), the Microsoft Store build the Windows one; `packageReleaseMsi` and `packageDmg` still build
  but nothing publishes them.
- **A macOS job GitHub finds no runner for gets two more tries**: GitHub cancels it after a quarter of an hour or more,
  without a step run ("not acquired"). `find-unacquired.yml`, called after each macOS job and after its second try
  (`-again`, then `-third`), asks the API whether it never started (`unacquired_jobs.py`: cancelled, no runner, no step)
  and waits (20, then 60 minutes) before the next, since a retry made at once is cancelled too. Never by
  `needs.<job>.result`: dependents are told `abandoned` for such a job, a value GitHub does not document. `!cancelled()`
  stays true for them, and false in a run cancelled by hand or by a newer push. The cancelled job fails its workflow for
  good, so `publish-all.yml` reads outputs, never results.
- **A release finishes itself**: `finish-release.yml` re-runs the latest one's failed jobs about hourly, for a day, until `publish-all.yml`'s
  closing job passes, so every store job must be safe to run again. It starts itself again (`workflow_dispatch`, an event a
  workflow's own token may cause), since scheduled runs come hours late or never.
  A store still busy with another version fails the step "Wait for the store to take another version"
  (`store_takes_version.py`), which is tried again all day; after that, "Re-run failed jobs" on the release (for 30 days)
  or a hand dispatch submits it.
- **No more than five macOS jobs at once**, GitHub's limit for an account, past which jobs wait and are cancelled:
  `desktop-release-macos` runs after `test-macos`, and a release renders Apple's images after its macOS tests.
- Every desktop leg starts the built app image before publishing (ProGuard breaks things only running them shows, see
  `app/desktop`) via `.github/scripts/start_release_build.sh`, in an empty data directory, and walks it through the
  app links Android's check follows, each handed over by a second start as the system opens one. `tests.yml` starts
  every one of them too, as its publishing workflow does: Linux amd64 in `compile`, and `desktop-release-macos` (the
  ad hoc signed sandboxed copy), `desktop-release-windows` (the image the `.msix` packages), and
  `desktop-release-linux-arm64` (on the oldest Ubuntu, as `publish-linux.yml` builds it).

### Release notes and per-store switches

`publish-all.yml` reads hidden comments in the release description (format in its header): the `whats-new` notes (one
block per app language, named by the language alone: a country in the tag stops the release, since each store's
locales are filled in from the language), Play's `update-priority`, a `submit` and a `listings` switch per store
(`submit: false` leaves a draft, except on the Microsoft Store, which is always submitted; `listings: false` writes only the notes), and `screenshots` (below).

- Anything unreadable is not taken as absent, since every default is the stronger action: an unknown store, a switch
  other than `true`/`false`, a priority outside 0–5, a `whats-new` block in a language the app lacks, or notes over
  App Store Connect's 4 000 or Partner Center's 1 500 characters stop the release before any
  build. Over Play's 500 is a warning (Play gets the lines that fit).
- Text is carried as is, backslashes included; only the hand-dispatched form's `\n` is expanded.
- Fallbacks: the visible description without markdown and HTML (the store badges), then "Bug fixes and
  improvements.", or (hand dispatch with nothing given) the commit log since the previous tag. A language without a
  block, and every language of notes typed into a hand dispatch, gets the English notes. iOS, macOS, and Windows
  dispatched with no notes read the release's description instead, every language's; Android too, and its
  `notes_from_release` names another release to read them from (a hotfix with no release of its own).
- Play's `update_priority` decides whether the old version announces the new one: `:presentation:feature-settings`'
  `ui/update/CLAUDE.md`.

### Store listings are written by the release

- Every store's listing text comes from `documentation/store-listings/<store>/<language>.md`
  (`.github/scripts/store_listings.py`: `FIELDS` maps each heading to the API's field, `MANUAL` lists what stays by
  hand). The files are the only source of truth: text edited in a console is overwritten by the next release.
- **Keyed by language, locales from the store**: a language is written into every store locale of it (`fr-FR` and
  `fr-CA` alike), so a regional copy added in a console is filled with no code change; a store locale of a language the
  app lacks is left alone with a warning. A store code that is not the ISO 639-1 code needs an entry in `ALIASES`.
- **A language's first listing is created by the release**, in each store that lacks it (asked of the store, never
  worked out from git), at the locale `LOCALES` names: Play's in the edit, App Store Connect's version and app info
  localizations (the privacy policy the website's page in that language, else the English one), and a Partner Center
  listing copied from the English one with its own text. Partner Center takes no listing without screenshots, so there
  a run without the rendered images stops before changing anything; Play and App Store Connect create it anyway.
  `prepare` compares the app's languages with the previous release's tag: a new one turns `screenshots` on where it is
  absent and stops the release where it says `screenshots: false` or a store's `listings: false`.
- **Never touched**: the Mac's App Sandbox Information (not in the API). The Microsoft title is written from each
  language's file, so a language's name is reserved in Partner Center before its listing is first written.
  Apple's copyright, URLs, and review notes come from `en.md`; each language's support and
  marketing URL is the website's page in that language (`/<code>/` before the path) where it answers, else English.

### Screenshots are rendered and published by the release

- **`<!-- screenshots: true -->`** in the description: the one switch whose default is the weaker action (false),
  since the render costs an hour of macOS runners and replaces what every store shows. Read as strictly as the others.
- **`screenshots.yml`** renders from the tag: the devices with Apple's chrome on three macOS runners (SF Pro is only on
  macOS), the rest on Linux runners (`--apple-chrome`), each job two processes with a timeout and the build's daemons
  stopped before it renders (a macOS runner has 7 GB). Each part is framed on Linux (`--frame store --stores`), its images
  checked against their store's rules (`store_images.py --check`: count, sizes, alpha, file size, every language, and every
  framed file named by `SETS` or `MANUAL`), drawn as contact sheets (`contact_sheets.py`), and uploaded as an artifact kept
  90 days: `screenshots` (Google Play, Microsoft) and `screenshots-apple` (Apple's stores, `website/`, `readme/`). The
  summary lists the images left to upload by hand. Dispatchable by hand on any ref; it publishes nothing, needs no secret.
- **A store waits for its new images**: a failed render holds it back until a later run makes them.
  Each store script replaces a set by emptying and refilling it (idempotent on a rerun); a set the run has no
  images for is left alone; a store whose `listings` are off keeps its images.
- **By store**: Play replaces phone, 7" and 10" screenshots and the feature graphic in the release's edit. App Store
  Connect replaces the 6.9" iPhone, 13" iPad, and Mac sets of each localization, and the iPhone Duo's, the header, and the
  search results image through its asset library (`app_store_assets.py`), and submits only once every image is processed. Partner Center replaces the desktop screenshots, the poster, and the box art in the submission it
  commits.
- **Still by hand** (`store_images.py`'s `MANUAL`): Play's Chromebook and foldable screenshots and icon. Microsoft's poster and box art are
  rendered into every language's folder, since Partner Center keeps images per listing, and replaced with the
  screenshots.
- **The website and the README**: `website-screenshots` rsyncs the artifact over the website's `assets/screenshots/`
  (`--delete`; a language without pages there yet is skipped with a warning), replaces `og-image.jpg`, runs its
  `stamp.py`, fails on an image no page shows, and commits; it shares `publish-web.yml`'s `campfire-website` concurrency
  group. `readme-screenshots` commits `documentation/screenshots/01–06.webp` to main, rebasing on a refused push.
- **A store dispatched by hand** publishes images only with `screenshots_run`: a run's ID whose artifact to take
  (`.github/actions/screenshots`), refused unless that run rendered the commit being built.

## The workflows

- **Every Gradle build goes through `.github/scripts/gradlew_retrying.sh`**, which runs it again (up to three times,
  a minute apart, then two) when its output names a failed download: Maven Central answers the runners' shared
  addresses with 429 now and then, which Gradle does not retry. The runs again read Google's mirror of it
  instead. A daemon that died under it is run again at once, the JVM's crash report summarized in the log first.
  Any other failure ends the step at once. `ios-release` links the framework through it before `xcodebuild`, whose
  build phase starts Gradle on its own.
- **The jobs that start a release build are bounded** (`timeout-minutes`, about twice their longest run), and the steps
  that drive the app more tightly, so that a hang fails the step and its screen is still uploaded (a job that times out
  is cancelled, its `if: failure()` steps skipped); raise a bound when a job's usual time grows, rather than removing it.
- `tests.yml`'s `compile-ios` runs no link of its own: its tests compile every module's iOS code, and `ios-release`
  links the framework the store gets.
- Claude Code, on the Anthropic credits: `fix-issues.yml` (by hand) lands the plans in `documentation/issues/` in the
  README's merge order (or `EXECUTION.md`'s), skipping one needing iOS or `.github/workflows/`; `ui-test-gaps.yml`
  (daily) writes UI tests for `presentation` code none runs (`ui_test_gaps.py`): what changed since the tag
  `ui-tests-covered` first, then a different slice of the older gaps each run. Each rebases onto main and pushes it (a
  branch on a conflict) and dispatches `tests.yml`; a bug `ui-test-gaps.yml` leaves unfixed goes in a file of its own,
  and only that fails the run.
- The desktop's web view helper is compiled only for the machine Gradle runs on, so `tests.yml` compiles each
  operating system's on its own runner (Linux in `compile` and `desktop-release-linux-arm64`, macOS in `compile-ios`
  and `desktop-release-macos`, Windows in `test-windows` and `desktop-release-windows`). `CI` makes a missing toolchain
  fail it, there and in every desktop package a release builds (`app/desktop/CLAUDE.md`).
- `tests.yml`'s `android-release` starts `assembleRelease` (R8 full mode, as Play gets it) on an emulator with
  `.github/scripts/start_android_release_build.sh`, the only run of shrunk Android code before a release. It follows
  the app links by the demo library's file names, so a renamed demo song is renamed there too. It cannot press a
  widget's button, so `check_reflected_constructors.py` first reads R8's `seeds.txt` for the constructor of every
  `ActionCallback`, which Glance calls by reflection. `compile` loads the web
  distribution in headless Chrome at the address of every screen those links open (`start_web_release_build.mjs`),
  and the desktop checks follow the same links, so the demo's names are in all three scripts.
- **Every release build's start check also has it tour itself** (`ScreenTour`, `presentation/shell`'s `ui/CLAUDE.md`):
  desktop with `--campfire-screen-tour`, Android with `setprop debug.campfire.screen_tour true`, iOS with
  `-CampfireScreenTour YES`, the web with a global set through DevTools. Each script waits, bounded, for the tour's
  "passed" or "failed" line, before its last links (the editor's draft they leave refuses later starts).
- **The release builds' flows**: after the Android, iOS, and web start
  checks, `tests.yml` drives the same build through a first launch and a second start, two song files handed over (the
  second while the first is open), and a song typed in the editor. Android and iOS share one set of Maestro flows
  (`.github/flows`), which find what they press by what the app tells screen readers; `run_android_flows.sh` and
  `run_ios_flows.sh` clear or reinstall the app and hand the files over between flows as the platform does (a VIEW
  intent naming a MediaStore document; an "Open with" launch, `-CampfireOpenLink`, then a share left in the App Group's
  `ShareInbox` with its Darwin notification), every launch marked as automated as the start checks' are, which both
  platforms' scripts check of every process in the app's log at their end (`marked_launches.py`). Maestro is a pinned
  release checked against its SHA-256 (`install_maestro.sh`), its analytics off. Its web driver reads only the DOM, never Compose's canvas, so the web's
  flows are `run_web_flows.mjs`, over the DevTools protocol: Compose's accessibility mirror (`#cmp_a11y_root`), touches,
  keys, and a file drop. Android's run on the emulator started again (a step of its own). A wait is for a condition,
  bounded, never a time, and a failure prints the screen and uploads what it saw. The flows find English texts, so a
  string they press is renamed there too; the files are `tools/screenshots`' test songs, which `ios_release_inputs.py`
  counts.
- `tests.yml`'s `test-android` runs every module's common tests on an API 34 emulator (`connectedAndroidDeviceTest`,
  unqualified). `check_regexes.py` stays: it reads every expression in seconds, a device only those a test builds.
- `tests.yml`'s `test-web` runs every module's common tests on Kotlin/Wasm in headless Chrome (`wasmJsBrowserTest`,
  unqualified, so a new module's are run with no workflow change), the web storage's contract over OPFS among them;
  the Karma configuration they share is `gradle/karma.config.d` (`gradle/build-logic/CLAUDE.md`).
- `tests.yml`'s `compile-ios` runs every module's tests on the iOS simulator (`iosSimulatorArm64Test`, unqualified),
  split over two runners (`campfire.iosTestShard`; a test link never comes from the build cache; three in a run from
  scratch), each leg retried alone when it gets no runner: GitHub runs five macOS jobs of an account at once, so
  `tests.yml` asks for no more than five on a push or a pull request, where a sixth waited some twenty minutes;
  from debug test binaries on a push or a pull request, from optimized ones, as the app ships, only in the runs from
  scratch (`CAMPFIRE_BUILD_CACHE` `off`: a release's), which set `campfire.iosTestBuildType=release`,
  since linking every module's optimized test binary keeps the three-core runner busy for well over an hour
  (`gradle/build-logic/CLAUDE.md`). No test may compare a time with a fixed bound, which only one binary type meets;
  each compares one run's times (root `CLAUDE.md`'s Tests). `ios-release` builds the app as `publish-ios.yml` archives
  it (Release, the release framework) for the simulator, signed ad hoc (whose entitlements the simulator reads), and
  starts it with `start_ios_release_build.sh`, following the app links Android's script does once the onboarding, which
  refuses them, is marked done in `preferences.json`, each by a start of its own that names it (`-CampfireOpenLink`:
  `simctl openurl` waits on an "Open in" confirmation nothing answers). A runner's simulator is slow to start and end,
  so each step waits (bounded) for what it expects, every link for the app's "App link opened" line, and a failure
  prints the simulator's own log of the app.
- **`ios-release` is left out where it could only repeat itself**: Kotlin/Native's release link is not cacheable and
  takes the runner about an hour (ten minutes on an M4 Pro), more than twice any other job of a push.
  `ios-release-inputs` (Linux) hashes every file that may reach the iOS app or the check
  (`ios_release_inputs.py`: everything but what it names as never read, so a new folder counts until named there),
  and a push to `main` whose build started leaves a cache entry of a few bytes, `ios-release-started@<hash>`. A push or a pull
  request that finds it skips the job, and `passed` counts that as passed; a run from scratch never looks. Content
  decides, never what a push changed: a run cancelled by a newer push left no entry. `prune-caches.yml` leaves the
  entries alone; GitHub drops one nothing read for a week, after which the job runs once more.
- `publish-web.yml` `rsync --delete`s the distribution over `app/` of the `campfire-website` repository
  (https://campfire-songbook.com/app/), a folder that holds only the distribution (`app/daily/build.json`, the copy the
  web app asks on its first launch of each UTC day, among it).
- **`live-versions.yml`** (hourly, as far as GitHub keeps to it, and by hand, asking once; and a chain started by every
  `publish-all.yml` run or the `chain` input, since scheduled runs came about three a day and Apple's review takes
  days: one run asks every 20 minutes for five hours, then starts the next, until every channel serves the latest
  release or that release is a week old, in a concurrency group of its own so it never holds up the others) writes every entry of
  `latest/versions.json`, and `latest/<platform>/<versionName>.json` (the platform's entry) for every platform but the
  web (whose own `app/build.json` check is its update check) and every tag from 5.0.0 on. **Requests stay apart**: the
  website only ever requests `versions.json`, the apps only their own `<platform>/<versionName>.json`, once a UTC day,
  so the stats dashboard counts daily active devices from those paths alone (the web's from `app/daily/build.json`). Each
  entry is what its channel serves now (`live_versions.py`): App Store Connect's `READY_FOR_SALE` version per platform, Play production's
  `completed` release (a staged rollout counts once completed; the edit is deleted, never committed), the Microsoft
  Store's last published package (5.8.1.0 written 5.8.1; in the `microsoft-store` environment, whose lack of protection
  rules lets a scheduled run use it), and GitHub's latest release for the web and, once the `.deb` of both architectures is attached (no error before), Linux. A channel that cannot be read keeps its
  entry and the run ends red after writing the rest. While every entry already names GitHub's latest release (no store
  can be ahead of it), only GitHub is asked, so between releases a store's outage cannot turn a run red. Only `latest/` is written (the pages fetch `versions.json`
  themselves, so no `stamp.py`), and committed only when a file changed.
  Its own concurrency group, not `campfire-website` (where a scheduled run waiting would cancel a release's waiting
  job), so every job pushing to the website takes a refused push again: this one and `publish-web.yml` redo their
  change on the newest commit, `website-screenshots` rebases (it never touches `latest/`).

### Gradle's caches

- **Plain `actions/cache` entries only** (MIT): `.github/actions/setup-jdk` restores them, `save-gradle-cache` saves
  them after a job's last Gradle build. Never setup-gradle's caching (its default provider is proprietary; it stays only
  to check the wrapper jar) nor any other closed or paid cache service.
- **Each `tests.yml` job has a build cache entry of its own**, `gradle-build-cache-<job>-<runner>@<run>`, restored as
  the newest of its job's, so a changed build file still starts warm. Only a push to `main` saves one (`CAMPFIRE_BUILD_CACHE`
  `write`; a PR or a dispatch reads), holding only the entries its tasks read or wrote this run: what was restored is
  a read-only second cache (`restored-build-cache.init.gradle`), from which Gradle copies what it uses into the saved one.
- **Shared per runner type**: the dependencies and the wrapper's Gradle (`gradle-dependencies-<runner>@<build files>`,
  saved by `compile`, `desktop-release-linux-arm64`, `test-windows`, and `compile-ios`'s first leg where the key is new) and the
  Kotlin/Native toolchain with the platform libraries' debug caches (`kotlin-native-macOS-ARM64@<Kotlin>+debug-caches`,
  saved by `compile-ios`, read by `ios-release`).
- `prune-caches.yml` (after every `tests.yml` run on `main`, a workflow of its own for `actions: write`, which the
  call from `publish-all.yml` cannot grant) deletes every entry a newer one of its group replaced
  (`superseded_caches.py`).
- **Budget**, within the 10 GB past which GitHub evicts the least recently used: the dependencies about 0.7–0.9 GB a
  runner type (3.5 GB), the Kotlin/Native toolchain about 0.45 GB without the platform libraries' debug caches the test
  links add (not yet measured), and fourteen build cache entries of a job's working set each, a few hundred MB (every test of the desktop, the browser, and the simulator together, with their
  compilations and links, is 0.3 GB): about 7 GB in use. Between a run's saves and its pruning the replaced build cache
  entries are there too; past the cap, those are what GitHub evicts first, since nothing restores them.
- **A cached result cannot differ from a run**: every test task declares the files, variables, and platform it depends
  on (`gradle/build-logic/CLAUDE.md`). A release's tests (`publish-all.yml` calls with `fresh`, true by default) are `off`: no build cache restored or saved, and `org.gradle.caching=false` in Gradle's own properties, so
  everything compiles and every test runs. What runs the app (the release builds' start checks, the Android device
  tests) is a workflow step or an uncacheable task, run every time (`ios-release` but for files it already started,
  above). The publish workflows name no build cache.

### `publish-linux.yml`

- The `.deb` and AppImage on amd64 and arm64 (jpackage only packages for its own machine), attached to the release —
  the only way Linux is distributed.
- appimagetool and the AppImage runtime are pinned releases checked against their SHA-256 in the matrix; a bump takes
  the new digests from the release page. The AppImage is built and start-checked (extracted, as the runner has no
  FUSE) after the `.deb` is attached, so its failure withholds only the AppImage.
- Runs on the **oldest** supported Ubuntu: a `.deb` depends on the system libraries it was built against.

### `publish-windows.yml`

- Submits the unsigned `.msix` (the Store signs it) with `.github/scripts/microsoft_store_submission.py`, which finds
  the app by package identity name and builds on the last published submission, writing "What's new" and the listing
  fields into every language's `baseListing`; the rest goes back as it came. Green means submitted, not certified.
- **A draft the script made whose commit failed** is reused: only package, "What's new", and listing text replaced.
- **A draft started in Partner Center stops the run**, untouched: the API cannot change a submission it did not create.
  Finish it there with the run's `.msix` artifact, or delete it.
- **Always submitted, no `submit` switch** (a `microsoft-store submit` comment stops the release): Partner Center
  applies nothing in an API-made draft (text, package, or images) until the API commits it, and Microsoft warns that
  one changed in Partner Center may never be committed by the API again. An uncommitted draft the script made is taken
  up by the next run.
- A committed submission with this version is left alone (reruns succeed); one with another version stops the run before
  the build ("A release finishes itself"). A release run again also leaves its published version alone; a hand dispatch
  submits it once more (new images, say).
- Auth: Microsoft Entra application with the Manager role and **no secret** — a federated credential trusts GitHub's
  OIDC token for `repo:pandulapeter/campfire:environment:microsoft-store`, hence the `microsoft-store` environment and
  `publish-all.yml`'s `id-token: write`. Nothing expires.

### `publish-macos.yml` and `publish-ios.yml`

- macOS: `packageReleasePkg` on Apple silicon (asking for the `.pkg` is what signs and sandboxes it). A store-signed
  build only starts under TestFlight, so the start check runs on an ad-hoc-signed copy with the same entitlements minus
  the two naming the App ID. The `build_number` input re-uploads a release under a new number; `upload` off builds
  nothing and only writes the listing of the build already uploaded under that number (iOS too).
- macOS: `pkg_allowed_os_versions.py` leaves the `.pkg`'s Distribution allowing only the app's `LSMinimumSystemVersion`
  and signs it again: jpackage adds 10.11, which App Store Connect refuses (90264). It is a workflow step, not a build
  task, so a hand dispatch fixes a package built from an existing tag.
- iOS: archived with the App Store profiles of the app, the share extension, and the widgets (`app_store_signing.py
  profile`, never one Xcode made, which manual signing refuses), uploaded to TestFlight. Xcode starts Gradle without
  properties, so the sync key goes into `local.properties`, which the version build phase also reads (last value wins)
  — how the `build_number` input works without a commit. The extensions' App IDs (`.ShareExtension`, `.widgets`), each
  with the App Group, are registered in the developer portal by hand, once each; a profile made through the API
  carries them, and the script stops on an App ID that is missing.
- `.github/scripts/app_store_submission.py` puts the build and "What's New" (not on a platform's first version) on the
  version, writes the listing (on iOS also the app info's name and subtitle; the Mac shares the app record), and
  submits; `submit` off stops before submitting. A name another app holds fails the run before submitting; with no
  editable app info (a version in review) the name and subtitle wait, with a warning.
- An existing **draft** is used as is: only build, "What's New", listing text, and (with the rendered images)
  screenshots replaced, release option kept, submitted in its existing review submission.
- Already in review with this build: left alone; with another build of this version: a warning. Another version still
  waiting for Apple: the build stays in TestFlight and the run is red ("A release finishes itself"). Green means
  submitted, not approved.

### Apple signing

- **Nothing Apple signs with expires.** Secrets hold only keys: `APPLE_SIGNING_KEY` (unencrypted PEM) and the App Store
  Connect API key (`APP_STORE_CONNECT_KEY_ID`, `_ISSUER_ID`, `_PRIVATE_KEY` — the `.p8` text, not base64, an Admin key).
  `.github/scripts/app_store_signing.py` finds each certificate type made for the signing key (matched by public key)
  and creates a new one for the same key when none exists or the newest has under two months left; profiles likewise.
- **xcodebuild never gets the API key** (no `-allowProvisioningUpdates`): automatic signing makes a certificate on
  every runner, its key lost with the runner, until the team's limit refuses the archive. Kubriko's iOS workflow too.
- **Kubriko shares the same key and secrets**: Apple allows two Apple Distribution certificates per team, one shared and
  one free for renewal. A certificate made by hand in Xcode takes the free slot (a 409 on creation means that).
- **Never revoke the signing key's certificates**: a revoked certificate makes any build not yet approved an invalid
  binary (ITMS-90238). **Never revoke a Developer ID certificate** either: that breaks every downloaded copy.

### `publish-android.yml`

- `.github/scripts/play_store_release.py` does everything in one Play edit, one review: the APK and its mapping onto
  production (a draft with `submit` off), the update priority, the notes per locale (cut to 500 at a line boundary),
  the listing text, the images (with the rendered ones), new languages' listings, and the commit. Standard library only, the JWT signed by `openssl`.
- **An APK, not a bundle**: the Play listing predates the bundle requirement and was never migrated; `bundleRelease`
  would be rejected.
