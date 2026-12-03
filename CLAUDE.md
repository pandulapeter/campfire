<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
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
tunes, zip archives, and other apps' songs and backups. Every module, `:presentation` source set, and package with
something the code cannot say has its own `CLAUDE.md`; read the nearest one before changing code there.

## Privacy: what reaches the network

Only these, all in `:data:source:remote:implementation`, the only module that makes a network call:

- **Sync**, off until the user connects their own cloud folder in Settings; no Campfire server exists. While the app
  is in front it also holds one long poll open on the folder's change feed.
- **Cover images**: downloaded once from the address a song file names (public `https` hosts only, never the local
  network), then kept on the device; an address that answers with no cover is remembered as such. On Android and iOS,
  once a home screen widget is placed, the covers of the songs it can show are fetched so, for its thumbnails.
- **Cover search and song details lookup**: MusicBrainz and the iTunes Search API, only from the sheet the user opens
  for them; the "Cover art" and "Online song details" switches in Settings → Features remove them.
- **Picture links**: a picture a song names by its `https` address (public hosts only, never the local network) is
  downloaded once and kept as a library file, never drawn from the web: the address the user gives the editor's From a
  link, a missing picture's Download, and an import's songs as its review opens (the "Pictures from links" switch in
  Settings → Features removes the import's). Sync never downloads one.
- **Pages from links**: a page shared or pasted as its address alone (Android, iOS, desktop) is read once on the device
  in the system's own web view, offscreen (`PageSource`: public `https` hosts only, never the local network, bounded in
  time; on the desktop through a helper library of the app's own) and only its text kept for the import; nothing of it
  is shown or stored. The "Pages from links" switch in Settings → Features removes it; the web build, and a desktop
  without WebView2 or WebKitGTK, have no web view and never read one.
- **Shared links**: sharing a song or setlist publishes a copy (with the pictures and, within a budget of their own,
  the attachments its songs name) as a public link in the Dropbox connected for Sync, kept current by sync runs; opening
  one downloads that zip from `dl.dropboxusercontent.com`, needing no account and keeping nothing beyond the import.
- Not Campfire's requests: the web build asks its own deployment which build is current; Android asks Play for updates
  and, on a first launch, the install referrer over IPC (Play Store app); Android/iOS system backup copies `library/`
  (Android without `library/files/`, whose photos would pass its 25 MB cap; iOS without the attachments there) and
  `preferences.json` — never the sync credentials, the sync index, the shared links mirror and journal, the editor
  draft and its pictures, the microphone answer (Android), the iOS share inbox, the widgets' snapshot and covers, `covers/`, `exports/`, or `imports/` (`app/android/src/main/res/xml`; on
  iOS a device-bound Keychain item, the iOS storage's allow-list (`DeviceBackup.kt`), and the share inbox's own
  exclusion). A launch with no preferences document forgets any credentials it finds, since the iOS Keychain outlives an
  uninstall.

## Architecture

Strict `api` / `implementation` split at every layer. Only `:app:*` modules see implementations; everything else
depends on `api` modules and gets wiring through Koin.

```
app:android / desktop / ios / web     entry points, platform chrome, "open with" and share intents
  app:di                              the Koin application; the one place every module is named
  presentation:shell                  the shell: CampfireApp, CampfireViewModel, the Navigation 3 screens, chrome
    presentation:feature-*            one module per screen or feature: settings, songs, song-details, editor, …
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
        data:formats                  pure-Kotlin zip, PDF, and Word readers, the zip writer and its deflater
      data:source:remote:api -> :implementation   every network call
        data:model                    domain models
  libs:*                              code that knows nothing of the app: depends on other libs:* modules only
    chordpro                          dependency-free ChordPro parser, transposer, chords, tabs, scales, ABC reading
      chord-sheet                     chord sheets (text, PDF, Word lines) converted into ChordPro
    page-song                         the page model: which lines of a page or a document are the song, run in plain Kotlin
    abc:api / :implementation         ABC tunes engraved by abc2svg in an embedded engine
    metronome:api / :implementation   the click engine
    tuner:api / :implementation       pitch detection, tones, mic input
  tools:baseline-profile              Baseline Profile generator for app:android, run by hand
  tools:screenshots                   store screenshots and UI tests: the desktop build rendered offscreen
  tools/page-model                    trains the page model :libs:page-song runs, over a private corpus (Python)
  tools/promo-video                   the promo video: Remotion over Promo.kt's footage, with the owner's recording
  tools/fonts                         draws ♭ ♮ ♯ into the bundled Inter and ♮ into JetBrains Mono, which lack them;
                                      extracts abc2svg's music glyphs for the notation drawing
  tools/abc2svg                       rebuilds the bundled abc2svg and its music glyphs from a release tag
  tools/icons                         every shipped icon in every theme color, recolored from the hand-drawn orange ones
```

