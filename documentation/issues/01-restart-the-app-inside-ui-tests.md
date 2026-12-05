<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Let a UI test restart the app on the same data folder, and start the onboarding test twice for real

**Challenged:** amended — the host split is now prescribed (two `inline` functions, since `Benchmark.kt` calls
`withCampfireApp` with a suspending block), `restart()` waits for idle before the settle (the editor reports its text
through an effect on the test clock), the writes the settle does not await are named with the rule that a test waits
for them on disk first, `restart` and `viewModel` are handed to `AppTestScope` as lambdas from `runApp` (the launch
timeout is private there), the CLAUDE.md line "Never `ViewModelStore.clear()` mid-test" is reworded, and the time
budget is set against the measured suite.

**Kind:** tests  ·  **Severity:** high  ·  **Platforms:** all (the desktop JVM runs the UI tests)
**Files:** `tools/screenshots/src/main/kotlin/com/pandulapeter/campfire/screenshots/CampfireAppHost.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/AppTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/AppTestScope.kt` (new, moved out of `AppTest.kt`),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/firstRun/FirstRunTest.kt`,
`tools/screenshots/CLAUDE.md`

Step 1 of `documentation/plans/flow-tests.md`. Every later plan in this folder calls the `restart()` this one adds, so
it lands first; if it cannot be made to work, stop the run here (the later plans are skipped with it).

## Goal

Nothing in the UI tests ever starts the app a second time: `runAppTest` starts one app per test. A fix of the review of
2026-12-04 brought the onboarding back at every start and passed every test. After this plan a test calls `restart()`:
the app is closed and started again on the same data directory, with a new Koin graph and a new view model, as a
killed process comes back, and `FirstRunTest` starts the app twice for real instead of faking the second start.

## How a start is made today

- `withCampfireApp` (`CampfireAppHost.kt`, main source set, 193 lines, shared with the renders and the benchmarks) makes a
  temporary home, sets `user.home`, calls `writeData(dataDirectory)`, sets `PlatformImpersonation.platform`, calls
  `SingletonImageLoader.reset()`, then:

  ```kotlin
  val koin = startCampfireDependencyGraph().koin
  koin.loadModules(listOf(fakes), allowOverride = true)
  val host = CampfireAppHost(koin = koin, dataDirectory = dataDirectory, chrome = chrome, density = density)
  try {
      return block(host)
  } finally {
      host.owner.viewModelStore.clear()
      stopKoin()
  }
  ```

  It is `inline`, and its callers (`Render.kt`, `Benchmark.kt`, `TransitionBenchmark.kt`, `AppTest.kt`) take the one
  `host`. `CampfireAppHost.owner` is a `SceneOwner` (lifecycle, view model store, saved state); `CampfireAppHost.Content`
  makes the view model with `koinViewModel<CampfireViewModel>()` under that owner.
- `runApp` (`AppTest.kt`, 473 lines) loads the test's fakes with `host.koin.loadModules(fakes, allowOverride = true)`,
  calls `setContent { … host.Content(…, onViewModel = { viewModel = it }, onAppReady = { isAppReady = true }) }`
  (wrapped in the back input's `DisposableEffect` and the `ResizableWindowInfo` provider), waits
  `waitUntil(timeoutMillis = LAUNCH_TIMEOUT_MILLIS) { isAppReady }` and `waitForIdle()`, and builds
  `AppTestScope(…, viewModel = checkNotNull(viewModel) …, …)` with `val viewModel`.

What a restart has to deal with (checked at commit `14c950ac4`):

- **Koin is global** (`stopKoin()` / `startKoin`). Koin's Compose `currentKoinScope()` notices a closed root scope and
  resets to the new one, which is how the existing tests already start many apps in one JVM; nothing in
  `presentation/*/src/commonMain` calls `getKoin()` in a composable. `ArchiveReceiver.kt`'s `archiveReceiver()` reads
  `KoinPlatform.getKoin()` at each call, so it follows the new graph.
- **Scopes outlive Koin.** `ApplicationScope` (`:presentation:foundation`, public, a `@Single` built in
  `PresentationFoundationModule.applicationScope()`) and the internal `RepositoryEnvironment` / `SyncEnvironment` scopes
  (`DataRepositoryModule.repositoryEnvironment`, `DataSyncModule.syncEnvironment`, each `SupervisorJob() +
  Dispatchers.Default`) are never cancelled by `stopKoin()`. A killed process loses them; in the test JVM they live on.
  Cancel `ApplicationScope` on a restart (it can be reached: `host.koin.get<ApplicationScope>().cancel()`); the two
  internal ones cannot be reached from this module and are left, as they already are between tests. Nothing in the
  old graph watches the folder, so they are quiet once the writes below are over (there, the two ways they are not).
- **Writes still waiting.** The text size, the metronome and export settings, and the tempo and capo overrides wait for
  a debounce (`PendingWrites`), and the editor's draft is stored on the way out. `AppExitController.onAppPaused()` (what
  the app's own `LifecycleEventEffect(Lifecycle.Event.ON_PAUSE)` in `CampfireApp.kt` calls) launches those writes with no
  handle to await, so a restart through the lifecycle would race the next start reading the same files. Await them
  instead with `runBlocking { viewModel.settleSynchronizationBeforeExit() }` (`AppExitController.kt`), the desktop
  quit's path, which cancels and settles an import (a review that is up is dropped, its staging deleted), stores or
  removes the draft, flushes the same writes, and waits for sync (the fake's `startScheduledSynchronization()` returns
  null, so it returns at once). `AppExitTest` already calls it so. Do not move `owner`'s lifecycle to CREATED before
  the restart: its ON_PAUSE would launch a second draft write after the awaited one. The editor's leaving composition
  does not drop the draft: `ReportDraft`'s `onDispose` calls `EditorSession.onEditorClosed`, which keeps the text while
  the back stack still holds the editor, as it does here.
- **Writes the settle does not await.** Every other write is launched where the tap happens and runs `NonCancellable`
  to its end (`SongRepositoryImpl`, `SetlistRepositoryImpl`; JVM writes are a temporary file moved over the target, so
  never torn): a preference a tap sets, a song saved, renamed, or deleted, the first run's preferences write. Cancelling
  the view model does not stop them, so one still running at a restart lands after the next start has read the file.
  The rule for every flow: **before `restart()`, wait on disk (`waitForLibrary`) for what the step before wrote**. The
  same holds for the pictures: the old graph's `ImageRepositoryImpl` prunes on the `RepositoryEnvironment` scope, which
  a restart does not cancel, after each library read its own song repository makes; wait for the library's
  `files/` folder to hold what a save leads to before restarting.
- **Process-wide state** the harness sets: `PlatformImpersonation.platform` (stays), `Locale.getDefault()` for a first
  run (stays, `runAppTest` restores it at the end), Coil's `SingletonImageLoader` (reset at every start, as
  `withCampfireApp` explains). A new `SceneOwner` per start gives the new view model a fresh `SavedStateHandle`: no saved
  instance state is handed over, as iOS and an Android task swiped away come back.
- **Test state** in `runApp`: `isAppReady`, `viewModel`, and `keyboardHeight` (a new start has no field focused, so the
  keyboard is down: set it to `0.dp`). The window size and the back input stay (the back input is added to the scene's
  dispatcher by the outer `setContent`, which stays composed).

## Fix

1. **`CampfireAppHost.kt`**: split the start and the stop out of `withCampfireApp` so a start can be repeated over the
   same data directory, keeping `withCampfireApp`'s signature for its other callers. The shape:

   ```kotlin
   /** Starts the app's graph over [dataDirectory], which [withCampfireApp] has made, as a process starting does. */
   internal fun startCampfireHost(dataDirectory: File, chrome: SystemChrome, density: Float): CampfireAppHost {
       SingletonImageLoader.reset()
       val koin = startCampfireDependencyGraph().koin
       koin.loadModules(listOf(fakes), allowOverride = true)
       return CampfireAppHost(koin = koin, dataDirectory = dataDirectory, chrome = chrome, density = density)
   }

   /** What a process ending takes with it: the view model, the app's own scope, and the graph. */
   internal fun CampfireAppHost.stop() {
       owner.viewModelStore.clear()
       koin.get<ApplicationScope>().cancel()
       stopKoin()
   }
   ```

   Then move the home, `user.home`, the data directory check, `writeData`, and `PlatformImpersonation` handling into
   `internal inline fun <T> withCampfireHome(platform: ImpersonatedPlatform, writeData: (File) -> Unit, block:
   (dataDirectory: File) -> T): T`, and make `withCampfireApp` that plus one start: `withCampfireHome(platform,
   writeData) { dataDirectory -> val host = startCampfireHost(…); try { block(host) } finally { host.stop() } }`. Both
   stay `inline`: `Benchmark.kt`'s `withBenchmarkApp` calls `withCampfireApp` from a suspending function with a block
   that suspends, which a non-inline lambda would not allow. `Render.kt`, `Benchmark.kt`, and `TransitionBenchmark.kt`
   then need no change. `runApp` calls `withCampfireHome` and starts and stops hosts itself, its `finally` stopping the
   host that is current, not the first one. Keep the KDoc of `withCampfireApp` true. If cancelling `ApplicationScope`
   breaks a render (it should not: the scope is the app's, and the render is over), cancel it only in the restart and
   say why in a comment.
2. **`AppTest.kt`**: move `AppTestScope` (and `ResizableWindowInfo` / `KeyboardInsets` if it reads better) into a new
   `AppTestScope.kt` beside it, so `AppTest.kt` does not grow past 500 lines (tests are not measured by
   `check_sizes.py`, but the code-style skill keeps files small). Then in `runApp`:
   - hold the host in `var host by mutableStateOf(…)` and `var isAppShown by mutableStateOf(true)`; compose
     `if (isAppShown) key(host) { host.Content(…) }` inside the existing providers, so a new host is a new composition
     of the app and the old one's effects are disposed;
   - load the test's `fakes` after every start (`host.koin.loadModules(fakes, allowOverride = true)`), since the new
     graph has only `Fakes.kt`'s;
   - hand `AppTestScope` two lambdas built in `runApp`, which holds the host, `isAppReady`, the view model, and the
     private `LAUNCH_TIMEOUT_MILLIS`: `currentViewModel: () -> CampfireViewModel` behind `val viewModel get() =
     currentViewModel()`, and `restartApp: () -> Unit` behind `fun restart()`. Document on `viewModel` that a test
     reads it again after `restart()`, never a copy taken before.
3. **`AppTestScope.restart()`**, in this order, each step with a one-line comment saying why:

   ```kotlin
   /**
    * The app closed and started again on the same data directory, with a new Koin graph and a new view model, as a
    * process killed in the background comes back: what was written is read again, and nothing of the last start's
    * memory, screens, or saved state is handed over. What was still waiting for its debounce, the editor's draft, and
    * an import under review are settled first, as a desktop quit settles them; any other write is the test's to wait
    * for on disk before calling this.
    */
   fun restart() {
       // the editor reports its text through an effect on the test clock: let it run, or the draft stored is stale
       waitForIdle()
       runBlocking { viewModel.settleSynchronizationBeforeExit() }
       keyboardHeight = 0.dp
       // close the window: the app's composition leaves before its graph does
       // stop the host (clear the view model store, cancel ApplicationScope, stopKoin), start a new one over the same
       // data directory, load the fakes, reset isAppReady and the view model, show the app again
       // waitUntil(LAUNCH_TIMEOUT_MILLIS) { isAppReady }, then waitForIdle(), exactly as the first start does
   }
   ```

   Call `waitForIdle()` after hiding the app and before stopping the host. No fixed wait anywhere. `stop()` must be
   safe to reach from `runApp`'s `finally` after a restart that failed halfway (Koin already stopped): keep a flag, or
   stop only a host whose Koin is still `GlobalContext.getOrNull()`.
4. **`tools/screenshots/CLAUDE.md`**: the "One app start per image (`withCampfireApp` …)" bullet and the "**`viewModel`
   and `dataDirectory`**" bullet of UI tests say one start per test; add that `restart()` starts the app again on the
   same data (settling as a desktop quit does; other writes are waited for on disk first), and that `viewModel` is read
   again after it. The same bullet's "Never `ViewModelStore.clear()` mid-test" becomes "never outside `restart()`".
   The file is already past its 1,500-word module budget (1,919 words, `MODULE_WORDS` in
   `.github/scripts/check_sizes.py`): replace words rather than add them (net zero or fewer), or the hook prints a
   note.

## Tests

In `FirstRunTest.kt` (94 lines), replace the faked second start of

```kotlin
@Test
fun `an onboarding left unfinished opens again at the next start and is then no longer owed once skipped`() =
    runAppTest(extraPreferences = mapOf("isOnboardingPending" to JsonPrimitive(true))) {
```

with a real one: `runAppTest(isFirstRun = true)`; the welcome page shows (`Res.string.onboarding_welcome_title`);
`waitForLibrary { isOnboardingPending() == true }` and `waitForLibrary { libraryFiles() == DEMO_LIBRARY }` (the
planting must be over before the restart, or the test races it); `restart()`; the welcome page shows again and the
library is still `DEMO_LIBRARY`; tap `Res.string.onboarding_skip`; `waitForLibrary { isOnboardingPending() ==
false }`; `restart()`; the onboarding is gone (`onNodeWithText(string(Res.string.onboarding_welcome_title))
.assertDoesNotExist()`), the songs list shows `HOUSE_TITLE` and `HOME_TITLE` (wait as the first test does, with
`SONGS_TIMEOUT_MILLIS`), What's new is not shown (`whats_new_title` with the version, as the first test builds it), and
`libraryFiles() == DEMO_LIBRARY`. Drop the `JsonPrimitive` import if nothing else uses it. Name it as one sentence,
e.g. `` `an onboarding left unfinished opens again at the next start, and once skipped it stays gone` ``.

That test is also the restart's own test: it fails if the second start does not read the first one's preferences, or
reuses its view model. If it exposes a real defect in the app (the onboarding or the demo coming back), fix that
defect in its own commit before this plan's, with a unit test where one can show it; if the fix is not small, revert,
leave this plan's file, and note why in the report (every later plan depends on this one, so the run stops).

Verification:

```
./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.firstRun.FirstRunTest'
./gradlew :tools:screenshots:test                       # the whole UI suite, before the commit: nothing else may break
./gradlew :tools:screenshots:compileKotlin              # the renders and benchmarks still build (main source set)
```

`java.awt.headless` is set by the test task, so the Ubuntu runner needs no display. Measure the time this plan adds:
the `time` attribute of `tools/screenshots/build/test-results/test/TEST-com.pandulapeter.campfire.presentation.ui.firstRun.FirstRunTest.xml`
before and after; budget **under 10 seconds** added (two restarts). Say the figure in the commit's report line. For
scale: the whole UI suite (276 tests) took about six minutes on `tests.yml`'s Ubuntu runner (run 47437772492, the
`:tools:screenshots:test` task from 22:31 to 22:37), so a start is a second or two there.
