<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Campfire

Kotlin Multiplatform app (Android, iOS, JVM desktop, and wasmJs web; Compose UI shared by all) for viewing and editing
song lyrics and chords, with a metronome, a tuner, and chord diagrams. The app owns a library folder of plain
[ChordPro](https://www.chordpro.org) files, filled by the editor or by importing ChordPro, plain text, PDF, Word, ABC
tunes, MusicXML scores, zip archives, and other apps' songs and backups. Every module, `:presentation` source set, and package with
something the code cannot say has its own `CLAUDE.md`; read the nearest one before changing code there.

Working with the owner: @.claude/working-style.md

**The user is the owner only where `git config user.name` is Pandula Péter.** Anyone else is a contributor: then
`CONTRIBUTING.md` (With a coding agent) goes before the working style and the skills wherever they differ.

## Privacy: what reaches the network

Only these, all in `:data:source:remote:implementation`, the only module that makes a network call:

- **Sync**, off until the user connects their own cloud folder in Settings (Dropbox, or Google Drive through
  `www.googleapis.com`, `oauth2.googleapis.com`, and `accounts.google.com`; Android gets Drive's token from Play
  services); no Campfire server exists. While the app is in front it watches the folder's change feed (Dropbox: one
  long poll held open; Google Drive: a poll every 30 seconds).
- **Cover images**: downloaded once from the address a song file names (public `https` hosts only, never the local
  network) and kept on the device; an address answering with no cover is remembered as such. On Android and iOS, once
  a home screen widget is placed, the covers of the songs it can show are fetched for its thumbnails.
- **Cover search and song details lookup**: MusicBrainz and the iTunes Search API, only from the sheet the user opens
  for them; the "Cover art" and "Online song details" switches in Settings → Features remove them.
- **Picture links**: a picture a song names by its `https` address (public hosts only, never the local network) is
  downloaded once and kept as a library file, never drawn from the web: the editor's From a link, a missing picture's
  Download, and an import's songs as its review opens (the "Pictures from links" switch removes the import's). Sync
  never downloads one.
- **Pages from links**: a page shared or pasted as its address alone (Android, iOS, desktop) is read once, offscreen, in
  the system's web view (`PageSource`: public `https` hosts only, never the local network, bounded in time; on the
  desktop through a helper library of the app's own), and only its text is kept for the import, nothing shown. The "Pages from links"
  switch removes it; the web build, and a desktop without WebView2 or WebKitGTK, never read one.
- **Shared links**: sharing a song or setlist publishes a copy (with its pictures and, within a budget, the attachments
  its songs name) as a public link in the Dropbox or Google Drive connected for Sync, kept current by sync runs; opening
  one downloads that zip from `dl.dropboxusercontent.com` or `www.googleapis.com` (or, for one the website itself offers,
  from `campfire-songbook.com/shared/`), with no account, keeping nothing beyond the import. A cloud link the user
  follows instead is kept on the device and asked after its changes while the app is in front (at most once a minute,
  never in the background), until Unfollow.
- **Update check** (Android, iOS, macOS, Windows, Linux; not the web): asks
  `campfire-songbook.com/latest/<platform>/<version>.json` at most once per UTC day per installation, counted there as
  one active device; the platform and version in the path (the version again in the User-Agent) are all it carries (no
  query, no identifier). Never from a debug build or a launch a script marks as automated (`ui/update`); the "Update
  check" switch removes it.
- **Missing characters** (web only, requested by Compose itself): a character the bundled fonts lack (an emoji, Chinese,
  Japanese, Korean, Thai) is drawn in a Noto font downloaded from Google Fonts, a part at a time.
- Not Campfire's requests: the web build asks its own deployment which build is current (how it updates, so no switch),
  the first launch of each UTC day per browser under a counted address of its own (`app/daily/build.json`, asked only
  from `https://campfire-songbook.com` itself); Android asks Play for updates and, on a first launch, the install
  referrer over IPC (Play Store app); the Android/iOS system backup copies the library and the preferences, never credentials
  (`data/CLAUDE.md`).

