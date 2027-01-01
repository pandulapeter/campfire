<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# :tools:screenshots

The store and website screenshots, rendered rather than taken: the desktop build drawn offscreen (`ImageComposeScene`)
as each platform's listing shows it, at its device's own pixels, then framed. A release that asks for it renders and
publishes them on CI (`.github/workflows/screenshots.yml`, `.github/CLAUDE.md`); the `store-screenshots` and
`website-screenshots` skills drive it locally, to look at a change. Its test source set holds the app's UI tests.

- `./gradlew :tools:screenshots:run` writes `renders/<row label>/<language>/<id>.png` (gitignored, replaced every run); its
  options are `Main.kt`'s. A device whose chrome is set in Apple's fonts needs a Mac.
- **Every framed file is named by `.github/scripts/store_images.py`** (`SETS`, what a store's API takes; `MANUAL`, what
  stays by hand): a new device or image fails the release's check until it is named there, with its store's rules.
- **A run is split across processes** (`ParallelRun.kt`), since one process holds one app start at a time.
- **The library** (`library/`) is a data folder's `library/`, `covers/`, and `preferences/preferences.json`, committed
  and holding only what the images show of it. A song whose words no image shows keeps its directives and chords (a
  row without chords would read "Lyrics only"), and stays a file, since the song count moves the list's scrollbar. A
  public domain song keeps its words. A song under copyright whose first page an image shows keeps the words of the
  sections that page holds, the rest turned into filler of the same length, chords and line breaks kept, since the
  page count and the dock's chords and scales are worked out from the whole song. Its covers are only the songs
  whose rows show. Every render copies it into its own temporary `user.home`, with the shot's theme and language, the
  current version marked introduced, and the song layout and chord names chosen. Nothing reaches the user's library.
- **One app start per image** (`withCampfireApp`); the scene runs on `Dispatchers.Main` (Swing), which the view model
  dispatches to, pumped a frame at a time with a real `delay` so IO lands.
- **`settle()` waits until the screen has settled** (`Settling.kt`). `settle(milliseconds)` is only for a shot that
  times something (a beat, a press). A shot whose state comes from the view model waits for that state.
