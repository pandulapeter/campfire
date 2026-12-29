<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/platform

The `expect` declarations and the interfaces the platform shells provide.

## Platform facts

- `rememberDatePickerState` uses the system locale, so the setlist date dialog builds its own `DatePickerState` on
  `calendarLocale`, saves the unconfirmed day itself (the state is not saveable), and draws its own title and headline.
  Typed entry is off: its strings are Material's, in the system language.
- `isDesktopPlatform`: a long press on a song row opens nothing; also decides the interface scale.
- `canAskForDonations` is false on Apple platforms: guideline 3.1.1 allows only in-app purchase.
- The desktop actuals of these and `dynamicColorSchemePair` read `PlatformImpersonation` on every access:
  `tools/screenshots` sets it to draw other platforms; the desktop app never does.
- `requestLibraryPersistence()` is asked once, when the view model is created, never by the settings screen (its row
  popped in mid transition). On the web it is `navigator.storage.persist()`; some browsers prompt the user.

## Re-encoding a picture (`reencodePicture`)

What `ui/pictures`' `PictureFitter` shrinks or converts with; the contract and each platform's decoder are in the
KDocs. The 25 MP cap (`ImageInfo.MAX_PIXELS`) exists because Skia decodes whole. Android: `ImageDecoder`'s header size
and target share one space, and a bitmap that comes out turned has the attempts' sides swapped. Desktop: what ImageIO
reads as plain CMYK (a CMYK or YCCK JPEG, washed out where Adobe-inverted) goes to Skia too; HEIC fails
(`PictureReencoderTest`). Web: outside the Wasm heap; HEIC only in Safari.

## Background work

- The notifiers' strings are resolved in the composition (in-app language) and handed over once per run or when the
  words change; the shells keep the count moving themselves.
- The media controls' picture is chosen once, for every platform (`ui/metronome`'s `MediaArtwork.kt`): the cover only
  where the device has a copy, never a download for them, else Campfire's logo in the theme color. The System color's is
  drawn by Android's shell (12 and later), as no file can hold a wallpaper's color; a new one reaches it once the app is
  in front.
- The run started by leaving the app (`AppExitController.onAppPaused`) is handed over from the ON_PAUSE callback itself,
  not through state: turning the screen off pauses and stops with no frame between, and shells can only be told while in
  front.
- `BackgroundNotificationScheduler` (both phone shells, sync and import): the keep-alive is released only after a 2 s
  grace with no run, so a chained run (a download's unpacking) can start in it.
- `ImportKeepAlive` (iOS): only a continued task's expiry interrupts the import; background time running out lets the
  app be suspended, import paused.
- `BeatHaptics.kt`: web vibration only where `navigator.vibrate` can vibrate; on Android felt while composed, not only
  resumed. Every heard click is felt, at three strengths (`BeatTap`).

## Files, text, and the clipboard

- `ShareInboxManifest` is the iOS share extension's `share.json` (`app/ios`): keep it in step with the extension's
  Swift. A newer `version` is left in the inbox. A Safari page's `marks` reach the import as `SharedTextPayload.marks`,
  decoded as `PageSnapshot` decodes the app's own page read's.
- `saveFile` returns false for a dismissed dialog and throws for a failed write.
- `shareText` exists only where `canShare`. `canShareFile` asks per kind of file, since a browser shares only its own
  list (Chrome: PDF, PNG, `.txt`; no zip or `.cho`); the web downloads a share the browser refuses (a press more than a
  few seconds old, as after a long PDF), a closed sheet excepted.
- A `CreateDocument` that cannot be filled is deleted (it is created empty). Unreadable handed-over documents are passed
  on empty so the import reports them as skipped.
- **Photos**: Android's photo picker is offered only where it is the system's own or Play services' backport (elsewhere
  the contract would fall back to the documents UI, which Files is already). Neither platform's asks a permission. HEIC
  is offered on the web only where the browser decodes it.
- Android pictures picked for a view model that is gone never become an import (a new song nobody asked for):
  `presentation/shell/src/androidMain/CLAUDE.md`.
- **Every picker must answer on every way its screen can go away** (an iOS sheet swiped off included):
  `ExportController.launchFileTransfer` runs one transfer at a time and ignores others, so one that never answers blocks
  import and export for good.