## Architecture

Strict `api` / `implementation` split at every layer. Only `:app:*` modules see implementations; everything else
depends on `api` modules and gets wiring through Koin.

```
app:android / desktop / ios / web     entry points, platform chrome, "open with" and share intents
  app:di                              the Koin application; the one place every module is named
  presentation:shell                  CampfireApp, CampfireViewModel, the Navigation 3 screens, chrome
    presentation:feature-*            one module per screen or feature: settings, songs, song-details, editor, backing, …
    presentation:song-view            a song drawn: the song view, its layout, notation, the PDF
    presentation:music                chords, instruments, scales, tuner, metronome, the Preferences pages
    presentation:state                the holders, back stack, dialogs, import, sync, and the music models
    presentation:design-system        the app's own controls and the settings page frame
    presentation:foundation           theme and fonts, the platforms' answers, mappers, search, progress
    presentation:resources            strings in every language, fonts, drawables, files, localization
    presentation:testing              what the tests of several presentation modules share
  domain:api / :implementation        use cases (single-method interfaces)
    data:repository:api / :implementation
    data:sync:implementation          the sync engine, planner, index, synced preferences, shared links
      data:source:local:api -> :implementation    files on Android/desktop/iOS, OPFS on web
        data:formats                  pure-Kotlin zip, PDF, Word, MusicXML, and SQLite readers, the zip writer
      data:source:remote:api -> :implementation   every network call
      data:source:remote:testing      FakeDrive and FakeDropbox, in-memory services for any module's tests
        data:model                    domain models
  libs:*                              code that knows nothing of the app: depends on other libs:* modules only
    chordpro                          dependency-free ChordPro parser, transposer, chords, tabs, scales, ABC reading
      chord-sheet                     chord sheets (text, PDF, Word lines) converted into ChordPro
    page-song                         the page model: which lines of a page or document are the song
    testing                           what tests in every layer share: timing a run against another run in the same test
    audio-session                     iOS's one audio session, counted: shared by the metronome and the tuner
    abc:api / :implementation         ABC tunes engraved by abc2svg in an embedded engine
    metronome:api / :implementation   the click engine
    midi:api / :implementation        MIDI messages, how devices take a sound's number, sending them to the system's outputs
      midi:testing                    simulated MIDI devices for any module's tests
    tuner:api / :implementation       pitch detection, tones, mic input
  tools:baseline-profile              Baseline Profile generator for app:android, run by hand
  tools:screenshots                   store screenshots and UI tests: the desktop build rendered offscreen
  tools/page-model                    trains the page model :libs:page-song runs (Python, private corpus)
  tools/promo-video                   the promo video: Remotion over Promo.kt's footage and music the app plays
  tools/fonts                         draws ♭ ♮ ♯ into the bundled Inter and ♮ into JetBrains Mono; merges
                                      Hebrew and Arabic into both; extracts abc2svg's music glyphs for the notation drawing
  tools/abc2svg                       rebuilds the bundled abc2svg and its music glyphs from a release tag
  tools/icons                         every shipped icon in every theme color, recolored from the orange ones
```

`campfire-library` fails the build when a `:libs:*` module depends on a project outside `:libs:` (`gradle/build-logic`).

Data flow: `FileStorage` → `LocalSource` → `Repository` (emits `DataState<T>`, reads once, caches, extends
`BaseLocalDataRepository`) → use cases (`GetScreenDataUseCase` combines songs and setlists into `ScreenData`) →
`CampfireViewModel` (`StateFlow`s, all `SharingStarted.Eagerly`) → screens (`collectAsStateWithLifecycle`).

The library folder's layout and the rules for stored formats and file names are in `data/CLAUDE.md`, the UI rules in
`presentation/CLAUDE.md`; read them before work elsewhere that touches either (`:domain`, `:app:*`).

## Conventions

- Modules apply the convention plugins in `gradle/build-logic`. Platform code goes in `androidMain` / `desktopMain` /
  `iosMain` / `wasmJsMain`, JVM code shared by Android and desktop in `jvmSharedMain`. The four platform `:app:*`
  modules, `:tools:baseline-profile`, and `:tools:screenshots` are single-platform; every other module is
  multiplatform.