- **Looking like the platform**: `PlatformImpersonation` (`:presentation:foundation`'s desktop source set) supplies the
  platform's answers; insets go through `LocalPlatformWindowInsets` (an internal Compose API). The app's scene is only
  its window, the system chrome a full-screen scene laid over it: a dialog (every bottom sheet) is a layer as large as
  its scene, so it would otherwise cover a taskbar, a shelf, or a menu bar. A shot's touches are in the screen's pixels.
- Fonts: the app is drawn in the fonts it bundles; only the system chrome takes the platform's: Roboto, Open Sans
  (Segoe UI's license keeps it on Windows), the Mac's own SF. The build downloads the first two, each pinned to a
  commit and checked against its SHA-256 in `build.gradle.kts`. The framing's scenes are not the app's and place
  every element by its offset from the left, so a right-to-left language's devices are mirrored by hand: as laid out
  for the others, they would cover or cut off the side its screens start at.
- **Nothing reaches outside** (`Fakes.kt`): sync shows a connected account and runs nothing, the metronome is silent,
  the tuner hears only scripted readings, the file picker writes nothing. Covers come from the copied cache.
- **Framing** renders nothing. A store image has no alpha channel (Apple refuses screenshots that have one).
- **The shots** are `shots` in `ListingShots.kt`, each with a `drive` block that brings the app to its state through
  `CampfireViewModel`; keep their rules there so a retake is the same picture. Headlines and chips are drawn by the
  framing, never into the renders.
- **Promo video footage** (`Promo.kt`, `--only promo`): `record` draws a frame every 1/60 s of the scene's clock, so
  animations play at their own speed however slow drawing is. A tap within a clip is press and release on separate
  frames at the label's middle, since `tap` settles between them. A clip that types raises `OnScreenKeyboard`, which
  the app is told of as the platform's keyboard inset.

## Benchmark

`./gradlew :tools:screenshots:benchmark` is the owner's only: its numbers are the machine's, comparable only with its
own earlier runs. The transitions suite runs over the committed `library/` (real covers, labels, and tags
cost more than generated ones); its frame phases (`PhasedFrame.kt`) are private fields of `ImageComposeScene`: re-check
after every Compose update (a failed lookup times `render` whole and says so).

## UI tests

`./gradlew :tools:screenshots:test`, run by `tests.yml` (on Linux in two parts); a commit runs those of the packages it
changes (a screen's, or a test's own; `ui_test_args` in `.githooks/lib.sh`), so a changed screen's tests are updated in
the same commit. Each test starts the whole app with `runAppTest` (real view model, use cases, repositories, and files in
a temporary home) and drives it like a user, through Compose's `SkikoComposeUiTest` at a density of one, so a `TestWindow` is in dp. A right-to-left test runs in Hebrew.

- **Flows** (`*FlowTest`, in the package of the screen each drives) are one user's session, restarted midway
  (`restart()`), five minutes of CI together.
- **The random walk** (`RandomWalkTest`) acts at random from a seed (on a push to main and in a release's run, one the
  log names, `longSteps` long), failing on a crash, a dead end, a control that leaves the press on it, a return from
  Recents to something else than was left (`WalkReturn.kt`), or a library that lost something or is not what the app
  holds (`WalkedLibrary`); offline (`offlineFakes`), inside the JVM
  (`WalkTargets.kt`), copying and pasting on a clipboard of its own (`OwnClipboard`), typing where a keyboard would
  (`typeIntoField`: a field under a sheet stays focused in its own window, so two can be). An even seed walks at a
  desktop, an odd one on a phone. What `PressWhileTypingTest` presses comes from the same seed.
- **The screen tour** (`ScreenTourTest`) runs `:presentation:shell`'s `ScreenTour`, the one every release build's start
  check runs too (`runAppTest`'s `onScreenTourFinished`, through `CampfireAppHost.Content`'s `wrapApp`), and checks
  that it reached every `DialogType` the JVM lists.
- **Combinations of settings** (`SongDetailsCombinationsTest`, `MainScreensCombinationsTest`): every pair of values of two
  settings is met once, so a new preference goes into `songDetailsSettings` or `mainScreensSettings`, or into
  `unvariedPreferences` with the reason (`PreferencesClassedTest` fails until it does), and three settings deciding one
  thing together into `songDetailsCombinations`, where the dock's switches are in every combination. An expectation says
  what a player must be able to reach, never the condition the screen itself is drawn by, which would agree with a hole. `CAMPFIRE_COMBINATION=<number>` runs a failed one alone.
- **Generated presses** (`SoundPressesTest`, `campfire.soundSequences`; `NameHandsTest`, `campfire.nameSequences`) run the
  whole app but its screens (`runHeadlessApp`) hundreds of times in seconds, on virtual time (`VirtualMain`), calling what
  the screens call, against a model of what was asked for. A failure names its seed and the fewest presses that still
  fail. Where a press may rightly be decided either way (one made while a song ends by itself), the model claims nothing
  until all has settled. `NameHandsTest`'s files are real ones, read and written on real threads: a failure that is a
  matter of timing may take several runs of its seed. It also ends the process (`HeadlessApp.endProcess`), which starts again
  on the same files, with or without the screens' saved state.
- **Generated typing** (`FormTypingTest`, `campfire.typingSequences`): every field outside the song editor, found through
  `screenTourStops`, typed into as fast as a key repeat and through `AppTestScope.inputMethod`, against a plain string.
  `EditorVisualComposingTest` (`campfire.composingSequences`) composes in a line of the Visual pane, against the same
  letters typed plainly, through a model of the browser's own field: it moves its caret and counts its places by itself.
  `EditorVisualMixedEditsTest` (`campfire.visualEditSequences`) mixes that pane's edits with undo, the Text pane, and saves.
- **Generated damage** (`BrokenSongSoundTest`, `campfire.brokenSongSequences`): songs with everything that sounds, broken
  by `SongDamage`, engraved, arranged, and mixed; the loop must have the bars the page lights.
- **Assert what a user sees or what lands on disk**: semantics found by text read from the resources (`string`,
  `pluralString`, never typed English) or the library folder, or pixels where semantics cannot tell. Never the view
  model's fields; a test that would fail after a correct rewrite of the screen is the wrong test. The ways to a screen
  or sheet that several tests take are `AppTestNavigation.kt`'s.
- The library is the demo songs plus the `src/test/resources/songs` and `setlists` files a test names; never the tool's
  own `library/`. A preferences document is written, so no onboarding, no planted demo, and no question dialogs; covers
  are off unless asked for. `isFirstRun` starts from an empty data directory instead, in English.
- **What may be faked** is only what reaches outside or picks files (`Fakes.kt`, `TestFakes.kt`, a test's own
  `extraFakes`, the test's file picker, whose `pickedFiles` a test may change and whose `savedFiles` keep what Save
  wrote). A new fake comes with its test.
- **The keyboard** is the test's to raise (`keyboardHeight`). It reaches the app twice, through
  `LocalPlatformWindowInsets` and through the scene's own insets, since a dialog (every bottom sheet) is a layer of the
  scene and `imePadding` reads its root's insets, not the composition's.
- **The platform** is Android's phone unless a test passes `platform`: it has no keyboard, so tooltips name no keys
  and the desktop's shortcuts (Ctrl+1 … 6) are not heard. A test of keys or hints passes `ImpersonatedPlatform.WINDOWS`
  in `TestWindow.DESKTOP`, whose keys are Ctrl on any machine, and writes them with `keys(KeyShortcut.X)`. Keys are
  sent to `onRoot()` with `performKeyInput`, hovering with `performMouseInput { enter(center) }`.
- **A resize** (`resizeWindow`) reaches the app through the test's own window info (`ResizableWindowInfo`); the test
  steps the clock or waits for what follows.
- **Back** is the test's to send too (`pressBack`, `swipeBack`, or a gesture held through `startBackGesture` for a test
  stepping `mainClock` itself): only the desktop app's window turns Escape into a back event.
- **`viewModel` and `dataDirectory`** reach the paths no screen drives (`AppExitTest`): a holder is called inside
  `runOnIdle`, a suspending member with `runBlocking` outside it; `storedPreferences()` / `storedSetlist()` read what
  landed. **`restart()`** starts the app anew on the same data, settling like a desktop quit, and
  finds what the disk held as the exit let go; reread `viewModel` after. Never `ViewModelStore.clear()` outside it. An import stage nothing
  produces yet is put up through the import's state (`ImportStagesTest`), never by faking a use case.
- **The test's picker receives an archive into the staging folder** as a platform's intake does.
- The view model keeps `Dispatchers.Main` (Swing) while the composition runs on the test clock, and library writes
  happen on IO threads: wait with `waitForLibrary` / `waitUntil`, never a sleep. The composition's effects run on a
  standard test dispatcher, never an unconfined one, which would resume an effect back from `Dispatchers.Default` on
  that worker and let layout race it: queued effects run as the clock moves, so `runAppTest` waits for idle before
  handing over. A flaky test is fixed or deleted the same day.

### Rules for flows

- A release's run repeats every test from scratch (no scheduled runs: `.claude/working-style.md`).
- A bug somebody reports gets a flow or a step of one before its fix, where a unit test cannot show it.
- A change to the startup, the preferences, or anything saved is tested at a second start (`restart()`), and what a screen
  or the view model saves of itself also at a return from Recents (`kill(isReturnedTo = true)`).
- Not covered, so still tried by hand before a release: sync with a real account, the microphone, and real devices.
