<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :app:desktop

Koin is started before the window opens (the graph belongs to the process); the view model is obtained outside
`Window` so resizing doesn't reset it.

## Startup order

`main` first calls `configureSwingGlobalsForCompose`, then on Linux `setLinuxWindowClassName`. **Nothing may start the
AWT toolkit before them**: on Linux that sets the display scale, which AWT reads once (a HiDPI Xft.dpi desktop gets a
1x window otherwise). Asking `Desktop` anything starts AWT, which is why the open-file handler is registered on macOS
only.

## Quitting

- The window's close, `DialogType.ConfirmExit`, and the macOS quit (app menu / Cmd+Q never reach `onCloseRequest`;
  caught with `Desktop.setQuitHandler`) all go through `CampfireViewModel.requestExit`, which waits for a pending save
  and asks the unsaved changes question, then, while an import is received, downloaded, or unpacked, whether to stop
  it (`StopImportBeforeExit`; staying answers a macOS quit with `cancelQuit`). One being written asks nothing.
- The macOS quit keeps its response and answers it later: cancelling up front aborts a logout or shutdown.
- All go through `DesktopExit.leave`, which asks the above, hides the window, and then runs
  `settleSynchronizationBeforeExit` — an import still being read is cancelled, a writing import may finish (up to 30 s),
  every batch is then let go of and what it staged deleted before the process ends (a review or failure on screen
  included; a deletion only launched would lose the race with the process ending), then the library's writes under way
  may finish and the draft and the waiting values are stored (up to 10 s), then the pending automatic
  sync run may finish (up to 15 s), then it is stopped.
- **Being asked for meanwhile keeps the app open**: a file, a link, or a click on the Dock icon (macOS sends all three to
  the closing process, starting no other) or another process's hand-over. All go through `DesktopExit`, so a new way in
  does too. The settling is never cut short for it; only then is the quit answered with `cancelQuit`, the window shown,
  and what was asked for opened, in order.
- A file or a link is held from the moment an exit is asked for, its save and its questions included, and opened whatever
  is answered, since the exit would drop it unseen. A click on the Dock icon counts only once the window is gone: before,
  it looks for the question.
- **On macOS the process ends from the main thread** (`endProcess`), never with `performQuit` or `exitApplication`, and no
  thread of ours is left in native code (a blocking `accept`): the virtual machine waits 300 ms for one, during which
  macOS hands files and links to a process that can no longer open them, and they are lost.
- **That cancels a logout too**: the JDK's quit event does not say who asked, and reading macOS's reason takes native code
  within the request itself. The last thing the user did wins; a logout nobody interrupts waits and goes on.

## Window

- Size and minimum are capped to the screen (`windowOpeningOf`, `setMinimumSizeWithinScreen`), since a window below its
  minimum is grown past the screen edge.
- The window opens where it was left (`WindowPlaceStore`), maximized too, but never in full screen, and always whole on a
  screen there is now. The place is this device's: no preference, never synced or exported. The screen tour neither reads
  nor writes it.
- On macOS a window opening maximized is zoomed before it is shown (`ZoomBeforeShownEffect`): the JDK would show it at its own
  bounds and animate it to the screen's during the app's first composition, the launch screen's mark off center.
- macOS and Windows: content is laid out under the title bar via the JBR custom title bar (`jbr-api`, interfaces kept
  by name). JBR treats the strip as title bar only where nothing listens to the mouse, so a toolkit-wide listener marks
  events over it `forceHitTest(false)` (not in full screen). Not apple.awt.fullWindowContent: it lets the double
  click through. Linux and a non-JBR runtime keep the system title bar.
- The strip is a top system bar inset (`TitleBarInsets`); none in full screen, which macOS reports through
  `com.apple.eawt.FullScreenUtilities` (`WindowState.placement` only updates on a resize). Set in `SwingWindow`'s
  `init`: the JDK doesn't relayout a shown window. Window buttons follow the app's theme, or they are near invisible.
- **The JetBrains Runtime is required** and must be installed locally (foojay has no JBR 21): without it a JDK 21
  builds with a warning, but every release task fails.
- A song's fullscreen mode fills the screen with this same window (`WindowFullscreen`), which holds the view model and the
  input's listeners, never by AWT's exclusive full screen, which throws as it is left on a screen unplugged. On Linux the
  window manager is asked (`X11WindowFullscreen`). On Windows the helper takes the window's frame off
  (`WindowsWindowFullscreen`), since bounds alone, however large, leave the taskbar in front; never always on top, which
  covers other programs. `WindowState` knows nothing of either: whatever reads the window's place or placement asks too.
- Compose maps only minimizing to the lifecycle (ON_STOP / ON_START), so a machine slept with the window open tells the
  app nothing: `WakeReturn` asks for the return run (which restarts the dead change feed) when the window regains the
  focus after a sleep (the wall clock ahead of the monotonic one) or after five minutes unfocused.
- Area uncovered by a fast resize is painted with the theme background (`setUndrawnAreaColor`), on Windows on every
  component (Swing repaints with its panel gray otherwise).