- `:libs:chordpro`, `:libs:chord-sheet`, `:libs:page-song`, and the `api` modules of `:libs:abc`, `:libs:metronome`,
  `:libs:midi`, and `:libs:tuner` use `explicitApi()`. Layers are crossed through `mapper/` packages. The rest of the
  code style (JVM-free shared code, `Impl` naming, Material 3 Expressive only, never M2) is the `code-style` skill's;
  formatting, license headers, and file sizes are enforced by Spotless and the `.github/scripts` checks.
- **Koin** (Annotations via the Koin compiler plugin, `campfire-koin`): classes declare themselves: `@Single`
  (repositories, sources, storage, authenticators), `@Factory` (use cases), `@KoinViewModel`. Each module has one
  `@Module @ComponentScan object XxxModule` in its top-level `Module.kt`, with `@Single` functions only for built
  definitions; platform definitions are annotated classes in platform source sets. **Never inject a `List<T>`**: it
  resolves as `getAll<T>()` and arrives empty; wrap it in its own type (`SyncProviders`). No defaulted parameter on a
  definition's constructor (the `code-style` skill says why).
- English prose (docs, UI text, listings, messages) takes the serial comma: "red, green, and blue".
- **Strings** live in
  `presentation/resources/src/commonMain/composeResources/values[-hu|-ro|-de|-es|-fr|-it|-he|-pt|-pl|-cs|-sk|-uk|-nl|-el|-fa]/strings.xml`,
  read as the `code-style` skill says. A counted sentence is a `<plurals>` with `one` and `other` (and any other
  category its language's rule names), not a second key. A `zero` item reads 0 in any language, for a 0 worded apart
  ("Aucune chanson"); French 0 already takes the singular by its rule.

## Product rules

Settled behaviour, one line each, so that nothing is proposed or built against it; **read the named package's
`CLAUDE.md` before changing the behaviour** (`ui/` = the `com.pandulapeter.campfire.presentation.ui` package, in
whichever `:presentation` module holds it). Every switch and preference only hides, never writes or deletes.

### The library

- Tags, languages, covers, links, pictures, and attachments are named in the song file, so they travel with it:
  `ui/songInfo`, `ui/pictures`, `chordpro`.
- A song keeps every style it holds (only the style sheet's Remove takes one out), writes one made in it in full,
  never as a built-in's id, and defines its styles at the top, after its metadata: `ui/backing`, `chordpro/backing`.
  Song details only plays a song's backing; its styles, and what plays a tune's melody, are picked on the editor's
  Visual pane: `ui/songBacking`.
- Transposition, capo, and tempo are overridden per setlist or for the library (synced); only the time signature is written, unless
  the sheet's Move to song file writes them into the file (the chords moved, never a header `{transpose}`): `ui/playing`.
- Setlists show every song they name whatever the filters hide: `ui/screens/setlists`, with breaks between them and a
  note on each song's place, both in the setlist's file. Selection mode never deletes in
  bulk: `ui/screens/songs`.
- A song's title and artist are sorted as written, past no article of any language (the owner's), unless the song says
  what they are sorted by (`{sorttitle}`, `{sortartist}`): `domain/implementation`.
- A song is named by its own header; renames happen only when asked or when lossless: `domain/implementation`.
- A deleted song or setlist can be restored for 30 days, on the device that deleted it alone, and is gone for everything
  else at once; Delete library is permanent: `domain/implementation`, `data/repository/implementation`.
- Files use standard chord notation; German, Latin, Nashville, Roman, and Sargam are display (German and Latin also
  input, Roman for an import that names its key): `chordpro`, `chord-sheet`.

### Importing

- Nothing from outside (What's new's own offer aside) is written before Import (or the editor's Save); existing files
  are skipped, collisions numbered or replaced after confirmation; files and drops are taken in read only mode too:
  `ui/state/importing`, `ui/screens/importReport`.
- Documents, other apps' songs and backups, ABC tunes, MusicXML scores, and pasted pages are converted on the device,
  never uploaded, and cropped to the song by the page model: `domain/implementation`, `data/formats`, `chord-sheet`,
  `page-song`. A score becomes ABC, which is its source from then on; a PDF of engraved music is refused with advice to
  export MusicXML: `data/formats/musicxml`.
- One new song pasted, dropped, or shared as text opens the editor, unsaved: `ui/state/importing`.

### Reading and playing

- A song is read in pages (by the page or the column) or in one column scrolling by itself, every line reachable by
  pedal alone; it starts at its first line, its chords, scales, and tempo in the dock; scrolling by itself, it holds
  still from its top until the lines above the reading line are played, and plays on through a setlist but never moves
  on by itself: `ui/screens/songDetails` (`dock`, `stepping`, `autoScroll`), `ui/songView`.
- Fullscreen mode leaves the song and a slim strip with its dots and play (a song scrolling by itself keeps its
  controls too); Back stops what plays, then leaves the mode, then the song: `ui/screens/songDetails` (`fullscreen`).
- A directive or section written for an instrument (`{capo-guitar: 5}`, `{start_of_verse-ukulele}`) is read by its
  players alone, on the song's page, in its PDF, and in the lists; the file and its editor keep every one: `chordpro`.
- Every capo keeps the shapes and raises the pitch, unless Capo keeps the key is on: `ui/playing`.
- Strokes drawn on a song are in its file, each on the line of lyrics (the first of several), tab, grid, or notation
  nearest it, and none is refused for where it is; the tools take the app bar's place, never the dock's, so the page
  does not move under the pen (the rows of a song with no stroke yet move apart as they open), and are not offered in
  read only mode, a preview, or a followed song; everything else the song offers rests meanwhile: `ui/drawing`.
- The audience screen (a second screen or window) follows the performer's page and never steers, slows, or interrupts it:
  words fitted as large as they go, those outside the section a backing plays dimmed, on black or on white, none of the
  performer's drawings, black outside a song and in a blackout: `presentation/feature-audience`.
- A chord's fingering is the song's `{define}`, then the player's library-wide pick, then the app's first: `ui/chords`.
- One instrument and tuning for the whole app (a PDF alone can be made for another player, which is never remembered);
  tabs are moved to it, and only its own are shown: `ui/instrument`, `ui/tabs`, `ui/screens/export`.
- A tab that can sound plays once at its place in the song's order unless its file leaves it out (`play="false"`, its
  chip then looping it alone), and under a section sung over it, as written, on its own instrument, silent where its
  columns do not say when: `chordpro/tabs`, `ui/backing`.
- Scales are 12-TET only; a song's suggestions are one home scale and at most three moments to change it:
  `chordpro/scales`, `ui/screens/scales`.
- The metronome is timed by sample count, never a timer, and no click outlives its screen:
  `libs/metronome/implementation`.
- The Backing screen plays a draft of its own, a ChordPro text kept on the device, never in the library; a built-in
  style picked is a copy, and every edit reaches the loop from the next beat: `ui/screens/backing`, `ui/backing`.
- MIDI devices (an instrument, an effects unit, lights) are sent a song's sound only as the song is opened or the player asks,
  never because of a sync, a save, or an edit; the numbers are the library's own data, never in the song file: `ui/midi`.
- The tuner asks for the microphone only on a tap, listens only while on screen, and keeps nothing: `ui/tuner`.
- The scale and chord sheets play their notes once, plucked on the metronome's clock, and stop with their sheet:
  `ui/phrase`.
- `abc` blocks are drawn as notation by the bundled abc2svg, run locally: `ui/notation`, `libs/abc`.

### The app

- Songs can be switched off (Settings only), taking the setlists; the root is always the first main screen switched on,
  Settings once none is (Features then says so, with a wink): `ui/navigation`, `ui/chrome`.
- Preferences are one component, shown as Settings' own pages and as the sheet's pages: `ui/preferences`.
- Over 20 songs the songs list starts with five random picks; under three it ends in a hint on importing:
  `ui/screens/songs`.
- The demo library is planted once, on a fresh install, through the import; What's new shows once per version:
  `ui/firstRun`. Onboarding is skippable, one question a page: `ui/screens/onboarding`. The note asking to share
  Campfire shows once per device: `ui/spreadTheWord`.
- The log is bounded and never sent by itself: `ui/platform`.
- The bundled Inter and JetBrains Mono everywhere (but the Android widgets); brand colors are purple and orange:
  `ui/theme`.
- Settings links only to the website, GitHub, the author's site, donations, and its own store's rating page:
  `ui/screens/settings`.
- Launcher shortcuts and home screen widgets (Android, iOS) follow the switches; widgets read only a snapshot the app
  writes: `ui/shortcuts`, `ui/widget`, `app/android`, `app/ios`.
- Play in-app updates on Android only; every native build checks the website once a day for a newer version and offers
  it until Later, which rests it for three days (Android only where Play cannot): `ui/update`.
- The web library is in OPFS, owned by one tab, and works offline: `app/web`.

### Sync and sharing

- No Campfire server. Content decides what changed, never a clock; an edit beats a deletion; a rename reaches sync as
  delete + create; a run that would delete most of the library, or of its songs, setlists, or styles, on either side
  stops and asks: `data/sync/implementation`.
- One service at a time. Google Drive's folder is Campfire's own: the app sees only the files it created, never files
  added there by hand: `ui/screens/settings`, `data/source/remote/implementation/googleDrive`.
- Preferences are shared between devices only where a device switches it on, by categories each device picks; where a
  joining device differs it asks, never overwriting either side: `data/sync/implementation/preferences`.
- A shared link is a copy in the user's own Dropbox or Google Drive, kept current by sync, ended only by an explicit
  action: `data/sync/implementation/shared`, `ui/screens/export`.
- A shared link can be followed instead of imported: read only, kept outside the library, and never exported or synced as
  part of it (sync shares only the list of links); how the reader plays it stays theirs, and only Unfollow and Delete
  library remove it: `ui/state/following`.
- Cover search and song details lookup only fill the form's draft; Save is the only write: `ui/dialogs/lookup`.
- Only Disconnect's "Move to another service" (offered once a build has two services) leaves a note for the devices
  still on the old folder, shown until dismissed for that connection: `data/sync/implementation/connection`.

## Tests

Pure logic is tested in `commonTest`, run on the desktop target; UI tests drive the whole app offscreen on the desktop
JVM; a release is still checked by hand. Add or update tests with every change to tested logic. A test guarding
against quadratic work compares times within its own run (its input against a sixty-fourth of it, `:libs:testing`'s
`assertTakesTimeInProportion`, which any module's `commonTest` may depend on), never with a fixed bound: the iOS
simulator runs debug test binaries (`.github`).

```
./gradlew desktopTest                            # every module's commonTest, on the desktop target
./gradlew -p gradle :build-logic:test            # packaging helpers
./gradlew :tools:screenshots:test                # UI tests (tools/screenshots/CLAUDE.md)
./gradlew iosSimulatorArm64Test --continue       # commonTest and iosTest on the iOS simulator, debug binaries
./gradlew wasmJsBrowserTest --continue           # commonTest in headless Chrome, the storage contract over OPFS too
./gradlew connectedAndroidDeviceTest --continue  # commonTest on a running emulator or device (ANDROID_SERIAL), Android 11+
./gradlew :data:source:local:implementation:largeArchiveImportTest  # archives past the heap in 128 MiB (-Pcampfire.largeArchiveTest=5g by hand)
./gradlew :app:desktop:audienceWindowTest         # the app's window and the audience's, real ones: Xvfb with a window manager, or a desktop left alone
./gradlew :tools:screenshots:benchmark           # timings of a 3,000-song library, by hand only (machine-dependent)
```

The web build's JavaScript has Node tests (`app/web`), and the Python scripts in `.github/scripts` have `unittest`s
beside them (`test_*.py`); `.github/workflows/tests.yml` runs all of them on every platform (`.github/CLAUDE.md`).
The importer is scored by hand against private corpora named in `local.properties` (`ImportCorpusTest`,
`PageCorpusTest`; a worktree passes them with `-P`), never in CI: `chord-sheet`'s `convert`, `tools/page-model`.

## Build

- **A shipped dependency is credited in the same change**, transitive ones included: an entry in
  `ui/dialogs/about/OpenSourceComponents.kt`, its license and NOTICE under `composeResources/files/licenses` of the
  source sets that ship it, and a row in `documentation/THIRD_PARTY_SOFTWARE.md`.
- Versions in `gradle/libs.versions.toml`. `campfire.versionName` / `campfire.buildNumber` serve every platform.
- **Everything configurable is a `campfire.*` property** with a default in `gradle.properties`, read with
  `project.property(...)` (never findProperty, so a typo fails the build; inside `tasks.register(...) { }` it must be
  `project.property`). **`local.properties` overrides any of them and is never committed**; `settings.gradle.kts`
  copies its entries onto every project. Defaults use the committed debug keystore and empty Dropbox and Google Drive
  keys, so a fresh clone builds everything (unpublishable, sync not configured). Real signing and sync need the four
  `campfire.android.key*` / `keystore*` properties (`keystoreFile` relative to `app/android`, where a worktree falls
  back to the main checkout's, or absolute), `campfire.dropbox.appKey`, and the per-platform `campfire.googleDrive.*`.
- **Debug builds are apps of their own**, told apart by their build, never by sniffing: Android's `.debug` ID with the
  sign-in scheme `campfire-debug`, iOS's `com.pandulapeter.campfire.debug` with the URL scheme `campfire-debug`
  (`Debug.xcconfig`; its sign-in stays on `campfire://oauth`), the desktop `run`'s `Campfire Debug` data folder, the
  web dev server's own origin. Owner steps: `campfire-debug://oauth` among the Dropbox app's redirect URIs, the iOS
  debug App IDs and group (`app/ios/CLAUDE.md`), and the debug App ID in the website's `apple-app-site-association`.
- **Configuration cache is on**: task actions capture only locals, providers, and file collections, never a script
  `val` or function. An incompatible plugin gets `notCompatibleWithConfigurationCache("<why>")`, never the cache off.
- `org.gradle.workers.max=4` keeps the shared Kotlin daemon in memory; lower it rather than turning parallel off.
- **The git hooks turn themselves on** with a clone's first Gradle build (`settings.gradle.kts`): `pre-commit` runs the
  `.github/scripts` checks and, when more than Markdown is staged, the build's, unless `.githooks/verify` checked that
  staged tree first. A rule every agent must keep goes into them, since only Claude Code runs the hooks of
  `.claude/settings.json`.
- `.run/` holds the IDE-written run configurations (no license header, the IDE would drop it). The Kotlin Multiplatform
  plugin's own generated ones are switched off in the committed `.idea/kmp-plugin-settings.xml`.

Commands:

- `./gradlew :app:android:assembleDebug` (from the IDE, "Android", never "Default Activity")
- `./gradlew :app:android:generateBaselineProfile` on an emulator; the output is committed
  (`app/android/src/main/generated`).
- `./gradlew :app:desktop:run`; `:app:desktop:packageDistributionForCurrentOS` for installers
- `./gradlew :app:ios:linkDebugFrameworkIosSimulatorArm64`; run from Xcode (`app/ios/iosApp/iosApp.xcodeproj`) or the
  `xcodebuild` line in `app/ios/CLAUDE.md`, then `xcrun simctl install/launch`
- `./gradlew :app:web:wasmJsBrowserDevelopmentRun`; `:app:web:wasmJsBrowserDistribution` for the deployable site
- `./gradlew :tools:screenshots:run` (driven by the `store-screenshots` and `website-screenshots` skills)
- `tools/promo-video/regenerate.sh` (driven by the `promo-video` skill)
- Publishing and CI secrets: `.github/CLAUDE.md`.