`campfire-library` fails the build when a `:libs:*` module depends on a project outside `:libs:` (`gradle/build-logic`).

Data flow: `FileStorage` → `LocalSource` → `Repository` (emits `DataState<T>`, reads once, caches, extends
`BaseLocalDataRepository`) → use cases (`GetScreenDataUseCase` combines songs and setlists into `ScreenData`) →
`CampfireViewModel` (`StateFlow`s, all `SharingStarted.Eagerly`) → screens (`collectAsStateWithLifecycle`).

Library layout, inside each platform's app-private data directory:

```
library/songs/*.cho                    one song per file; the file name is its identity
library/setlists/*.setlist.json        one setlist per file
library/files/<sha256 hex>.<ext>       the pictures songs show and the files they attach, named by content, deleted
                                       once no song names them
preferences/preferences.json           UserPreferences; never exported (.bad keeps the last undecodable one)
preferences/sync-credentials.json      desktop and web; Keystore (sync-credentials.bin) / Keychain on Android / iOS
preferences/sync-index.json            what sync last saw of both sides, file by file
preferences/sync-credentials-forget-pending
preferences/shared-links.json          the account's shared links as last read (the mirror)
preferences/shared-links-journal.json  renames and deletions of shared items not yet applied to that list
preferences/editor-draft.json          the editor's unsaved text, survives process death
editor-draft-images/<sha256 hex>.<ext> pictures the draft names that no saved song holds yet; moved in by Save
covers/<sha256 of the address>         cover copies; never exported or synced, deleted once unreferenced
exports/<name>                         an archive or PDF written before it is saved or shared, emptied on launch (iOS: Caches)
imports/<name>                         an archive being imported and the pictures and attachments it unpacks to, named by
                                       session and content, never backed up; another session's emptied on launch (iOS:
                                       Library/Application Support)
widget/snapshot.json                   Android: what the home screen widgets show, rewritten on every change, never
                                       backed up (iOS: Widget/ in the App Group's container)
widget/covers/<sha256 hex>.jpg         thumbnails of the covers the snapshot names (by address), deleted once unnamed
instance.lock / instance.endpoint      desktop only: single-instance guard
campfire.log / campfire.log.1          desktop only, here (the other platforms keep it elsewhere, ui/platform)
```

## Conventions

### Code

- Modules apply the convention plugins in `gradle/build-logic`. Platform code goes in `androidMain` / `desktopMain` /
  `iosMain` / `wasmJsMain`, JVM code shared by Android and desktop in `jvmSharedMain`. The four platform `:app:*`
  modules, `:tools:baseline-profile`, and `:tools:screenshots` are single-platform; every other module is
  multiplatform.
- `:libs:chordpro`, `:libs:chord-sheet`, `:libs:page-song`, and the `api` modules of `:libs:abc`, `:libs:metronome`, and
  `:libs:tuner` use `explicitApi()`. Layers are crossed through `mapper/` packages. The rest of the code style (JVM-free
  shared code, `Impl` naming, Material 3 Expressive only, never M2) is the `code-style` skill's; formatting, license
  headers, and file sizes are enforced by Spotless and the `.github/scripts` checks.

### Koin (Koin Annotations via the Koin compiler plugin, `campfire-koin`)

- Classes declare themselves: `@Single` (repositories, sources, storage, authenticators), `@Factory` (use cases),
  `@KoinViewModel`. Each module has one `@Module @ComponentScan object XxxModule` in its top-level `Module.kt`, with
  `@Single` functions only for built definitions. Platform definitions are annotated classes in platform source sets.
- **Never inject a `List<T>`**: it resolves as `getAll<T>()` and arrives empty. Wrap a list in its own type
  (`SyncProviders`). No defaulted parameter on a definition's constructor (the `code-style` skill says why).

### Strings