## Opening files and links

- Windows/Linux pass the file in `args`; macOS sends an Apple event to `Desktop.setOpenFileHandler`, registered after
  the single-instance check, before Koin, and never removed (the JDK drops events finding it removed).
- `campfire://s/` links arrive the same ways (macOS: `Desktop.setOpenURIHandler`). Only a `campfire:`/`https:` scheme
  marks a link, since a bare payload looks like `2.cho`; the hand-over makes only paths absolute. Try it:
  `run --args="campfire://s/<payload>"`.
- The app's own links open as on Android and iOS, but `campfire://paste` is ignored, since any web page could send it.
  `--campfire-screen-tour` is taken out before the single-instance hand-over, so it never reaches another instance as a
  file or a link.
- Sync authorization: the browser tab can't be closed by script, so the window comes forward once the sync state
  leaves `Connecting` (the rest: `data/source/remote/implementation/CLAUDE.md`).

## Single instance (`SingleInstance.kt`, `java.base` only)

- `instance.lock` via `tryLock()`; the holder listens on loopback and writes port and token to the owner-only
  `instance.endpoint`; a newcomer hands over its args and exits. On Windows the window comes forward by toggling
  `isAlwaysOnTop` (`toFront()` only flashes the taskbar). Fails open.
- Lock held and no endpoint file means the holder is ending, or closing without having been able to listen: wait up to
  70 s, the 30 + 10 + 15 + 2 s of `settleSynchronizationBeforeExit` (`MAX_EXIT_SETTLE_DURATION`) and a margin. An endpoint
  that doesn't answer: give up after ~5 s.
- A closing instance goes on listening, since a hand-over keeps it open, until it has decided to end: from then on it
  acknowledges nothing, so a file it won't open is kept by the newcomer, which waits for the lock.

## Input

- **Trackpad pinch (macOS)** reaches only a `com.apple.eawt.event` listener on a Swing component
  (`TouchpadMagnification.kt`, reflection plus `--add-exports` on macOS hosts). Windows turns a pinch into Ctrl + wheel.
- **Touchscreen (`TouchScreen.kt`)**: JBR on Windows/X11 turns a finger into wheel events of its own scroll types plus
  a click for a tap. A pushed `EventQueue` converts them into `PointerType.Touch` events for the window's `ComposeScene`
  (by position, never delta, since a move may be split per axis) and drops a tap's synthetic events. Primary finger
  only. The scene is found by reflection, once, and trusted only if its size equals the content pane's. One queue for
  all windows, never popped (`EventQueue.pop` removes the topmost, whoever pushed it). **Re-check after every Compose
  update** (on a Mac, by posting `MouseWheelEvent`s of those scroll types).

## Log and data directory

- The process log is installed after the single-instance check, so a hand-over process never rotates the owner's log.
  A later `Renderer info` (a Direct3D fallback) wins over the first. It names song files.
- Data: `~/Library/Application Support/Campfire` (macOS), `%APPDATA%\Campfire` (Windows; the package's `LocalState` for
  the Store build), `$XDG_DATA_HOME/campfire` or `~/.local/share/campfire` (Linux). In the Mac App Store sandbox the
  JDK takes `user.home` from the container, so nothing in the code changes; `network.server` covers the two loopback
  sockets.
- **A `run` is a debug build** (`-Dcampfire.debug=true`, set by the `run` task alone): its data is the sibling
  `Campfire Debug`, with its own guard and log, so it runs beside an installed build. `runRelease` and
  `runDistributable` share the installed build's folder and guard, so with the installed app open they hand over to it
  and exit.

## Packaging

- `campfire.versionName` must be `MAJOR[.MINOR][.PATCH]` (jpackage).
- `modules(...)` = `suggestRuntimeModules` output plus `jdk.localedata` (reached via `ServiceLoader`; without it every
  language name is English) and `jdk.accessibility` (Windows screen readers). A missing module only shows in an
  installed build — rerun `suggestRuntimeModules` after adding a JVM dependency.
- After every jlink, `-Xshare:dump` restores the JDK's CDS archive.
- `-XX:-DontCompileHugeMethods`: a composable is one method, and HotSpot otherwise never compiles one past 8,000 bytes
  of bytecode.
- Windows/Linux: `recordClassDataArchive` trains `campfire.jsa` by starting the release image once; the training run
  exits itself, since a killed JVM writes no archive. Linux needs a display (`xvfb-run` in CI).
- Windows: ANGLE's DLLs are copied into `$APPDIR` from `angleRuntime` (its `skiko` version must equal Compose's), not
  the classpath, where ProGuard would join them into the jar. `SKIKO_RENDER_API=DIRECT3D` is the user's escape hatch.
