<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :app:android

## `CampfireMainActivity`

- A single `ComponentActivity`, no AppCompat or Material Components. Links open in Custom Tabs, except
  `play.google.com`, handed to the Play Store app by package.
- Files from `ACTION_VIEW` and `ACTION_SEND`/`ACTION_SEND_MULTIPLE` are read off the main thread into a top level
  `Channel` (`AndroidFileImport.kt`) owned by the process, so a recreation mid-read loses nothing. An unreadable file is
  passed on as one that could not be read.
- **An intent is handled once**: a recreated activity (`savedInstanceState != null`) or one from Recents
  (`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`) skips it. `singleTask`, so a second file arrives at `onNewIntent`.
- **`android:configChanges` handles most changes in place, but not locale and `uiMode`**: the System language option
  reads the JVM default locale (not composition state), and the window background and splash colors come from
  `values-night`, which only a new window reads.
- `adjustResize` is required: unspecified means adjustPan for a Compose window, stacking on the app's own IME padding.
- **Meta + /** lists the app's shortcuts under the system's from `onProvideKeyboardShortcuts`, answered with what the
  composition last handed over (`onKeyboardShortcutsChanged`), since the strings are the composition's language.
- `handle` tells the sign-in redirect (`campfire://oauth`, `campfire-debug://oauth` in debug: `syncRedirectScheme` in
  `build.gradle.kts`) from a file before `setContent`, so a redirect that started a killed process is waiting for the
  view model (the rest of sign-in: `data/source/remote/implementation/CLAUDE.md`).
- Google Drive signs in through Play services, not a redirect, the consent's launcher registered so a rotation keeps
  the result. Killed during the consent, nothing is restored. Without Play services the device offers no Google Drive.

- **The screen tour** replaces the start only when the system property `debug.campfire.screen_tour` is `true`, which
  only the shell sets.

## Manifest intent filters

- **The activity declares no intent filter of its own**: since Android 15 an explicit intent from another app (Android
  Studio's shell included) must match one of the target's filters, and Studio's carries MAIN/LAUNCHER; a component with
  no filters is exempt. The open, share, link, and sign-in filters are on `.CampfireIntentActivity`, an always-enabled
  alias that is no launcher entry and not managed by `AppIconSwitcher`.
- **Open with**: `content://` only (no storage permission, so `file://` couldn't be read). The ChordPro extensions
  with a wildcard MIME type, since a `content://` URI has no extension to the resolver without a declared type. Keep in
  step with `LibraryFiles.SONG_EXTENSIONS`, plus `.abc`, `.musicxml`, and `.mxl` (offered, never claimed as the
  default: Campfire is no editor of them). No `application/zip` Open with filter.
  - API 31+: `pathSuffix`, lower and upper case.
  - Older: `pathPattern`, whose `.*` never backtracks, so one pattern per number of dots in the path, up to four; lower
    case only. `pathAdvancedPattern` doesn't backtrack either.
  - A second filter takes `text/plain`, `text/vnd.abc`, MusicXML's two types, `application/octet-stream`, and the unregistered
    ChordPro types (`application/x-chordpro`, `text/x-chordpro`, `text/chordpro`, `application/chordpro`) without a path, for URIs with
    no file name (Downloads' `msf:` ids, attachments); unrelated files offered this way are reported as skipped. Share
    takes the same ChordPro types: SongbookPro shares a single `.cho` under a type of its own.
- **Pictures**: PNG, JPEG, GIF, WebP, HEIC, HEIF, and AVIF in their own Open with filter and in Share (a photo alone
  is a new song, shrunk or converted as one added in the editor is);
  Android makes no app a type's default unless the user picks it. A name without a picture's extension gets the one its
  MIME type says (`pictureFileName`), since the import knows a lone picture by its name.
- **Photo picker backport**: a disabled `ModuleDependencies` service asks Play services for its photo picker on Android
  9 and 10, which have none (`ui/platform/CLAUDE.md`).
- **Share**: a stream wins over text in the same intent (the text is a caption). A text that is a page's address (a
  browser's Share, a site's call to action) is read by the app itself in an offscreen `WebView` (`ui/state/importing`).
- **Shared links**: an `autoVerify` App Link for `https://campfire-songbook.com/s/` (never `/app/`, the web app) and
  `campfire://s/`. `openedAddress` (`OpenedAddressTest`, run by CI's compile job as `:app:android:testDebugUnitTest`) checks the OAuth redirect first; a link `ShareLinks.parse` reads goes to
  `shareLinksToImport`, one it doesn't only brings the app forward (never the file import). The `.debug` package is not
  in the website's `assetlinks.json` (the debug key is public), so it is given links with
  `adb shell am start -a android.intent.action.VIEW -d '<link>'`.

## Launcher shortcuts (`shortcuts/`)

- Each shortcut is an `ACTION_VIEW` of its `campfire://` link aimed at `.CampfireIntentActivity`, whose scheme-only
  filter (not BROWSABLE) it must match; no flags, so the running task is kept.
- A pinned shortcut no longer offered is disabled with `app_shortcut_withdrawn`, enabled again once offered.
- A dynamic shortcut belongs to the launcher entry that was the main one when it was published, and the system drops it
  with that entry, so `AppIconSwitcher` has the last list published again after a switch that changed an entry.

## Home screen widgets (`widget/`)

- Glance, over the snapshot the composition hands over (`ui/widget/CLAUDE.md`), skipped when unchanged; covers are made
  only while a widget is placed. The widgets read only those files (never Koin or the library) and call the common
  decisions.
- **The file is read once per process, on IO** (`WidgetSnapshotFile.load` in `provideGlance`, then kept current by its
  `write`): Glance composes on the main thread, once per responsive size. Only the covers of the songs a widget lists are
  decoded (on IO, `RGB_565`), into a 2 MB `LruCache` shared by every size and widget: a widget's views carry their
  bitmaps, the same one once, within Android's limit on a widget's bitmap memory. They are decoded before it is
  composed, since a drawing at once has no second frame to bring them.
- **A refresh moves `REFRESHED_AT` in each widget's Glance state before `update`**: a composition still alive is only
  recomposed by an update, and not at all for a state that did not change, so `rememberWidgetSnapshot` reads it, and
  the day is read again.
- **Every refresh and every update the system asks for also draws at once** (`WidgetDrawing.kt`: Glance's `compose`,
  then `updateAppWidget`): Glance's session is a WorkManager job, held back for half a minute in the background, and
  the launcher icon's switch puts every widget back to its loading layout (a package change) as the app leaves. Not up
  to Android 12 (API 31), where a list's rows go through Glance's own service, and a second composition's rows leave
  the launcher holding stale ones for good.
- A song row spans the widget edge to edge so its touch feedback does: `widgetBackground` pads only above and below.
- The songs are a `LazyColumn`: a plain container draws only its first ten children. A setlist lists its first 50, then a
  row opening the setlist: the rows reach the launcher in one binder transaction, which 200 of them overflow.
- **Widget state is written and widgets are redrawn only through `tryDrawing`**: on a device with no free space both throw,
  which in a scope of its own ends the process. WorkManager starts with the first drawing, never at launch, for the same
  reason (`CampfireAndroidApplication`).
- Random picks: Shuffle's constructor is kept by `proguard-rules.pro`, since Glance makes it by reflection. The draw is
  redrawn once 55 minutes old (the hourly alarm repeats from itself, not from the draw).
- **The setup screens** have their own task affinity, out of Recents, so they never raise the app; only their Done
  writes the widget's state.
- **An app update leaves every placed widget in its loading layout**, and the snapshot it then writes is usually the
  file as it was, so both receivers hear `MY_PACKAGE_REPLACED` and redraw (`refreshAllAsync`).
- **Add to home screen**: the launcher's popup places the widget without the configuration screen, so the pinned
  receiver's callback (mutable, given the new widget's id) sets its setlist.
- Setlist: the date's broadcast isn't exempt from the background limits everywhere; the hourly update covers it.
- A launcher lays a widget out in the system's direction, so one in an app language written the other way is mirrored
  by hand (`isMirrored`: lines aligned to their end, the header's button first).
- Every tap is an app link aimed at the enabled launcher entry (`WidgetLaunchEntry`), whose icon (the theme's) the
  splash draws, not `.CampfireIntentActivity`'s; the PendingIntent is the app's own, so no filter has to match, and a
  switch of the icon redraws the widgets, since a tap aimed at a disabled entry opens nothing. Text is the system font
  (a launcher can't load Inter); a fixed theme half spares a launcher below 12 the half it resolved at drawing time.
  Gallery texts are `res/values*/strings.xml` in every app language (`values-iw` for Hebrew).

## Permissions

`RECORD_AUDIO` is asked only by a tap that opens a tuner; `android.hardware.microphone` is not required, so Play still
offers the app without one. BIND_GET_INSTALL_REFERRER_SERVICE comes from Play's Install Referrer library: IPC to the
Play Store app only, read on a first launch (`presentation/foundation/src/androidMain/CLAUDE.md`).

## `sync/CampfireSyncService`

- A foreground service with a Stop action that **does no syncing** — the run lives in `SyncRepository`; it only keeps
  the process alive. Strings arrive in the intent, so the notification follows the in-app language.
- **Runs only while the app is not in front**: otherwise every edit's run would flash a notification.
  `SyncServiceStarter` starts it in `onPause` (not on rotation), or at once for a run handed over after that, and stops
  it in `onResume`.
- Notification updates at most twice a second (`BackgroundNotificationScheduler`); Android sheds more than five a
  second.
- It watches `GetSyncStateUseCase` itself and stops when no run is going (the activity may be gone), after a 2 s grace
  so a chained run, typically started in the background where the service couldn't be restarted, keeps it.
- **Only ever stops itself after `startForeground`**, or the system treats the missing foreground call as a crash.
  `onTimeout` (Android 15's six-hour data sync budget) stops the run (the system's stop, which the return to the front
  takes up again) and the service.

## `importing/CampfireImportService`

- The sync service's twin for an import that receives, downloads, unpacks, or writes (`ImportWork`), with a notification
  of its own (id 3) beside sync's; a `dataSync` service too, sharing Android 15's six hours a day. It imports nothing.
- Started and stopped as sync's is; posted at most once a second and only when what it shows changes (a re-post can
  swallow a tap on Cancel).
- **Cancel only before the write** (`ImportWorkState.isCancellable`); it calls `ImportWork.cancel` and lets the work's
  end stop the service, so the staging is deleted under it. `onTimeout` calls `ImportWork.interrupt` (the import screen
  then says why, with Try again) and stops at once.
- The URI is never passed to it: the activity's copy job opens the stream, which keeps reading after the grant ends
  while the process lives.
- The Play Console's `dataSync` declaration names the import as a use beside sync.

## `metronome/CampfireMetronomeService`

- `mediaPlayback` foreground service: a framework `MediaSession` (no Media3; minSdk 28) and a `MediaStyle`
  notification on its own low-importance channel (needs no notification permission). Plays nothing: the `Metronome`
  singleton's audio output owns focus and the noisy receiver. Its controls are `:libs:metronome:api`'s
  `playFromSession`, `pauseFromSession`, and `stopFromSession`, as every platform's are.
- Shows `mediaSessionStateOf` the engine's `playback` and the backing's `pauseState` (`:libs:metronome:api`), starting
  in `onStartCommand` once in the foreground (same `startForeground`-first rule), never on a timer: a pause a song's
  backing holds shows as paused, with Play and Stop (a swipe, where the system takes one, ends only the session); a start is playing, in the foreground, from the press, however long its loop
  takes and whatever it stops first (`STARTING`); a stop the backing has yet to turn into a pause or not (`KEPT`) keeps what is shown.
- **Started from the press**, in the app's front: the composition hands words over from a song's backing pressed (a
  pause held too), not only once the engine plays, again on every change of the session's state (a resume reads as its
  pause) and on every return to the front, so the service never has to reach the foreground from the background but for
  a resume, a press the system allows. Audible playback never goes without it: a foreground the
  system refuses pauses what plays instead.
- **A pause stays in the foreground for ten minutes** (`PAUSED_FOREGROUND`, as Media3's services do): out of it Android
  stops the service about a minute after the app leaves the front (app idle), which a break between songs outlasts, and
  without notification permission a media notification posted there is dropped. After it the service is let go of, so
  `onDestroy` takes the notification down; the app's own Resume stays, and the card comes back with the return to the
  front. Play
  from the background is allowed as a media button or a notification action (tested on API 28 and 35).
- Android 9 to 12 draw a media notification's own actions, by their icons alone; later ones the session's, but not its
  standard Stop, so that is a custom action too. Pause is among the notification's only where a song's backing keeps its
  place: for a plain click or the Backing screen's loop it would be a Stop by another name.
- Swiping the app away stops the engine and the service in `onTaskRemoved`, which is why `stopWithTask` is false (the
  callback would never come).
- The Play Console needs the `mediaPlayback` type declared.

## Launcher icon (`AppIconSwitcher`)

- The activity isn't a launcher entry; `activity-alias`es are, one per theme color, plus System (`values-v31`). Exactly
  one is enabled.
- **The first switch waits for `onStop`** (not for a screen locked over a playing click, nor for Dropbox's consent page,
  which opens in the browser's own task: closing the task then sends the redirect to a fresh start on its first screen).
- `.CampfireActivity` keeps the activity's former name (home screens and restored layouts point at it by name). It is
  the only alias enabled in the manifest, disabled explicitly at the first switch, never re-enabled; every other alias
  only moves between enabled and its manifest default of disabled. **Load bearing**: Android closes tasks of a
  component explicitly disabled but not of one set back to its disabled default, so the user's place is lost only at
  the first switch.
- A switch refused by device policy is logged, not recorded, and retried at the next change or stop.
- Android Studio's "Default Activity" is `.CampfireActivity`, disabled after a switch, so use "Android"
  (`.run/Android.run.xml`). From the command line, `adb shell monkey -p com.pandulapeter.campfire.debug -c
  android.intent.category.LAUNCHER 1`.
- The debug build's logo replaces the release one under the same resource names in `src/debug/res`.

## Backup

`data_extraction_rules.xml` (API 31+) and `full_backup_content.xml` (API 28–30) **must say the same thing**: an
allow-list of `library/songs/`, `library/setlists/`, `library/styles/`, `library/notes/`, and `preferences/preferences.json`.
No `<exclude>`s (lint rejects one outside an included path), so the widgets' `widget/` (the snapshot and its covers) stays
out by not being listed.
The 25 MB quota is all or nothing, which is why the pictures (`library/files/`, `library/note-pictures/`) stay out: a restored library
shows their placeholders until sync or an import brings them back.

## Build and resources

- **A crash in a user's log**: strip the log's time stamps, then `$ANDROID_HOME/cmdline-tools/latest/bin/retrace
  mapping.txt log.txt`, and `llvm-addr2line -Cfe libquickjs.so <address>` for a frame of ours in native code, both files
  from that version's `android-symbols-…` artifact (`publish-android.yml`, 90 days).
- The release packages the committed `src/main/generated/baselineProfiles` and never generates them
  (`automaticGenerationDuringBuild = false`); `profileinstaller` installs the profile for non-Play installs.
  `generateBaselineProfile` marks every method rule hot (`H`), which is all ART compiles ahead of time: the recording
  leaves most of the app's own code startup-only (`SP`), which runs interpreted, the first frame of each screen slower.
- The theme is the platform's `Theme.Material` with the window background pinned to Material 3's
  (`campfire_window_background`), painting the starting window, splash, and pre-preferences frame. A splash icon
  background color is named only so Android 12+ draws the whole adaptive icon. `icon_preferred` (Android 13+) gives a
  start that is not the launcher's (a widget's tap) the icon too, which ActivityOptions cannot: the launcher's own
  options for a widget's tap replace the app's.