- In
  `presentation/resources/src/commonMain/composeResources/values[-hu|-ro|-de|-es|-fr|-it|-he|-pt|-pl|-cs|-sk|-uk|-nl]/strings.xml`,
  read as the `code-style` skill says.
- A counted sentence is a `<plurals>` with `one` and `other` (and any other category its language's rule names), not
  a second key. A `zero` item reads 0 in any language, for a 0 worded apart ("Aucune chanson"); French 0 already
  takes the singular by its rule.

### UI rules

- **Every user-caused change is animated** (fade, size, crossfade, morph). Data arriving or a wrong initial value is
  fixed at the source so the first frame is right, never animated over.
- **A resized window moves nothing abruptly**: what a new width or height rearranges (a column count, chips wrapping
  onto another line, a tab row or chrome coming or going) travels or at least crossfades, never jumps
  (`components/PlacementAnimation.kt` for wrapping rows, `SettingsPage`'s sliding sections for columns).
- **Content scrolled under a bar fades out** (`fadingTopEdge` / `fadingVerticalEdges` in `components/EdgeFade.kt`,
  `ListTopFade`); bars never gain elevation, shadow, or a divider.
- **Every modal with a text input is a bottom sheet** (`TextFieldBottomSheet` over `CampfireBottomSheet`), the date
  picker too (calendar only). Save, Create, Done, Delete, sorting, and Add link sit in the sheet header; its close
  button cancels. Ctrl/Cmd + S presses Save, Create, or Done (never Delete).
- **Pinned height budget**: a 360 × 640 dp phone with the keyboard up leaves ~330 dp. Pin only the header, tabs, and
  a field typed into throughout; set-once controls scroll; finishing actions go in the header.
- **A short window** (`SHORT_WINDOW_HEIGHT`, 480 dp: a phone on its side, or the smallest with the keyboard up) gives
  the keyboard everything it can; each screen's own short-window rules are in its package `CLAUDE.md`.

### Stored formats

- A stored document (setlist, preferences, synced preferences, sync index, shared links, credentials) only gains
  fields: a rename or retype is a new key, the old one still read; a change older versions cannot pass through bumps
  the document's `version`, which they refuse. A change to one comes with an `upgrade-<version>` fixture of the file as
  the code before it writes it (from a worktree at the last tag, never regenerated) and a test reading it.

### Files and names

- The file name is a song's and setlist's identity. Nothing is overwritten implicitly: a collision gets `_2`, `_3`…
  (`FileNames.kt`).
- Every name the app writes is normalized by `LibraryFiles.normalizedName`: NFC first, lowercase words joined by
  underscores, Latin accents folded, other scripts kept, ≤120 UTF-8 bytes per half, `artist-title.cho`; apostrophes
  dropped, `&`/`+` spelled out, credits filed under `ft`. The rule must stay idempotent.
- Whether two names are one file is always `LibraryFiles.identityKey` / `isSameLibraryName` (NFC + case fold). A name
  differing only by case or Unicode form is kept as is: nothing is migrated, and only **Update file name** (or a new
  setlist title) renames.

## Product rules

One line each; the detail is in the file named (`ui/` = the `com.pandulapeter.campfire.presentation.ui` package, in
whichever `:presentation` module holds it: `presentation/CLAUDE.md`).

- Setlists show every song they name regardless of filters; archive, description, date, countdown live in the file:
  `ui/screens/setlists`.
- List screens are searched from a button; a matching setlist is shown whole: `ui/screens`.
- A song is read in pages turned by hand or pedal, a page or a column at a time (Preferences' Turn by, a strip sliding
  sideways), or (Preferences' Layout, asked once) in one column scrolling at its own pace, a speed per song; pedals and
  taps only nudge it: `ui/screens/songDetails/autoScroll`, `ui/songView/grid`.
- Song details starts a song at its first line, a tap on it only stepping: its key chip is the app bar's, the tuner and
  the text size the menu's, and its chords, scale suggestions, and tempo chip are in a dock under it (beside it from
  840 dp wide), its rows decided by the switches and the song (a row the song has nothing for goes as its switch off
  would) and its height by them, the window, and the reading mode, never by the screen of the song read:
  `ui/screens/songDetails`, `ui/screens/songDetails/dock`.
- Selection mode starts from a song's menu, lives while Songs is on top, never deletes in bulk: `ui/screens/songs`.
- Tags, languages, cover, and links are ChordPro directives in the song file, so they travel with it: `ui`.
- Pictures (`{image: src=…}`) are library files named by their content (PNG, JPEG, GIF, WebP, at most 8 MB; one the
  user adds that is too large or HEIC is re-encoded on the device, one within the limits never), kept while a song
  names one; a missing one draws a placeholder that can add it; the editor's Image button and a picture opened alone
  keep it as a draft picture until Save; one named by its `https` address is downloaded into the library, never drawn
  from the web (From a link, Download, and an import's automatic downloads): `ui/songView`, `ui/screens/songEditor`,
  `ui/pictures`, `data/repository/implementation`, `domain/implementation`, `chordpro`.
- Attachments (`{meta: attachment <file> <name>}`) are library files beside the pictures, any type on an allow-list of
  documents, audio, video, pictures, and music formats (nothing that runs), at most 50 MB, never re-encoded; listed and
  added in About the song and by the editor's Attachment, opened as a copy under the shown name with the app the system
  picks; synced, exported, and shared like pictures; hidden by the Features switch: `ui/songInfo`, `ui/platform`,
  `data/repository/implementation`, `chordpro`.
- Transposition, capo, and tempo are overridden per setlist or per device; only the time signature is written: `ui`.
- Every capo, the file's or one put on, keeps the shapes and raises the pitch; keys, cards, and scales name what sounds,
  a song's chords the shapes above the capo or what sounds (Preferences' Chord names with a capo; the keyboard always
  sounds), the diagrams the shapes fingered above it; with Capo keeps the key, a capo put on changes only the shapes
  and the file's capo alone is pitch: `ui/playing`, `ui/chords`.
- Settings → Features switches what the app has (its screens and what goes online), the Preferences how the app looks and a
  song is read, played, and clicked (four pages, each one component: a Settings tab and a page of the sheet the
  screens it affects open, General with read only mode first); both only hide, never write or delete: `ui/preferences`.
- Songs can be switched off (Settings only), taking the setlists. The root is always the first main screen switched
  on, Settings once every one is off (Features then says so, with a wink): `ui`.
- Haptics only where the eye cannot follow (the fast scroller), through the platform's feedback: `ui`.
- Tabs are moved to the player's instrument and tuning; the player sees only tabs for their instrument: `ui/tabs`,
  `chordpro`.
- With six screens on, Metronome, Tuner, Chords, and Scales go behind one Tools item on a navigation bar or a rail too
  short for every item: `ui/chrome`.
- One instrument preference, picked with its tuning from song details, Tuner, Chords, Scales, and onboarding:
  `ui/instrument`.
- A song's chords are shown fingered: its own `{define}`, then the player's library-wide pick, then the app's first,
  each named with its degree in the song's key: `ui/chords`.
- The Chords tab browses each key's common chords, and a search for a full name finds any drawable one (`D/F#`); a
  shape picked there applies everywhere: `ui/screens/chords`.
- The Scales tab shows every scale of the catalogue on the player's instrument and tuning, every stringed instrument
  included; 12-TET only. Scale suggestions (a song preference, needing the Scales tab) add a song's scales (chips
  in song details' dock, a Scales section in the editor's preview and the PDF), one home and at most three moments to change scale for (a key, a centre, a chord), and a chord sheet's scales:
  `ui/screens/scales`, `ui/songView`, `chordpro/scales`.
- The tuner asks for the microphone only on a tap, listens only while on screen, keeps nothing: `ui/tuner`.
- The demo library (two songs, one setlist) is planted once on a fresh install through the import: `ui/firstRun`.
- Over 20 songs, the songs list starts with five random picks, new every hour or on Refresh, device-local, switched off
  in Settings → Features, asked about once under them: `ui/screens/songs`.
- Under three songs, the songs list ends in a hint on pasting from a website and importing another app's songs:
  `ui/screens/songs`.
- First run opens a skippable onboarding, one question a page, written as answered: `ui/screens/onboarding`.
- What's new shows once per version, after startup import questions: `ui/firstRun`.
- Once per device, someone with 5 songs of their own who has opened songs 10 times on 3 different days gets, on the way
  back from a song, a personal note asking them to share Campfire and, on Play and the Microsoft Store, to rate it:
  `ui/spreadTheWord`.
- Every platform keeps a bounded log of what the app printed and what the user did, never sent by itself; Settings →
  About, and the launch after a crash, mail it to the developer (or share or save it) after a dialog saying it names
  songs: `ui/platform`.
- App icon follows the theme color where possible; brand colors are purple and orange: `ui/theme`.
- The app is set in its bundled Inter and JetBrains Mono on every platform, never the system's fonts (but the Android
  widgets, which Glance cannot give a bundled font): `ui/theme`.