- The app resources' `common/` folder holds the native libraries for the host (`collectNativeLibraries`), so each is
  inside the image and signed with the bundle on macOS:
  - QuickJS's, loaded through `com.dokar.quickjs.library.path` (set in `main`, which gets the file's name from the
    build as `campfire.quickJsLibraryName`), and the release jar's `jni/` is
    stripped: otherwise the loader unpacks it into the temporary folder on every launch (left behind on Windows,
    outside the signed bundle on the Mac App Store).
  - The web view helper, compiled for the host. Without the toolchain it is left out with a warning and that build
    cannot read pages, nor on Windows fill the screen with a song (`WindowsHelper`, its functions in the same library);
    with `CI` set (every workflow) that fails the build instead.
  - The MIDI helper, likewise, compiled by `:libs:midi:implementation`, whose tests need it too. None on Linux.

### ProGuard (`proguard-rules.pro`)

- Type specialization/generalization optimizations are off: they drop a needed `checkcast` (`VerifyError` in
  `NavDisplay`).
- Keeps `SingleInstance.kt`'s write-only `heldLock`, or GC releases the lock. Carries Coil's keep rules (ProGuard
  doesn't read them from the jar).
- Obfuscation stays off: `TouchScreen.kt` finds the scene by its `androidx.compose.` class names.
- Output is one jar (Windows Defender rescans per file). The merge keeps the first of duplicate resources, so no two
  dependencies may ship the same `META-INF/services` file.
- `verifyReleaseBytecode` links every class in the JetBrains Runtime. A class refused with a `VerifyError` gets its
  stack maps computed again by ASM (ProGuard's dead code passes leave wrong ones that no keep rule prevents; the build
  log names each) and is checked again; what is still refused fails the build.
  Fix that with a rule here, never by dropping the check or the optimizer. That JDK has every module, so a class
  needing one the image leaves out still passes.
- **Start a release build before shipping it** (`runRelease`): what ProGuard breaks for reflection only shows then, in
  the screen that reaches it. CI's start check opens every screen Android's does, by app link.

### macOS

- Asking for a `.pkg` is what turns on Mac App Store packaging (sandbox entitlements, provisioning profiles).
- `NSMicrophoneUsageDescription` (`macos/microphone.plist`) is required: without it macOS kills the process at the
  first mic read.
- Signed when `campfire.mac.signingIdentity` is set, as `Name (TEAMID)`; ad hoc otherwise. A hand-built `.dmg` stays ad
  hoc: a real signature enforces the hardened runtime, and only the store build has the JVM's entitlements.
- The store build's runtime must have no `bin` folder; provisioning profiles lose their quarantine xattrs (ITMS-91109).
- Document types are raw plist (`macos/document-types.plist`): the DSL's `fileAssociation` writes OS type `****`
  (claims every file) and has no rank. `.cho` is `Default`, the rest `Alternate`; PNG and JPEG are an `Alternate`
  `Viewer` (a photo opened alone is a new song), never the default. `macos/export-compliance.plist` and
  the iOS `Info.plist` both say `ITSAppUsesNonExemptEncryption` `false` — change both if encryption is added.
- `macos/url-types.plist` claims the `campfire` scheme, in bundles only (not `run`); on Windows only the `.msix` does
  (`windows.protocol`).

### Windows

- `.msi`: per user, fixed `upgradeUuid`. **Never change either**: both put a second Campfire next to existing installs.
- File associations: only `.cho`, `.chopro`, `.chordpro` (an MSI can only claim an extension outright); the Store
  package claims the same. Never zip, `.txt`, or pictures (an MSI could only take them from the user's photo viewer).
  Keep in step with `LibraryFiles.SONG_EXTENSIONS`.
- **MSIX** (`packageReleaseMsix`): identity from `campfire.windows.*` (Partner Center's, verbatim). Unsigned: Partner
  Center signs. It declares every language of the app, and Partner Center wants a listing for each.
- MSIX AppData writes are virtualized and the Store refuses `unvirtualizedResources`, so the task adds
  `-Dcampfire.packageFamilyName` to `Campfire.cfg`, and `desktopDataDirectory()` (`:data:model`, which the storage and
  the app share) then uses `%LOCALAPPDATA%\Packages\<family>\LocalState`.

### Linux

- `rewriteDebDesktopEntry` adds `StartupWMClass`, which **must equal** `setLinuxWindowClassName`'s value: launchers
  match windows by `WM_CLASS`. It also claims `x-scheme-handler/campfire`; `postinst` runs `update-desktop-database`,
  else the scheme waits for the next login. `postinst` and `prerm` call `xdg-desktop-menu` only where it exists: a
  distrobox container can lack it with xdg-utils counted as installed. The control file gains `Recommends:` WebKitGTK
  (4.1, else 4.0), which only reading pages from links needs.
- No file associations (they are keyed by MIME type, which would claim every text file).
- **AppImage**: the static type-2 runtime (no `libfuse2` needed), credited for `AppBuild.LINUX`. Its link scheme and
  menu entry exist only once an integration tool copies its desktop entry out.
- Only on Linux does the running window icon follow the theme color: Windows' Store taskbar uses the package logos,
  and a `Taskbar` Dock image misses macOS's tinted/dark styles.
