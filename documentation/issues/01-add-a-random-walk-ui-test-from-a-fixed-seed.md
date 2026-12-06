<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Add a random walk UI test that runs a short walk from a fixed seed on every push

**Challenged:** amended — a crash in `viewModelScope` (or any coroutine without a handler) never reaches the default
handler in a UI test: `SkikoComposeUiTest.runTest` runs inside kotlinx-coroutines-test's `runTest`, which collects it and
fails the test only once `runAppTest` returns, so step 5 and the second test now say so and the test attaches the trail
there; `waitForIdle` has no bound here (`testTimeout` is infinite), so a per-step watchdog names a stuck step in the log;
each step now settles on the app's import and library read before picking, a vanished target is picked again rather than
failed, and taps stay above the keyboard; the locale, the time zone, and the random picks are pinned; an attachment is
avoided by the picked file's name, and the text selection menu is probed like the other clipboard controls.

**Kind:** tests  ·  **Severity:** medium  ·  **Platforms:** all (the desktop JVM runs the UI tests)
**Files:**
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/RandomWalkTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/RandomWalk.kt` (new: the walker),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/WalkTargets.kt` (new: what may be pressed),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/CrashRecorder.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/TestFakes.kt` (`offlineFakes`),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/AppTestScope.kt` (the window's size, read only),
`tools/screenshots/build.gradle.kts`, `gradle.properties`, `tools/screenshots/CLAUDE.md`, and the app code a defect the walk
finds needs (see Tests)

Step 4 of `documentation/plans/flow-tests.md`, its first half: the walk itself, short and from a fixed seed, run on every
push with the other UI tests. Plan 02 makes it long and random every night; this plan must be worth having alone.

## Problem

The flows of step 2 (`*FlowTest`) walk the paths someone wrote down. The review of 2026-12-04 found most of its bugs off
those paths, and ran a random walk for 11,800 steps as a scratch tool that was never committed (`git log --all` has
no trace of it). Nothing in the repository taps at random, so a crash or a stranded screen on an unplanned path is found
only by hand.

## Fix

Reuse the harness as it is: `runAppTest` (`screenshots/AppTest.kt`), `AppTestScope` (`restart()`, `pressBack()`,
`swipeBack()`, `resizeWindow(width, height)`, `keyboardHeight`, and `viewModel`), `AppTestNavigation.kt`'s `tap(matcher)`
(a finger's `performTouchInput { click() }` then `waitForIdle()`) and `KEYBOARD_HEIGHT`, and the `TestWindow` sizes.

### 1. The settings: `gradle.properties` and `tools/screenshots/build.gradle.kts`

Add a section to `gradle.properties`, after "Shared copy parity test", in its style:

```properties
# ---- Random walk -------------------------------------------------------------------------------------------------
# The UI tests' random walk (RandomWalkTest, tools/screenshots): the seed it starts from and the steps it takes, on every
# push and by hand. A failing walk names the two values that reproduce it.
campfire.randomWalk.seed=1
campfire.randomWalk.steps=<measured, see Tests>
```

In `tasks.test { }` of `tools/screenshots/build.gradle.kts`, beside the existing `systemProperty("campfire.screenshots.versionName", …)`:

```kotlin
val walkSeed = project.property("campfire.randomWalk.seed").toString()
val walkSteps = project.property("campfire.randomWalk.steps").toString()
systemProperty("campfire.randomWalk.seed", walkSeed)
systemProperty("campfire.randomWalk.steps", walkSteps)
// Before the tests rather than in them: a walk stopped by the task's timeout still leaves its seed in the log.
doFirst { logger.lifecycle("The random walk starts from seed $walkSeed and takes $walkSteps steps.") }
```

`project.property`, never `findProperty` (root `CLAUDE.md`, Build); the `doFirst` captures only locals (configuration
cache). A system property is a task input, so a changed seed reruns the task.

Also in `tasks.test { }`: `testLogging { events(org.gradle.api.tasks.testing.logging.TestLogEvent.STANDARD_ERROR) }`, so
that what the walk's watchdog writes to standard error (step 4) reaches the console as it happens, even when the task's
timeout ends the test JVM before any report is written. It adds no noise: no UI test writes to standard error today (every
`<system-err>` of the 92 UI test classes in run 47495206411's reports is empty), and the pre-commit hook's `--quiet` hides it.

### 2. Nothing leaves the sandbox: `offlineFakes` in `TestFakes.kt`

What the harness already keeps in: `Fakes.kt`'s connected sync (runs and connects nothing), silent `Metronome`, and
scripted `Tuner` (the only audio output, `libs/metronome` and `libs/tuner`); `TestFakes.kt`'s `OfflineCoverArtRepository`
(cover downloads and the cover search); `CampfireAppHost.Content`'s `urlOpener = {}` (every link in Settings, the
dialogs, and the stores); the test's file picker (`canShare` and `canEmailFiles` false, photos only when
`pickedPhotos` is given, saves into `savedFiles`); `DesktopConnectivityMonitor` (`emptyFlow`); and `SyncProviders`,
empty where `campfire.dropbox.appKey` is (CI).

What still reaches outside, which a walk can open: the song details lookup (MusicBrainz, iTunes), import and picture
downloads, pages from links, and shared links. Add one module beside `disconnectedSyncFakes`, overriding the four
repositories of `:data:repository:api` (already on the test classpath) by interface, as `testFakes` does:

```kotlin
/** Everything else that would reach outside, for a test that may open any of it: the random walk. */
internal val offlineFakes = module {
    single<SongDetailsRepository> { OfflineSongDetailsRepository() }   // search: flowOf(CatalogueSearchResults(emptyList(), emptySet(), emptySet(), emptySet())); credits: flowOf(SongCreditsState.Unavailable)
    single<ImportDownloadRepository> { OfflineImportDownloadRepository() }   // download and downloadPicture: ImportDownload.Unreachable
    single<PageRepository> { OfflinePageRepository() }   // canLoadPages = false; load: LoadedPage.NotRead(LoadedPage.NotRead.Reason.UNREADABLE)
    single<SharedLinksRepository> { OfflineSharedLinksRepository() }   // shares: flowOf(emptyList()), hasPendingStops: flowOf(false), share: CreateShareResult.Failed(SharingFailure.NOT_CONNECTED), the rest null or Unit
}
```

(Comments here only say what each answers; write them as KDoc on the classes.) Walk-only, not in `testFakes`, since
`runAppTest`'s KDoc says a test may open a lookup for real.

What the walk must not press, since it reaches outside the JVM on a developer's machine or fails only because the test
JVM is headless (`java.awt.headless=true`), in `WalkTargets.kt` (step 3):

- **Reading the clipboard**: `rememberClipboardTextReader()` (`ClipboardText.desktop.kt`) asks AWT's system clipboard,
  which a headless JVM refuses with a `HeadlessException` (only an `IllegalStateException` is caught there). Its
  callers' controls: `Res.string.songs_paste_from_clipboard` and `Res.string.page_link_paste`; check
  `grep -rn 'newSongFromClipboard\|newSongFromCopiedPage' presentation` for any other label.
- **Writing the clipboard** through Compose's `LocalClipboard` (`plainTextClipEntry`, `Clipboard.desktop.kt`):
  `Res.string.settings_share_app` (Spread the word's and Settings' share, which copies where the picker cannot share)
  and `Res.string.log_dialog_copy_address`. Shared links' copies (`share_copy`, `SharingSections.kt`) are unreachable
  with `offlineFakes`, as nothing is ever shared. If tapping one of these in a probe shows that Compose's desktop
  clipboard works headless, leave it pressable instead.
- **The system's settings**: `rememberMicrophonePermission()` (`MicrophonePermission.desktop.kt`) calls `openUrl` on a
  Mac or Windows, which runs `open` or `rundll32` for real: `Res.string.tuner_open_settings` and
  `Res.string.tuner_open_sound_settings`.
- **Opening an attachment** with the system's app (`FileOpener.desktop.kt`, a real `open` / `xdg-open`, which on a Mac
  opens the file in another app): `RememberSongInfoAttachments.kt`'s `onOpen`, pressed from `SongInfoAttachmentRows.kt`'s
  row, which is labelled by the attachment's name and size, not by a string resource. The only file the walk can attach
  is the picked one (`TestFilePicker.pickAttachment` hands over the first picked file), so avoid every node whose text
  contains the picked file's name without its extension (the test songs name no attachment). The import review's rows
  of that file are avoided with it, which the import itself does not need.