- Settings links only to the website, GitHub, the author's site, donations, and its own store's rating page:
  `ui/screens/settings`.
- Printing and export: `ui/screens/export`, `ui/print`.
- Documents are converted locally to ChordPro, never uploaded or kept, each song first cropped by the page model to
  its lines (a running header, a page number, a printed page's address and date left out): `data/formats`,
  `chord-sheet`, `page-song`.
- Other apps' songs and backups are translated locally (SongbookPro, OpenSong and OpenSongApp, OnSong, JSON exports),
  their sets into setlists (an OpenSong set's songs found in its archive, else by title), and ABC tunes into one song
  each with a chord grid and the tune kept; backups are read as archives:
  `domain/implementation`, `data/source/local/implementation`, `chordpro/abc`.
- Lyrics and comments may carry `<b>`, `<i>`, `<u>`, `<s>`, `<sup>`, and `<sub>` markup (or a `<span>` saying the same or
  a colour), drawn on screen and in the (gray) PDF, the first three toggled by the editor's buttons and Ctrl / Cmd + B, I,
  and U; other markup tags are hidden, kept in the
  file: `chordpro`, `ui/songView`, `ui/print`, `ui/screens/songEditor/toolbar`.
- An `abc` block is drawn as staff notation (abc2svg, bundled, run locally), on screen and in the PDF, its text until
  the rendering arrives or where it fails, in the song's transposition and chord notation: `abc`, `ui/notation`,
  `ui/songView`, `ui/print`.
- Files use standard chord notation; German, Latin, Nashville, and Roman are display (German and Latin also input, and
  Roman for an import that names its key): `chordpro`, `chord-sheet`.
- The editor always opens over its song's details screen (a pasted or shared new song's once saved): `ui/navigation`.
- Nothing from outside is written before Import, and every song can be read first: a batch that is one song opens its
  preview, anything more the review, whose song rows open the same preview; existing files are skipped, collisions
  numbered or replaced after confirmation: `ui/screens/songDetails`, `domain/implementation`.
- A pasted, dropped, or shared chord sheet that is one new song opens the editor on it, a drop or share in read only
  mode included, with a share's page title, else placeholders, for a missing title and artist; its page clutter is
  cropped on the device by the page model (`:libs:page-song`), and **Use the whole page** brings it back; nothing is
  written before Save, which needs a title; a shared or pasted page's address alone (a call to action around it
  included) is read once on the device where Pages from links allows it (Android, iOS, desktop); a page left unread
  (no web view, or the read failed) opens steps for copying it from the browser, the web's also offering the app, and a
  Campfire share link is opened as its own import: `presentation`.
