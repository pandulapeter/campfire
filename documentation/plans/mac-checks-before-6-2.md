<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the checks only the Mac can run before the release after 6.1.0

**Status:** for an agent on the owner's Mac, on the morning of 2026-12-20, a few hours before the owner submits the
release. The 86th review (2026-12-19, on a Windows laptop) fixed about 70 findings and carried out its plans on
`main` (a tab's `H` row, a tab's rhythm row, the 1,500-line notice, the backing's pause on interruptions, the
metronome switch, the pinned titles, the typing cost in part, and the smaller ones named below by their commits). That laptop could not build or run anything Apple, had no sync accounts, and had no import corpus. This file holds everything you need. The owner asked for this file (2026-12-19), and live sync in
particular. Sync was not restructured (the first sync's listing and the full device are roadmap plans:
`first-sync-listing.md`, `sync-device-full.md`), but the release ships all of it.

## Before you start

- Read the root `CLAUDE.md` and `.claude/working-style.md`. Load `platform-verification` before you run anything
  (its `sync.md`, `ios.md`, `web.md`, `android.md`, and `desktop.md` hold the recipes this file names, not copies);
  load `code-style` before any edit and `commit-messages` before any commit.
- **Your job is testing.** Fix only what is plainly small, one commit each, as the working style and `commit-messages`
  say (worktree, fast-forward onto local `main`). Do not push unless the owner's prompt to you says so. Anything
  larger goes in the report with its evidence.
- **What you do not have**: the review's notes and measurements.
  The hashes below were checked against `main`. If one is not found, find the commit by its message: `git log --oneline 6.1.0..origin/main -i --grep '<words>'`.