- **Anything else that reaches the clipboard**: a long press on text in the editor may open Compose's text selection
  menu (`SteadyTextToolbar`), whose Copy, Cut, and Paste use the same AWT clipboard. Probe it once; if a menu appears,
  avoid its items by their text. A `HeadlessException` from any of these fails the step anyway, which is how a missed
  one shows itself (a harness failure, fixed in the walker, never in the app).
- **Never idle**: `Res.string.song_details_auto_scroll_play` (a song scrolling by itself awaits a frame forever, so
  `waitForIdle` never returns; `AutoScrollTest`'s KDoc).

Match an avoided control by its text, its content description, or its `OnClick` label, in **every** language, since the
walk changes the language: build the set once from `LocalizedStrings.get(resource, AppLocale.findByCode(language.id))`
for each `AppLanguage` but `SYSTEM_DEFAULT` (`AppTestScope.string` only knows the test's first language).

### 3. What may be pressed: `WalkTargets.kt`

Cheap, from the semantics tree after each step settles (`onAllNodes(…).fetchSemanticsNodes()`, no screenshots):

- **Pressable**: `SemanticsActions.OnClick` or `SemanticsActions.SetText` in its config, no `SemanticsProperties.Disabled`,
  not avoided (step 2), and the centre of its `boundsInWindow` inside the window (`AppTestScope` gains a read-only
  `val windowSize: IntSize get() = windowSize.value`, renaming the constructor's private parameter): a pager builds its
  next page off screen, and a tap outside the window reaches nothing (`tapScrolledTo`'s KDoc). With the keyboard up, the
  centre must also be above it (`y < windowSize.height - keyboardHeight`): a finger there would press the keyboard.
- **Layer**: where any node has `isDialog()` or `isPopup()` (a sheet, a menu), the targets are the pressable nodes under
  one (`hasAnyAncestor(isDialog() or isPopup())`); where none is pressable there (a tooltip), every pressable node, as a
  finger's tap on the scrim. Check once in a probe that a `performTouchInput { click() }` on a node behind a sheet closes
  the sheet rather than pressing the node; if it presses the node, keep the layer rule strict.
- **Nothing to press**: no target. Then wait, bounded, for one (`waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS)`, 10 s, a screen still
  loading), then lower the keyboard and `pressBack()`, then wait again; still none is the failure "a screen with nothing
  to press". Not a fixed wait: each returns as soon as a target is there.

Order the targets as `fetchSemanticsNodes()` gives them (the tree's order), so that a seed picks the same node on
the same screen.

**Settle before picking**, since `waitForIdle` waits for Compose only, never for the app's work on `Dispatchers.Default`
and IO, and the tree a seed picks from must not depend on how fast that was: after every action, `waitUntil`
(bounded, 10 s) the view model's `importController.isImporting` is false and its `queuedImportCount` is 0, then
`waitForIdle()`, then fetch the targets. The pick is by index into that list; press it through a matcher of the node's
own identity (`SemanticsMatcher` on its `id`); if it is gone by then (an answer arrived meanwhile), fetch again and pick
again with the same `Random` rather than fail, and note `(re-picked)` in the trail. Not a fixed wait: each check returns
as soon as it holds.

### 4. The walker: `RandomWalk.kt`

`internal fun AppTestScope.randomWalk(seed: Long, steps: Int, avoidedNames: Set<String>)` with one
`kotlin.random.Random(seed)` deciding everything. Each step picks an action by weight, does it, then `waitForIdle()`.
Start with these weights and tune them only for time:

| Action | Weight | What it does |
|---|---|---|
| tap | 50 | a random target, `performTouchInput { click() }`; a field tapped raises the keyboard (`keyboardHeight = KEYBOARD_HEIGHT`) when the window is a phone's |
| long press | 5 | a target with `SemanticsActions.OnLongClick`, `performTouchInput { longClick() }`; a tap where none has one |
| type | 10 | a node with `SetText`: tapped, keyboard up, then `performTextInput` of a random entry of a fixed list, or now and then `performTextClearance()`; a tap where none has one |
| scroll | 10 | a node with `SemanticsActions.ScrollBy` whose centre is in the window, `performTouchInput { swipeUp() }` (or down, left, right at random) |
| back | 12 | with the keyboard up, `keyboardHeight = 0.dp` (Android's back lowers the keyboard first); else `pressBack()`, one time in four `swipeBack()` |
| resize | 4 | `resizeWindow` to one of 360×640, 640×360, 800×1280, 1024×720 (dp) |
| language | 4 | `runOnIdle { viewModel.preferencesController.setLanguage(language) }`, a random `AppLanguage` but `SYSTEM_DEFAULT` (the machine's own, which would make a seed differ between machines) |
| restart | 5 | `restart()` |

The typed texts: a short fixed list covering what the review's bugs came from: a chord in brackets (`[Am]la la`), a
directive (`{title: Walked}`), Hebrew (`שיר ארוך`), accented Latin, a multi-line tab block, a 300-character line, a blank.
**Never an address** (`http`, `www.`, `campfire:`): the walk types no link the app could act on.

Keep the last 30 actions in an `ArrayDeque`, each one line: the step, the action, the target's text or content
description and role, and the window size and language, such as `412: tap "Settings" (Tab) at 360×640, he`. Wrap each
step in `try { … } catch (throwable: Throwable)` and throw
`AssertionError(message, throwable)` whose message starts with one line naming the seed, the step, and the steps
(`The random walk from seed 1 failed at step 412 of 120: <the throwable's message>`), then the command that reproduces
it (`./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.RandomWalkTest' -Pcampfire.randomWalk.seed=1 -Pcampfire.randomWalk.steps=120`),
then the trail. A dead end (step 3) fails the same way. At the end, `println` the steps taken and a hash of the whole
trail (`trail.joinToString("\n").hashCode()`), so that two runs of a seed can be compared. Keep the seed, the step
reached, and the trail in a small object the test holds (step 6 attaches them to a failure that surfaces only after the
walk).

**A step that never idles**: `waitForIdle` has no bound in this harness (`SkikoComposeUiTest`'s `testTimeout` is
`Duration.INFINITE` unless given, and `runAppTest` gives none), so a screen that animates forever holds the test until
Gradle's 20-minute timeout kills the JVM, with no report. A daemon watchdog thread, started with the walk and stopped in
a `finally`, checks the current step's start time; past 60 seconds on one step it writes the failure message (seed,
step, the reproducing command, the trail, and "never became idle after <action>") once to standard error, which section
1's `testLogging` shows in the console at once. Probe it once on the known case (tap `song_details_auto_scroll_play` on
purpose in a scratch test): if setting `mainClock.autoAdvance = false` from the watchdog lets that `waitForIdle` return,
do so and have the walker throw the message as a normal failure; otherwise the printed message is enough. Never a
shorter `testTimeout` for the walk: it bounds the whole `runTest` too.

The walk asserts only crashes and dead ends, never data, so a write a restart races (`restart()`'s KDoc: any write but
the debounced ones, the draft, and an import is the test's to wait for) cannot fail it.

### 5. Crashes the harness does not see: `CrashRecorder.kt`

An exception in composition or in a `LaunchedEffect` already fails the test: the composition runs on the test's
dispatcher, and Compose throws it from the next `waitForIdle`. The rest land in one of three places:

- **A coroutine with no handler of its own** (the view model's `viewModelScope` on Swing's `Dispatchers.Main`, the
  library read `startCampfireDependencyGraph` launches): `SkikoComposeUiTest.runTest` runs the test inside
  kotlinx-coroutines-test's `runTest` (compose ui-test-desktop 1.13.0 calls `TestBuildersKt.runTest`), whose exception
  collector takes every such exception while a test runs, keeps it from the thread's handler, and fails the test with it
  when `runTest` ends: after the whole walk, without its step. The test therefore wraps `runAppTest` (step 6) and
  attaches the walk's seed, last step, and trail to whatever it throws. The probe in step 6 confirms the path; if such
  an exception reaches the default handler instead, the recorder below catches it at its step.
- **`ApplicationScope`** (`presentation/foundation/.../presentation/Module.kt`) has a handler that prints
  `"A job of the app's own ended in an exception nothing caught: $throwable"`, and **`RepositoryEnvironment.scopeFor`
  and `SyncEnvironment`** log `"A $name job ended in an exception nothing caught: $throwable"` through `Logger.Standard`,
  which is `println`: handled, so only printed, and the test passes.
- **A plain thread** dying (not a coroutine) goes to `Thread.getDefaultUncaughtExceptionHandler()`, else is printed.

So `CrashRecorder` (an `AutoCloseable`, opened with `use` around the walk) sets a default uncaught-exception handler that
records the throwable and calls the previous one, and replaces `System.out` and `System.err` with streams that write
through to the originals and record every line containing `exception nothing caught`; `close()` restores all three, in
a `finally`, so the next test class in the same JVM gets the streams Gradle gave it. After each step, the walker throws
the first record (step 4's message wraps it). The phrase appears nowhere in the UI tests' output today (none of the 92
classes' reports of run 47495206411 holds it; the only line of their output that reads as an error is
`Could not access "preferences.json".`, 13 times, which it does not match). Not overriding `Logger` and `ApplicationScope`
in Koin instead: `startCampfireDependencyGraph` builds the repositories on `Dispatchers.Default` before the test's fakes
are loaded, so an override may come too late. `installProcessLog` (`ProcessLog.jvmShared.kt`) does the same teeing for
the desktop app's log and is the pattern to follow; it is never called in the tests.

### 6. The test: `presentation/ui/RandomWalkTest.kt`

In `com.pandulapeter.campfire.presentation.ui` (beside `AppKeyboardShortcutsTest`): the walk covers the whole app, and
the pre-commit hook (`ui_test_args` in `.githooks/lib.sh`) then runs it whenever a file of that package changes
(`CampfireApp.kt`, `CampfireViewModel.kt`, and the shell's other root files). Two tests:

```kotlin
@Test
fun `random taps, typing, backs, resizes, language changes, and restarts never crash the app or strand the user`() = runAppTest(
    songs = WALK_SONGS,
    setlists = listOf(DATED_SETLIST),
    pickedFiles = listOf(<one ChordPro file of the test resources, as ImportFlowTest builds its ImportedFile>),
    extraFakes = listOf(offlineFakes),
) {
    randomWalk(seed = systemLong("campfire.randomWalk.seed"), steps = systemLong(…).toInt(), avoidedNames = …)
}

@Test
fun `a crash in a job the app launched fails the walk`() = runAppTest { … }
```

`WALK_SONGS`: a few of `src/test/resources/songs` for variety: `campfire_tests-a_tune.cho` (ABC notation),
`campfire_tests-shir_aroch.cho` (Hebrew), `campfire_tests-the_long_road_north.cho` (tabs, grids, tempo, time), and
`campfire_tests-the_turning_tide.cho`. The picked file: `campfire_tests-a_new_song.cho`, built as `ImportFlowTest`
builds its `firstSong`; its name is what step 2 avoids. Read the system properties with a clear failure when absent (the
IDE's runner without Gradle): `checkNotNull(System.getProperty(name)) { "Run through Gradle, which passes $name." }`.

Pinned so that a seed takes the same path on any machine, as far as the app decides it:
- `Locale.setDefault(Locale.US)` and `TimeZone.setDefault(TimeZone.getTimeZone("UTC"))` inside the test block, each
  restored in a `finally` (`runAppTest` already restores the locale; the time zone is the test's). The language picker
  in Settings offers System default, which the walk may tap; it then speaks the pinned locale, not the machine's.
- `extraPreferences` with `isRandomPicksEnabled` false and `isRandomPicksQuestionAnswered` true: the songs list's five
  random picks are drawn from `Random.Default` (`RandomPicksDraw`) once a library passes 20 songs, which a long walk's
  imports and new songs can reach. The walk may switch them on again in Features; past 20 songs a replay may then
  differ, which only the trail makes up for.

What is not pinned, and need not be: the wall clock (a date picker opens on the current month, and relative times
read the clock), so a seed's path may change from one month to the next; it can then fail only on a real defect, which
is what it is for.

Wrap the `runAppTest(…)` call: a failure it throws after the walk returned or failed (step 5's first kind) is rethrown
as an `AssertionError` naming the seed, the last step reached ("at or before step N"), the reproducing command, and the
trail, kept in step 4's object; a failure the walker already formatted is rethrown as it is.

The second test proves step 5: open a `CrashRecorder`, launch `error("…")` in
`KoinPlatform.getKoin().get<ApplicationScope>()` (a `CoroutineScope` itself) inside `runOnIdle`,
`waitUntil` it is recorded, and assert the walker's check throws; then launch `error("…")` in `viewModel.viewModelScope`
and assert that `runAppTest` as a whole fails with it (`assertFailsWith` around the call, the cause or the message
naming it). If the second half shows the exception reaching the recorder instead, assert that, and correct step 5's
first bullet in the KDoc. Without this test, a recorder that records nothing would pass every night.

## Tests

While iterating:

```
./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.RandomWalkTest'
```

- **The push walk's length**: run 200 steps once (`-Pcampfire.randomWalk.steps=200`) and read the time from
  `tools/screenshots/build/test-results/test/TEST-com.pandulapeter.campfire.presentation.ui.RandomWalkTest.xml`. Set
  `campfire.randomWalk.steps` to what takes **about 15 seconds** on this runner (round down to a multiple of 10); it
  joins about six minutes of UI tests on every push. Write the time per step in the report: plan 02 sizes the nightly
  walk from it.
- **Determinism**: run the fixed seed twice more (`--rerun`) and compare the printed trail hashes. Equal is the goal. If
  they differ, the first differing line of the two trails names the action whose outcome depends on the IO threads'
  timing: add what it waits for to the settle step (step 3), as the import's is; try twice at most, then land with the
  difference named in the report. A different path is not a flaky failure: the walk fails only on a crash, a dead end,
  or a stuck step, never on where it went, so what must never happen by chance is a harness failure (a vanished target,
  a dead end that was a slow screen), which step 3's re-pick and bounded waits rule out.
- **No fixed waits**: no `Thread.sleep`, `delay`, or `mainClock.advanceTimeBy` as a wait.
- Before the commit, the whole `./gradlew :tools:screenshots:test`, and `./gradlew desktopTest` if app code changed.
- After editing `tools/screenshots/CLAUDE.md`, `python3 .github/scripts/check_doc_names.py tools/screenshots/CLAUDE.md`.

**`tools/screenshots/CLAUDE.md`**, "UI tests": one line after the Flows bullet, such as "**The random walk**
(`RandomWalkTest`) taps, types, goes back, resizes, changes the language, and restarts from `campfire.randomWalk.seed`,
failing on a crash or a screen with nothing to press; it runs offline (`offlineFakes`) and presses nothing that leaves
the JVM (`WalkTargets.kt`)." The file is past its 1,500-word module budget (1,861 words at `4abd4bd67`, counted as
`.github/scripts/check_sizes.py`'s `words()` counts, without the license header:
`python3 -c "import sys; sys.path.insert(0, '.github/scripts'); import check_sizes as c; print(c.words(open('tools/screenshots/CLAUDE.md').read()))"`):
tighten other lines (the Benchmark section's transitions paragraph is the wordiest) so the count does not grow.

**A walk that fails on a real app defect**: read the owning package's `CLAUDE.md` and `presentation/CLAUDE.md`, and fix
it first in a commit of its own, with a unit test where one can show it, if the fix is small; then this plan's commit.
If it is not small: keep the walk, set `campfire.randomWalk.seed` to a seed that passes, and name the failing seed, its
step count, and the trail in the report, as a defect left for the owner. A failure the harness causes (a target that
vanished between finding and pressing, an avoided control missed) is fixed in the walker. Never `@Ignore`.