- Files and text dragged onto the app are taken on every platform (Android and iOS from another app), read only mode
  included: `presentation`.
- A share from another app (Android, the iOS share extension) is imported like a paste or an "Open with"; the
  extension never opens the app, but posts a notification that does where Campfire's notifications are allowed:
  `presentation`, `app/ios`.
- A long press on the app icon (Android, iOS) offers Paste a song, Metronome, Tuner, Setlists, and New song, in that
  order (never the home screen), as `campfire://` app links following the switches, read only mode, and the language:
  `ui/shortcuts`, `app/android`, `app/ios`.
- Home screen widgets (Android, iOS): Random picks (a few songs drawn on their own, hourly or on Shuffle, from tags
  and languages its setup picks) and Setlist
  (the next gig or a pinned one, opening its first song in setlist mode, each of its songs at that song), reading only a
  snapshot the app writes in its language and theme, each song with its cover where Cover art is on (a thumbnail the app
  writes beside it), following the Songs and Setlists switches; on Android a setlist's
  menu adds one pinned to it (Add to home screen, iOS having no such request): `ui/widget`, `app/android`, `app/ios`.
- A song is named by its own header; renames happen only when asked or when lossless: `domain/implementation`,
  `data/source/local/implementation`.
- A rename reaches sync as delete + create, and an edit beats a deletion: `data/sync/implementation`.
- A song or setlist is shared as a link (with a QR code) from the export screen, made in the user's Dropbox, listed
  in Settings → Library, and opened into the import review on every platform: `ui/screens/export`,
  `data/sync/implementation/shared`.