- The clipboard is read only on a tap, never to decide whether to show the entry (the web's read prompts). A refusal is
  `ClipboardText.Refused`, saying what to do instead: the web's points at Ctrl / Cmd + V, whose `paste` event needs no
  permission; iOS's says Campfire was not allowed to paste (a text copied from a web page, refused). Only Android 13+
  confirms a copy itself (`isCopyConfirmedBySystem`). iOS alone can say a web address seems to be there without reading
  it (`ClipboardLinkReader.kt`), the one question asked without a tap (the first run's link offer).
- **Arriving archives** are copied into the staging folder by a job started at once on the `ApplicationScope`, so a
  grant or a `File` is used while valid. The platform's `close` lets go of its stream also on a discard before the copy
  stops, so a blocked read ends. A copy shorter than the size given is unreadable. Picture and attachment pickers read
  whole, never staging.
- **Attachments** are read within 50 MB (decimal, as the messages and file managers count) rather than the import's
  budget.
- **Opening a file**: a song's attachment is copied into `exports/` under its shown name first, so the opening app shows
  that name and never writes into the library; numbered where a copy of that name is there, since the app it went to
  may still have it open. On Android Campfire's own import alias is left out of the apps offered. The Mac App Store
  sandbox allows `Desktop.open`, since Launch Services hands the opening app a sandbox extension.
- `CompactKeyboardEffect` (Android only): while typing in a short window, hides the status bar of the window it is in
  (the dialog's own or the activity's). A landscape keyboard leaves the smallest phone ~150dp, a third of which the status
  bar would take. A window's bars are hidden through `hideSystemBars` alone, or one effect's end shows another's.

## The process log (`ProcessLog.kt`)

- Every shell calls `installProcessLog` before anything else of the app's; the writer rotates at line starts, keeping
  the current file and the one before. Diagnostics stay plain `println`s.
- Actions are recorded where they take effect, never per button; changed setting names, values never. **Kinds, counts,
  and names; never typed text or a song's content.** Screen and dialog class names are kept through R8 for this.
- Android and desktop: `System.out` / `System.err` mirrored into `campfire.log` (`noBackupFilesDir` on Android), flushed
  per finished line, so the lines before an uncaught exception are in the file; the previous uncaught exception handler
  still runs.
- iOS: stdout and stderr dup'ed onto a **non-blocking** pipe read by its own thread (a stalled reader drops output,
  never blocks a `println`), into the caches directory (never backed up); an uncaught exception is written by the thread
  it ends. A process ending by itself (the screen tour) calls `endProcessLog` first, or its last lines die in the pipe.
  Not installed by the share extension.
- Web: into `localStorage` (the 256 KB bound fits its few MB of UTF-16). Tabs share it; the last to store wins.
- **Sent only after the dialog whose text is the privacy warning**; a `mailto:` carries no attachment on desktop or the
  web, so there it is shared or saved and the address named. The JVM's `withoutUserName` replaces the home directory with `~` and the login name
  in other paths. Song names stay: they make a report readable, and a hash of a known song's name is no secret.
- **Crashes**: an uncaught exception leaves `campfire.crash` beside the log (JVM, iOS); the next launch asks once
  (`FirstRunController.offerCrashReport`, waiting like What's new), and either answer forgets it. Never on the web,
  whose uncaught errors are mostly not the app's and do not end it. One seen while the editor is open on a reopened draft
  leaves `campfire.editor-error` too (`ProcessErrorWatch`; on the web a `localStorage` key, an extension's error counted
  for the app's, which only makes the next start ask).
- **The system's own records** (`exits`) of ends that were no exception are read on the device at a start and written
  into the log, never sent: Android's exit reasons, iOS's MetricKit, the desktop JVM's fatal error file. Only an end in
  front of the user (a crash, a freeze, a kill for memory; iOS does not say where the app was) is offered as
  `campfire.crash` is, never a hang it survived; an exception's own record never asks again, and nothing asks but over a
  main screen, never over a song or its editor: what iOS tells of later in a run waits for the next start. What a record
  holds of the system's log, the environment, or the user's region is left out. iOS says nothing of a kill for memory.
  Reading them never ends a start, errors included: what is new is noted before it is read.