- **Accounts**: use the two Google accounts and the one Dropbox account the owner set up on this Mac for testing
  (their message of 2026-12-19), with folders you seed yourself. `sync.md` forbids the owner's own library and
  accounts. Never open or launch the installed Campfire's data (`~/Library/Application Support/Campfire`): every
  desktop instance gets its own `-Duser.home`. Read the account on each consent page before pressing Allow. Never type
  a password: a consent that needs one (the iOS simulator's, per `sync.md`) waits for the owner. Do the rest first.
- **Stop the release**: a song lost anywhere, a duplicate of a song under another spelling, a run that reports success
  having skipped files, a crash, or data loss in an import. If you see one, tell the owner at once in your reply, not
  at the end, and put it first in the report.
- Never `gh release create/publish`, dispatch a workflow, or upload to App Store Connect. `./gradlew
  :app:android:assembleRelease` publishes nothing and the owner allowed it for this review. If the permission check
  stops it, say so and go on.

## 1. The baseline: CI, the Apple builds, and the tests Windows skipped

1. `git checkout main && git pull`, then `gh run list --branch main --limit 5`. The head commit's `Tests` run must be
   green. If it is red, `gh run view <id> --log-failed`: fix a small cause, otherwise report it. A flaky test is fixed
   at its cause, never rerun until green.
2. `./gradlew :app:ios:linkDebugFrameworkIosSimulatorArm64`, then `./gradlew iosSimulatorArm64Test --continue`.
   Nothing of iOS was compiled during the night. The plans changed common signatures only, and their `iosMain`
   implementors were updated by reading. A compile error in `iosMain` is that kind of miss: fix it at the named file.
3. The app itself: build with the `xcodebuild … -target iosApp -sdk iphonesimulator -arch arm64 SYMROOT=<dir>
   OBJROOT=<dir> build` line in `app/ios/CLAUDE.md`, then install and launch on a throwaway simulator (`ios.md`). It
   must start to the songs list with nothing in the log ending in `Exception`.
4. macOS desktop: `./gradlew :app:desktop:createReleaseDistributable`, then `./gradlew :app:desktop:runRelease` with
   an isolated home (`desktop.md`, Launching). Open one song of each kind: a tab, an `abc` block ("Home on the Range"
   in the demo library), a picture, a backing. ProGuard breaks only show in the screen that reaches them. On Windows the
   shrunk build drew and played ABC with no exception. ProGuard notes that `QuickJs$*` descriptor classes may be
   renamed (`app/desktop/proguard-rules.pro`), so the same check on macOS matters.
5. The tests Windows skipped:
   - `./gradlew :data:formats:desktopTest --tests '*ZipWriterZip64ToolsTest*'`. It is assumed off on Windows, so this
     is its first run in the review. It must pass, not skip.
   - `python3 -m pip install Pillow && python3 -m unittest discover -s .github/scripts -p 'test_*.py'` (the line in
     `.github/workflows/tests.yml`). The contact-sheet tests need Pillow. The night added `check_page_scripts.py` and
     `release_push_run.py` with their tests; both must pass.
   - If `.github/scripts/check_page_scripts.py` exists, run it with no arguments. It must report no difference
     between `app/ios/iosApp/ShareExtension/PageText.js` and the Kotlin page script.

## 2. Live sync

Follow `sync.md` for homes, consent, the API as a device, and snapshots. Devices:

- **D1, D2**: macOS desktop instances, each with its own home.
- **A**: the Android emulator, debug build, read only (`android.md`).
- **I**: the iOS simulator, debug app.
- **W**: the web dev build in Chrome (`web.md`), plus Safari for 4.

The proof of every step is in three places:
- the files: `ls <home>/Library/Application Support/Campfire/library/{songs,setlists,styles,files} | wc -l` on a
  desktop, `run-as … ls` on Android, `simctl get_app_container … data` on iOS, the API's listing for the folder;
- the log lines in `campfire.log` (or logcat, or the simulator's stdout): `Sync: pass N, X files in the folder and Y
  here: <plan>`, `Sync: run ended (<outcome>)`, `Sync: stopped to ask before N of M files are deleted`;
- Settings' sync status line.

"Looks fine" is not a result. After every step, record the counts on both sides and the outcome line. Seed folders
from the demo library (`tools/screenshots/library/library`: 328 songs and their setlists).

The rules being tested are in the root `CLAUDE.md` ("Sync and sharing") and in
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/CLAUDE.md`
(conflicts, the deletion guard). Read both first. Run 2.1–2.9 on Dropbox, then repeat 2.1–2.5 on Google Drive
account 1.

1. **Filled device, empty folder.** D1 has the demo library and connects. Expected: every file uploaded, the API
   listing counts equal D1's, outcome success with no failed names.
2. **Fresh device, filled folder.** D2 (empty library), then A, I, and W connect. Expected: each holds exactly D1's
   files, byte for byte (hash a sample of 20 songs and every `library/files` entry), with no ` (2)` copies and no twin
   that differs only in case or accents (`ls | sort -f | uniq -di` prints nothing).
3. **Edit against edit.** Take D2 offline (the local proxy from `sync.md` set to down, or quit it). Edit the same song
   differently on D1 and on D2, then bring D2 back. Expected: both versions survive, the incoming one written beside
   the local one as `<name> (2).cho` (run `CLAUDE.md`, Conflicts), on every device after the next runs.
4. **Edit against delete.** D2 offline, edit song S there; delete S on D1 and let D1 sync; bring D2 back. Expected:
   S returns everywhere with D2's edit (an edit beats a deletion).
5. **Rename.** Rename a song through the app on A. Expected: the folder loses the old name and gains the new one (a
   delete plus a create), every device ends with the new name only, and a setlist naming the song still opens it.
6. **The deletion guard.** With D1 closed, delete 200 of D1's 328 songs by hand from its `library/songs`, then start
   it. Expected: `Sync: stopped to ask before …` and a question in the app. Nothing is deleted in the folder until it
   is answered. Answer to keep them: the 200 come back from the folder. Then delete most of the folder's songs through
   the API: every other device asks the same before deleting locally.
7. **Pictures and attachments.** Give two songs the same picture (the editor's picture button on D1, so both name one
   `library/files/<sha256>` file). Then:
   - On A, remove the picture from one of them and save. Expected: the file stays everywhere, since the other song
     still names it.
   - Remove it from the second song. Expected: the file is deleted from the folder and then from every device.
   - Press Save on an edited song on D2 while D2's run deletes it. Expected: Save returns at once.

   This checks the night's change to how sync reads songs before deleting a picture: "Check a large library's songs
   several at a time before sync deletes a picture" (`18bf4eaa51`, `run/ImageTransfers.kt`). A picture deleted while a
   song still names it is a release stopper. Also attach a 20 MB file to a song: it must reach every device whole
   (compare sizes).
8. **Shared links.** Share a song with a picture, and a setlist, from D1 (`ui/screens/export`). Then:
   - Open each link in a private window with no account. Expected: the import review lists exactly what was shared.
   - Edit the shared song on D2 and let D1 sync. Opened again, the link holds the edit.
   - End one share. Expected: the link stops working, and `shared-links.json` in the folder no longer lists it.

   Never use "Stop sharing everything" (`sync.md`: it ends real links for good).
9. **Every platform on one folder.** With D1, A, I, and W connected to the same Dropbox folder, make one edit on each
   in turn. Expected: every device converges to the same files after each, with the counts equal. Also a synced
   preference (a transposition on song details, then back) reaches the others.
10. **Background sync.** Start a long run (step 11's library) on A, then press Home. Expected: the sync notification
    keeps counting with grouped digits ("1,200 of 3,000" in English, from the commit "Group the digits of counts in sentences by the app's language"), and the run ends with every file.
    On I, send the app to the background mid-run. Expected: on return the run has finished, or the log says `Sync: the
    last run never finished, taking it up again` and it finishes. Nothing is ever lost or doubled.
11. **A large library, timed** (`documentation/plans/first-sync-listing.md` waits on these figures before any design). Make 3,000 songs by cycling the
    328 demo songs under new names with their `{meta: cover …}` lines dropped (a throwaway script, deleted after).
    Put them in a new desktop home and let it fill an empty Dropbox folder. Then time a **first sync of a fresh
    device** downloading all 3,000, on D2, A, and W, one at a time with nothing else running: from `Sync: run started`
    to `Sync: run ended`, or, without timestamps, by polling the songs count every 2 s. Expected: all 3,000 on each,
    success. Record the three times in the report, and write them as step 1's result into `documentation/plans/first-sync-listing.md`, under its "Measured" section, in a commit of its own.
    For comparison, the review only estimated the listing's share: a few seconds on the JVM, 15–60 s on the web.
12. **Dropbox paging, and a deletion during the listing.** The 3,000-song folder is past one listing page. While a
    fresh device's first run is listing (just after `Sync: run started`), delete one song through the API. Expected
    after the run: the song is absent on that device. The night's fix is "Leave out of a Dropbox listing a file
    deleted while its pages were read" (`378d2e6c47`, `dropbox/DropboxEntries.kt` and `DropboxSyncProvider.kt`). If
    it is present and only the next run removes it, the fix did not take. If it stays, that is a stopper. Try three
    times, since the timing is luck. The guard for a deletion without a path ("Ignore a Dropbox deletion that names no
    path", `1bb12c3f9e`) cannot be produced live; `DropboxFilesTest` covers it.
13. **Switching.** On D1 (connected to Dropbox), Disconnect, choose "Move to another service", and connect Google Drive
    account 1. Expected:
    - the library uploads whole to Drive;
    - D2, still on Dropbox, shows the moved-library note until dismissed (`connection/CLAUDE.md`, "The moved library
      note").

    Then Disconnect D1 from account 1 and connect account 2. Expected:
    - account 2's folder gets the library;
    - account 1's folder is untouched;
    - D1's library is unchanged.

    Google Drive sees only files Campfire created: a file added by hand in its folder must not appear.

## 3. iOS only

1. **The privacy manifest** ("Declare the iOS app's own use of user defaults", `1b15060742`, the
   `NSPrivacyAccessedAPICategoryUserDefaults` / `CA92.1` entry). Steps:
   - Archive a Release build. The archive line is in `.github/workflows/publish-ios.yml`, step "Archive the app".
     Locally, drop its signing settings (no distribution certificate lives on the Mac: working style, Signing) and
     sign nothing.
   - `plutil -lint` the archived `Campfire.app/PrivacyInfo.xcprivacy`.
   - Run `nm -u` on the archived `Campfire` executable, as `app/ios/CLAUDE.md` says: every required-reason category it
     references (user defaults, file timestamps, boot time, disk space) must be in the manifest.
   - If Xcode's Organizer can generate the privacy report from that archive, it must list User Defaults with CA92.1.

   A missing category means App Store Connect mails ITMS-91053 at upload: fix the manifest.
2. **Audio interruptions** ("Pause a song's backing where it was when a call, another app, or headphones pulled out stop it …", `159cff377f`). Play "House of the Rising
   Sun"'s backing on song details to its second verse, then interrupt it:
   - start audio in the simulator's Safari (a page playing an `<audio>` element);
   - change the Mac's sound output device (a route change);
   - lock the simulator.

   Expected: the backing pauses at the bar it was in, its button offers resume, nothing plays again by itself, and a
   press resumes at that bar after a count-in. Headphones plugged in also pause, with the snackbar's misleading "went
   away" wording (known, left on purpose). If the simulator raises no interruption at all, say so: it is a
   real-device check.
3. **Pause from the lock screen.** Android and the web pause on a remote Pause ("Pause a song's backing where it was
   when Pause is pressed on headphones, the lock screen, or the notification …", `eb58662890`); iOS was left as it was
   because it could not be compiled on Windows. Do the section "Added during the review" below (the edit of
   `IosMetronomeNotifier.kt`, then the check), then check Pause on the simulator's lock-screen Now Playing: the
   backing pauses, with no snackbar, and resumes at the bar. A plain click (no backing) simply stops.
4. **The share extension.** Steps:
   - Serve a local HTML page with a chord sheet of about 300 chords over lyrics (chords in spans above syllables, as
     chord sites draw them) with `python3 -m http.server`, open it in the simulator's Safari, and share it to Campfire.
     Expected: the import opens with the chords over the syllables they stood over. Record the time from the tap to
     the review. "Read a page with many chords shared from Safari on iOS faster" (`ede64f989e`, `PageText.js`) ported
     a desktop speed-up whose absence made this cost chords × sentinels.
   - Give the same page's address to the macOS desktop app (paste the link alone: "Pages from links"). The two
     imported `.cho` texts must be identical, since `PageText.js` must run the Kotlin page script's steps. A
     difference is a drift: name the lines.
   - Share a text of 1,600 lines. Expected: the review says the text was cut at 1,500 lines ("Say in the
     import review … cut at 1,500 lines").
5. **CMP-11241 and CMP-11242** (Compose 1.13.0 iOS crashes, fixed only in later Compose releases). Try for ten
   minutes each:
   - 11241: focus a text field (search, or the editor), send the app to the background, and bring it back, several
     times. The crash is `EXC_BAD_ACCESS` in `isSecureTextEntry`.
   - 11242: add the Japanese Kana or Chinese Pinyin keyboard in the simulator, type in the editor so the text is
     marked (underlined), then delete it back to empty. The crash is `IllegalArgumentException` from `setMarkedText`.

   If either reproduces, report the steps and the crash log as a stopper candidate. The owner decides on a Compose
   update; do not bump Compose.
6. **The smallest phone.** Use the smallest iPhone the installed runtimes offer (`xcrun simctl list devicetypes`),
   with the largest text size (`xcrun simctl ui <udid> content_size accessibility-extra-extra-extra-large`). Open the
   editor with the keyboard up, the Preferences sheet, the import review, and the setlist date dialog. Expected: every
   control reachable, nothing clipped behind the keyboard (`presentation/CLAUDE.md`, the pinned height budget).
7. **Grouped counts read aloud** ("Group the digits of the remaining counts by the app's language too …"). VoiceOver does not run in the
   simulator. With Xcode's Accessibility Inspector pointed at the simulator, read the import review's label for a
   2,000-song zip (make one from the songs of step 2.11). Expected: "2,000" in English and "2 000" in French (a no-break
   space): one number, not "2" and "000".
8. **Widgets**: on a throwaway simulator (`ios.md`, Widgets), add Random picks and press Shuffle. Expected: new picks
   at once. iOS code did not change. This checks Android's fix kept the snapshot format both read.

## 4. Safari and the web

Build `./gradlew :app:web:wasmJsBrowserDistribution` once (20–30 minutes), then imitate the deployment (`web.md`).
Use Safari on the Mac, and the simulator's Safari where it says so.

1. **The backing's first press with the Metronome switched off** ("Let a song's backing start on the first press in
   Safari and every iOS browser when the metronome is switched off", `f114ec0076`). Settings → Features: Metronome
   off. Open "House of the Rising Sun", and press the backing button once. Expected: it sounds on that first press, in
   Mac Safari and in the simulator's Safari. A silent first press, or a second press being needed, is the bug back.
2. **Typing in Safari** (the roadmap's open bug says what 6.1.0 does in Safari is untried):
   - `safaridriver --enable` once, then `node .github/scripts/type_in_a_browser.mjs
     app/web/build/dist/wasmJs/productionExecutable safari`. Report every failed step it prints. The CMP-11260/11268/11238
     family is known and waits for Compose; a new kind of failure is a finding.
   - Then the same script with `serve`, typing by hand in the simulator's Safari with its own keyboard: Enter, then
     Backspace at a line's start.
3. **Two tabs and Retry** ("Hide the web's Retry on the already open page while it asks again", `5a9c773fcf`). Open
   the app in two tabs; the second says it is already open. Close the first, and press Try again twice quickly in the
   second. Expected:
   - the button hides on the first press and the app starts;
   - a third tab opened on a shared link (`/app/#<payload>` from step 2.8's link) says "Sent to Campfire in your
     other tab", and the second tab's import opens.

   Before the fix the second press left the tab refusing links for good.
4. **A failed update keeps its files** ("Keep the files a web update downloaded before it failed", `d669c8382c`,
   `index.html`'s `forgetOtherBuilds`). Do this last, since it costs a second production build:
   - Serve build A and load it once.
   - Make build B (A plus a temporary one-line change, reverted after) and serve it as the deployment through the
     `sync.md` proxy, set to cut the connection after about 10 MB.
   - Reload: the update fails and A starts. `caches.open('campfire-web-app').then(c => c.keys())` must still list B's
     finished files.
   - Restore the proxy and reload. `performance.getEntriesByType('resource')` must show only B's missing files
     fetched.
5. **Typing cost at 4× CPU throttling** in Chrome (DevTools Performance, CPU 4× slowdown). Time 40 letters typed into a
   200-line and a 2,000-line song (the demo songs joined), on the Text and Visual panes, at the end and in the middle,
   after the review's typing changes ("Keep a letter typed on the song editor's Visual pane from reading the whole song again for the bar's summary."). For comparison,
   the Windows desktop release before the plan took per letter:
   - Visual pane: 11.2 ms at 200 lines, 25.9 ms at 2,000;
   - Text pane: 4.2 ms at 200 lines, 37.3 ms at 2,000.

   Report the figures. A 2,000-line letter far above 4× those means that change did not reach the web (`documentation/plans/editor-typing-cost.md` holds the rest).

## 5. Android and the macOS desktop

1. **The release APK under R8.** Steps:
   - `./gradlew :app:android:assembleRelease`, using the real keystore from `local.properties`.
   - Install it on a read-only emulator with no Play copy of Campfire.
   - Open every main screen by its app link (`am start -a android.intent.action.VIEW -d campfire://<path>`, the paths
     in `BrowserRoutes`).
   - Import the demo zip, play a backing, open an `abc` song and a tab, sync once with D1's Dropbox folder.

   Expected: no crash and no `ClassNotFoundException` or `NoSuchMethodError` in logcat. The review never built it: R8
   is unverified since 6.1.0.
2. **Opened attachments no longer pile up** ("Clear the copies of attachments opened and files shared from earlier
   launches on Android", `d51849c0ba`).
   - Open a song's PDF attachment three times. `run-as com.pandulapeter.campfire.debug ls cache/shared` shows the
     numbered copies.
   - Force-stop the app, relaunch, and open it once more: only the new copy remains.
   - Share a song, and the receiving app must still get its file.
3. **Widgets and shortcuts.** Run `am set-standby-bucket com.pandulapeter.campfire.debug rare`, go Home, wait two
   minutes, then press Shuffle on Random picks. Expected: new picks within a second ("Draw the Android random picks
   widget's new picks at once when Shuffle is pressed", `eff367d30d`). Then switch Songs off in Settings: the launcher
   shortcuts and widgets follow (root `CLAUDE.md`, "The app").
4. **The smallest Android screen** (`android.md`, 360 × 640 dp) with the keyboard up. Check:
   - the import review's new "cut at 1,500 lines" line;
   - the Song and Chords pages, where rows now hide rather than grey out ("Hide a Song or Chords preference that changes nothing …").

   Nothing may be clipped.
5. **The Mac App Store sandbox build opening files** (`desktop.md`, "A sandboxed Mac App Store build, locally": the
   `packageReleasePkg -x packageReleasePkg` build, re-signed ad hoc with its own bundle id, in `~/Applications`).
   Expected:
   - a `.cho` opened from Finder, a zip dropped on the window, and a picture chosen in the editor all import;
   - the library lives in the container;
   - Rate and store links open the Mac App Store (`StoreAppLink.kt`, whose macOS path the night's Windows fix "Open
     the Microsoft Store's review page from Rate on Windows" kept).

## 6. The import corpus, if this Mac has it

Look in `local.properties` for `campfire.importCorpus` and `campfire.pageCorpus`. If neither is set, skip this
section and say so. The night changed converter rules, each a commit to look at if a score falls:

- soft line breaks: "Read the soft line breaks of pasted and imported text";
- U+3000 columns: "Count an ideographic space two columns wide";
- `[Chorus x2]`: "Keep the count of a repeated chorus heading";
- Polish ISO-8859-2: "Read Polish text files written in ISO-8859-2";
- the `H` tab row: "Keep a tab's row of hammer-on …";
- rhythm rows: "Read a tab's rhythm row …";
- capital techniques in a pasted staff (`B|--3H5P3--`): "Read a pasted tab whose staff writes its techniques in capitals …";
- the 1,500-line notice;
- the PDF, XML, and Word speed-ups.

1. The before: `git worktree add <scratch>/at-6.1.0 6.1.0`, then in it:
   - `./gradlew :data:source:local:implementation:desktopTest --tests '*ImportCorpusTest*' -Pcampfire.importCorpus=<path>`;
   - `./gradlew :domain:implementation:desktopTest --tests '*PageCorpusTest*' -Pcampfire.pageCorpus=<path>`.

   A worktree passes the corpus with `-P` (root `CLAUDE.md`). Copy `<corpus>/.runs/report.txt` aside.
   `PageCorpusTest` prints its report to standard output, which is in its `build/test-results/desktopTest/*.xml`.
2. The after: the same two commands on `main`. `ImportCorpusTest` writes its report against the last run, so its
   changes are the night's.
3. The rule (`libs/chord-sheet/.../convert/CLAUDE.md`): no document's overall score may fall. For each that falls,
   bisect the commits above (`git bisect` between `6.1.0` and `main` with the one test) and report the document, its
   score before and after, and the commit. Do not change a rule to win a score back during this session. Remove the
   worktree after.

## 7. Known limits, left on purpose (do not report them as new)

- The first sync lists the songs folder once per download (`documentation/plans/first-sync-listing.md`), and a device
  that fills during a sync keeps fetching and says "failed", not "full" (`documentation/plans/sync-device-full.md`):
  sync is not restructured before this release. A full phone during a sync behaving so is that, not a new finding.
- The web's text input bugs CMP-11260, CMP-11268, and CMP-11238 (the roadmap's Bugs entry).
- An iOS headphone plug-in pauses the backing with a snackbar saying the output went away (a known limit of the pause change).
- A web update's kept files survive only to the next launch that reaches the deployment's answer. A launch whose
  answer times out deletes them as before.
- The first open or share of a new Android process empties `cache/shared`. A share whose receiver Android killed
  before reading it loses that file.
- A Western text file holding `¡ ¦ ¬ ± ¶ ¼` right after a letter, with no accented letter, now reads as ISO-8859-2.
- A sung section's own header plays from its words, skipping a riff written above them inside the section (its chip
  plays it).
- A Dropbox `deleted` entry would remove only what it names; Dropbox always sends `path_lower` in an app folder.
- Opening a song of 1,000 or more lines stalls 270–633 ms (measured on Windows, cause not traced). A lyric-less song of
  pictures now scrolls by itself at its `{duration}`, else two bars a screen, else 4 s a screen (the choice of "Let a song of pictures alone scroll by itself …").

## 8. The report

Write one file, `~/Desktop/Campfire Mac checks 2026-12-20/report.md`, with screenshots beside it.

- Start with stoppers, if any.
- Then each section 1–6, step by step: pass, fail, or not run (and why), with the evidence: counts on each side,
  outcome lines, timings, crash logs.
- Then the commits you made (hash and message), and what you pushed, if anything.
- Then step 2.11's three first-sync times.

Your final reply names the folder and gives the stoppers and failures in a few lines.

## Added during the review

(Steps found only a Mac can check.)

### iOS's lock screen and headphone Pause still stop a song's backing (code step, then a check)

Commits: `eb58662890` ("Pause a song's backing where it was when Pause is pressed on headphones, the lock screen, or the
notification, rather than stopping it.") added `Metronome.pause()` (leaves `Stopped(PAUSED_REMOTELY)`), wired on
Android (`CampfireMetronomeService.onPause`) and the web (`WebMetronomeNotifier.forEachRequest`). iOS was left as it
was, since it could not be compiled here: its Pause still calls `metronome.stop()`, so on an iPhone a Pause from the
lock screen, Control Center, or AirPods ends the song's backing (next press plays from the start) instead of pausing it.

1. Edit `app/ios/src/iosMain/kotlin/com/pandulapeter/campfire/IosMetronomeNotifier.kt`, in `onMetronomeNotificationChanged`,
   the `forEach` over `listOf(center.pauseCommand, center.stopCommand, center.togglePlayPauseCommand)`: replace the
   handler's `metronome.stop()` with `if (command == center.stopCommand) metronome.stop() else metronome.pause()`.
   Pause and play/pause then pause; Stop still stops. Build `./gradlew :app:ios:linkDebugFrameworkIosSimulatorArm64`
   and commit it alone ("Pause a song's backing where it was when Pause is pressed on an iPhone's lock screen or
   headphones, rather than stopping it.").
2. Check on the iOS simulator (debug build, `xcodebuild` line in `app/ios/CLAUDE.md`): open the demo "House of the
   Rising Sun", press the backing button (Play from the start), let it play into the first verse, lock the simulator
   (Device > Lock) and press Pause in the lock screen's Now Playing controls; unlock. Expected: the backing button reads
   Resume, the played part of the page is still dimmed, no "metronome stopped" snackbar; Resume counts in and plays from
   the bar it was paused in. A failure (button reads Play from the start) means the edit of step 1 did not take; one
   where Resume starts at bar 0 points at `SongBackingPlayback.pauseInterrupted` (`159cff377f`).
3. Same song, interruption (`159cff377f`): while it plays, trigger an audio interruption
   (`xcrun simctl` has none; on a real iPhone, a call or Siri). Expected as in step 2, with the snackbar "The metronome
   stopped for a call or another app."; plugging headphones in also pauses it (known: its snackbar says the output went
   away).


### Added on 2026-12-20 (the review's second day)

What landed on `main` on 2026-12-20 and could only be checked on Windows, the Android emulator (API 35), and the
offscreen desktop renderer. Find a commit by its message if a hash is not found. Unfinished work handed over as
branches is in the roadmap, each with its plan (`sheet-music-cache.md`, `song-first-open.md`).

1. **The Text editor no longer scrolls when the keyboard opens** (`e96ec61e27`, `ui/chordProField/TopLineKeeping.kt`):
   under `SHORT_WINDOW_HEIGHT` (480 dp) the field switches to compact leading, and the line at the top is now kept
   through that restyle. Checked on Android phones only. On the iOS simulator (an iPhone SE, and any iPhone on its
   side) and in Safari at a phone's size: open a long song's Text pane, scroll to its middle, note the top line, tap
   into the text. Expected: the same line is still the top one once the keyboard is up, and again once it is closed.
2. **A song's backing resumed from Android's notification** (eight commits, `8b5a098d7f` to `aad33f7633`:
   `HeldPauseState`, `SessionRequest`, `CampfireMetronomeService.clearStaleNotification`). Checked on API 35 only. On
   the `campfire-api28` kind of emulator (Android 9) and, if one is at hand, a real phone with a headset: play a song's
   backing, pause from the notification, resume from it (plays on from the bar), pause and press the headset key
   (resumes), pause and leave the app in the background for over a minute (the paused card goes, which is intended:
   no permanent paused notification), return (the card is back, Resume works), then Stop (no card left, none after the
   app is swiped away).
3. **iOS Now Playing**, with the step above this section's own (`IosMetronomeNotifier`): the same sequence from the
   lock screen.
4. **Move to song file** (14 commits ending in `dfeba91f82`; `ui/playing/CLAUDE.md` holds its rulings). On iOS and the
   web: change a song's transposition from its Playing sheet; the sheet says "Adjusted in the library" with the outlined
   pill "Move to song file"; press it: "Moved to the song file · Undo", the file's chords moved, no override left; Undo
   puts both back. Repeat from a setlist ("Adjusted for this setlist"), with a capo and a tempo as a guitarist and as
   a ukulele player on a song with `{capo-guitar: …}`, at the smallest phone with double text size (the status and the
   pill must not overlap or clip), and on the macOS desktop with the song's file made read only (`chmod 444`):
   the move must refuse and leave every override where it was. Known and accepted, not findings: the move is not
   atomic across devices, and a process killed between its two writes leaves the file moved and the override on.
5. **A song's length from its backing** (`2760c391e8` to `442094dd86`): the demo "House of the Rising Sun" with its
   `{duration}` line removed shows a calculated length in the setlists' rows and "Duration (backing)" in About the
   song (4:16, or 4:23 as a guitarist); "Jingle Bells" shows none (a tune's bars are not counted: roadmap). Compile
   check only on iOS and the web: code moved into `:libs:chordpro`, so build clean.
6. **The key in song details' bar** (`15e326773c`, `91f01ee292`): on the iOS simulator and in Safari, open a song from
   the list several times, a song never opened before among them. Expected: the key chip is there from the first
   frame and the subtitle never names a key that then goes.
7. **Dependency updates were not done** on the review's laptop. As `.claude/working-style.md` has it: the Gradle
   catalog (its comments say what moves together), the Gradle wrapper, and every `package.json` (`git ls-files | grep
   package.json`; `npm install`, then `npx tsc --noEmit -p .`), in one commit, after a clean build of every target
   and every suite. A `commonMain` dependency must still publish a wasmJs variant.