### Feature invariants (detail in the named files)

- **Sync** (`data/sync/implementation`, `data/source/remote/api`): no Campfire server; a run belongs to the app, not
  the screen; content decides what changed, never a clock; a run that would delete most of the library on either side
  stops and asks; a run starts on every return to the front, unless the last one was stopped or is waiting for an
  answer about deletions, and another device's change starts one while in front; shared copies follow the library,
  and a share stops only by an explicit action; a picture a song names is never deleted on either side, and a copy
  that is not what its name says never travels.
- **Metronome** (`libs/metronome/implementation`, `ui/metronome`, `ui/playing`): timing by sample count, never a
  timer; a click never outlives its screen; tempo overrides live where transpositions do.
- **Tuner** (`libs/tuner/implementation`, `ui/tuner`): the desktop, which cannot tell whether it may listen, remembers
  its first ask.
- **Cover art** and **song details lookup** (`data/source/remote/implementation`, `data/repository/implementation`,
  `ui/dialogs`): lookup only fills the form's draft; Save is the only write.
- **Updates** (`ui/update`): Play in-app updates on Android only; the release's `updatePriority` is the policy.
- **Web** (`app/web`, the `wasmJsMain` source sets of `:presentation`'s modules): library in OPFS, one tab owns it,
  addresses mirror the back stack, works offline.

## Tests

Pure logic is tested in `commonTest`, run on the desktop target; UI tests drive the whole app offscreen on the desktop
JVM; a release is still checked by hand. Add or update tests with every change to tested logic.

A test guarding against quadratic work compares times within its own run (its input against a sixty-fourth of it,
`assertTakesTimeInProportion`), never with a fixed bound: the iOS simulator runs debug test binaries (`.github`).

```
./gradlew desktopTest                      # every module's commonTest, on the desktop target
./gradlew -p gradle :build-logic:test      # packaging helpers
./gradlew :tools:screenshots:test          # UI tests (tools/screenshots/CLAUDE.md)
./gradlew iosSimulatorArm64Test --continue  # every module's commonTest and iosTest on the iOS simulator, from debug binaries
./gradlew wasmJsBrowserTest --continue      # every module's commonTest again in headless Chrome, the storage contract over OPFS among them
./gradlew connectedAndroidDeviceTest --continue  # every module's commonTest on a running emulator or device (ANDROID_SERIAL picks one), Android 11 or later
./gradlew :data:source:local:implementation:largeArchiveImportTest  # archives past the heap imported in 128 MiB (-Pcampfire.largeArchiveTest=5g by hand)
./gradlew :tools:screenshots:benchmark       # timings of a 3,000-song library, by hand only (machine-dependent)
```

The web build's JavaScript has Node tests (`app/web`), and the Python scripts in `.github/scripts` have `unittest`s
beside them (`test_*.py`). `.github/workflows/tests.yml` runs all of them plus `spotlessCheck` and the scripts'
checks, runs the unit tests again on Windows, (with the UI tests) on macOS, whose file system folds case and
Unicode forms, on Kotlin/Wasm in headless Chrome, on the iOS simulator, and on an Android emulator, and compiles every platform (iOS on
macOS), starts the release builds as they ship (Android's on an emulator, iOS's on a simulator, the desktop's
ProGuarded image on Linux amd64 and arm64, macOS in its sandbox, and Windows, the web's in headless Chrome), on every
PR, on every push to `main` that changes more than `documentation/`, every Monday, and before `publish-all.yml` builds
anything; a push or PR takes what did not change from Gradle's build cache and skips the iOS release start where no
file the iOS app is made of changed since one passed, the last two nothing (`.github/CLAUDE.md`).

The importer is scored against a private corpus of other programs' documents (`ImportCorpusTest`, outside git, named by
`campfire.importCorpus` in `local.properties`; a worktree passes it with `-P`), never in CI. `PageCorpusTest`
(`:domain:implementation`) runs the import's own page crop over the labelled web pages `campfire.pageCorpus` names, the
same way.

## Build

- **A shipped dependency is credited in the same change**, transitive ones included: an entry in
  `ui/dialogs/about/OpenSourceComponents.kt`, its license and NOTICE under `composeResources/files/licenses` of the source
  sets that ship it, and a row in `documentation/THIRD_PARTY_SOFTWARE.md`.
- Versions in `gradle/libs.versions.toml`. `campfire.versionName` / `campfire.buildNumber` serve every platform.
- **Everything configurable is a `campfire.*` property** with a default in `gradle.properties`, read with
  `project.property(...)` (never findProperty, so a typo fails the build; inside `tasks.register(...) { }` it must be
  `project.property`). **`local.properties` overrides any of them and is never committed**; `settings.gradle.kts`
  copies its entries onto every project. Defaults use the committed debug keystore and an empty Dropbox key, so a fresh
  clone builds everything (unpublishable, sync not configured). Real signing and sync need:

  ```properties
  campfire.android.keyAlias=...
  campfire.android.keyPassword=...
  campfire.android.keystoreFile=release.keystore   # relative to app/android (a worktree falls back to the main checkout's), or absolute
  campfire.android.keystorePassword=...
  campfire.dropbox.appKey=...
  ```
- **Debug builds are apps of their own**, told apart by their build, never by sniffing: Android's `.debug` ID with the
  sign-in scheme `campfire-debug`, iOS's `com.pandulapeter.campfire.debug` with the URL scheme `campfire-debug` (`Debug.xcconfig`; its
  sign-in stays on `campfire://oauth`), the desktop `run`'s
  `Campfire Debug` data folder, the web dev server's own origin. Owner steps: `campfire-debug://oauth` among the Dropbox
  app's redirect URIs, the iOS debug App IDs and group (`app/ios/CLAUDE.md`), and the debug App ID in the website's
  `apple-app-site-association`.
- **Configuration cache is on**: task actions capture only locals, providers, and file collections, never a script
  `val` or function. An incompatible plugin gets `notCompatibleWithConfigurationCache("<why>")`, never the cache off.
- `org.gradle.workers.max=4` because the shared Kotlin daemon ran out of memory; lower it rather than turning parallel
  off.
- **Run `git config core.hooksPath .githooks` once per clone**: the pre-commit hook runs the `.github/scripts` checks
  (`.githooks/lib.sh`), deletes the dead, fileless folders left in `.claude/worktrees`, refuses deleting `.run/iOS Debug.run.xml` or `.run/iOS Release.run.xml`, and, when more than Markdown (or a version bump alone) is
  staged, `spotlessCheck`, `desktopTest`, and the UI tests of the packages it changes, unless `.githooks/verify` checked that staged tree first (or the commit
  defers them to one `verify --branch` before landing). Sessions work in a worktree each and land on `main` by
  fast-forward (the `commit-messages` skill).
- `.run/` holds the IDE-written run configurations (no license header, the IDE would drop it): Android,
  which deploys the variant selected in Build Variants (a run configuration cannot name one), and a Debug and a Release
  one for each other platform: Desktop's are `run` / `runRelease`, iOS's the KMP plugin's (a simulator or a device), and
  Web's `wasmJsBrowserDevelopmentRun` / `wasmJsBrowserProductionRun`. The Kotlin Multiplatform plugin's own generated
  ones are switched off in the committed `.idea/kmp-plugin-settings.xml`.

Commands:

- `./gradlew :app:android:assembleDebug` (from the IDE, "Android", never "Default Activity")
- `./gradlew :app:android:generateBaselineProfile` on an emulator; the output is committed (`app/android/src/main/generated`).
- `./gradlew :app:desktop:run`; `:app:desktop:packageDistributionForCurrentOS` for installers
- `./gradlew :app:ios:linkDebugFrameworkIosSimulatorArm64`; run from Xcode (`app/ios/iosApp/iosApp.xcodeproj`) or the
  `xcodebuild` line in `app/ios/CLAUDE.md`, then `xcrun simctl install/launch`
- `./gradlew :app:web:wasmJsBrowserDevelopmentRun`; `:app:web:wasmJsBrowserDistribution` for the deployable site
- `./gradlew :tools:screenshots:run` (driven by the `store-screenshots` and `website-screenshots` skills)
- `tools/promo-video/regenerate.sh` (driven by the `promo-video` skill)
- Publishing and CI secrets: `.github/CLAUDE.md`.
