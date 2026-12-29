<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :app:ios

The static `ComposeApp` framework for the Xcode project in `iosApp/` (a SwiftUI wrapper), which also builds the share
extension (`iosApp/ShareExtension/`) and the widget extension (`iosApp/CampfireWidgets/`), both Swift only.

## `CampfireViewController.kt`

- **The Command-hold overlay**: `ShortcutListingController` answers `keyCommands` (a category property Kotlin cannot
  override). They are only listed: nothing implements their action and `canPerformAction` says so, so UIKit delivers
  the press to Compose, which handles every key itself.
- An address `NSURL` refuses as written (non-ASCII, `|`, which iOS 15–16 don't encode) is percent-encoded first.
- The window's `overrideUserInterfaceStyle` follows the theme: the status bar, pickers, share sheet, and keyboard follow
  UIKit's style, not Compose's theme.
- `LaunchScreen.storyboard` is the catalog's `LaunchBackground` color, matching the first frame.
- **`onFocusBehavior` is `DoNothing`**: the app keeps fields above the keyboard by its inset, as on Android; Compose's
  shift of the whole view comes on top of it and pushes a sheet opened onto a field up by the keyboard's height.
- **App icon**: iOS shows an unsuppressible alert per `setAlternateIconName` and refuses it while the app is not
  active, so it is asked only after the color has been stable for a second while resumed, and again at every resume.
- The debug build's icons are under the same names in `DebugAppIcons.xcassets`; each configuration excludes the
  other's catalog, so the icon names and `setAlternateIconName` never change.

## Files in and out

- A presentation UIKit refuses (something already presented, a dismissing sheet included) counts as nothing picked or
  shared, not done. **The temporary directory is never swept**, since a share target may still be reading.
- Quick Look's data source is held by the opener, since the controller's reference is weak.
- Photos come through PHPicker, out of process, so no photo library permission or usage description. Each photo's
  temporary file is read inside its completion handler. Photos does not dismiss itself.
- `openUrl` ignores a sync redirect (`ASWebAuthenticationSession` answers it), so it isn't reported as a failed
  import. URLs are read in order, one at a time, off the main thread.
- **Shared links**: the Universal Link reaches `.onOpenURL`; **never add `.onContinueUserActivity` beside it**, or a
  link imports twice. Which address is one is decided on the text, since `NSURL.path` gives `/s/` as `/s`. No other
  non-file URL is read (NSData would download it). The App ID needs the Associated Domains capability before a signed
  build.
- **Quick actions** and the `-CampfireOpenLink <url>` launch argument are handed to `openUrl` (CI opens its links so,
  as `simctl openurl` waits on a confirmation). `-CampfireScreenTour YES` returns the screen tour's controller instead.
- Files from AirDrop, Mail, or Messages are copies in `Documents/Inbox`, deleted after reading — only there, since a
  file opened in place is the user's original. Originals are read through an `NSFileCoordinator`, which downloads an
  iCloud file and waits for a writer.
- `cleanImportInbox()` runs when the scene goes to the background, **not at start**: a cold start's file is already in
  the inbox before it is handed over, so it couldn't be told from a leftover.
- **Archives are staged**, the graph started first (a cold start may call `openUrl` before the view controller is
  made); an archive's copy runs in its batch's job rather than on the inbox's queue (an iCloud file not downloaded yet
  would hold up every later open). A copy the app owns is moved into the staging folder, never deleted by its reader;
  one of the user's own is copied a MiB at a time inside the coordinated read. A moved archive leaves the share's
  `share.json` at once, so a kill loses that preparation but never reports a moved archive as unreadable.

## Share extension

- It links no Kotlin: it copies what it was given into `ShareInbox/` in the App Group container, says so, and is done.
  OnSong's `.onsong` and ChordPro Manager's `.cpm` have no system type to name, so they arrive only through the app.
- **It never opens the app**: only a Today widget may, and the responder-chain way round is not API and is refused by
  review. The app drains the inbox on every `.active` scene phase and on a Darwin notification named by the group (so
  the debug build and the store app never hear each other's), for an iPad's Split View where it stays active.
- **A notification hands over instead**, only where notifications are already allowed (the app asks only when a sync
  run starts; the extension never asks). It routes nothing: opening it brings the app forward, which drains the inbox.
- One folder per share, written as `.partial` and renamed when complete; the app ignores `.partial` ones and deletes
  them after an hour. A share's folder is deleted only once the app has taken it, so a process ended before that offers
  it again.
- `ShareInboxWriter.fileName` cannot call `LibraryFiles.normalizedName`, so it writes a conservative name of its own.
- Files beat text in one share. A page shared from Safari arrives as `PageText.js`'s property list, the steps of
  `PageSnapshotScript.kt`, nothing loaded again. Any other page's address is written as a text the app reads itself: a
  web view does not fit in the extension's memory.
- The extension mirrors `ImportLimits` before copying (`share_too_large_detail` names them in every language). It
  copies rather than loads (about 120 MB of memory), and reads sizes as URL resource values (no file timestamp API).
- `ShareInbox/` is excluded from device backup. Its strings are its own `Localizable.strings` and `.stringsdict`.
- Campfire is on the share sheet of its own exports: iOS 27 ignores an extension in `excludedActivityTypes`. An
  activation rule can refuse a type of the app's own, but each way tried of putting one on an exported file costs the
  sheet other apps: those that open the file, or whose rule asks for its type or counts every attachment.
- An extension cannot size or replace the sharing app's sheet, so a saved share closes it by itself after two seconds;
  a refusal waits for Done.

## Widget extension

- iOS 17, the first with widget buttons and `AppIntentConfiguration`, so one code path; the app stays on 15.3. It links
  no Kotlin and reads only `Widget/snapshot.json` and the covers it names; the next gig and relative day rules are
  written again in `SetlistWidget.swift`.
- `IosWidgetFiles.kt` skips a snapshot equal to the file (every launch hands over one; WidgetKit budgets reloads).
  **The reload seam**: WidgetKit has no Objective-C API, so `ContentView.swift` passes the reload and the placed kinds'
  lookup into `CampfireViewController`.
- Random picks are drawn by a stored seed mixed with the hour (SplitMix64's finalizer, never added: an added hour
  slides the same draw along), so a timeline rebuilt within the hour draws the same. **No number of picks** (Android's
  setup has one): WidgetKit cannot scroll, so a count past what fits would hide picks. Small has no Shuffle (its title
  needs the width).
- Setlist: widgets cannot scroll, so a long setlist pages; the page is kept by the choice and the widget's rows (a page
  of another size is other songs), with the setlist it was turned in, so Next gig moving on starts on the first page.
- The app's palette is for a widget in full color alone (`CampfireWidgetStyle`): the Lock Screen and tinted or clear Home
  Screens color it themselves, by brightness or opacity, which leaves the light half's dark text unreadable on the first
  and flattens covers on the second.
- What a widget shows comes from the snapshot, in the app's language and direction; the extension's own strings are
  keyed by their English text, in every app language. Inter is named by PostScript name (`Inter Medium` is a family of
  its own).

## `Info.plist`

- `campfire` is Release's URL scheme and `campfire-debug` Debug's, so a `campfire://` link always opens the store app;
  the debug app still signs in on `campfire://oauth`, which the session hands back to it whatever claims the scheme.
- `ITSAppUsesNonExemptEncryption` `false`; adding encryption changes it, and the Mac's `export-compliance.plist` too.
- `LSSupportsOpeningDocumentsInPlace` commits to coordinated reads.
- Document types: no zip, plain text, PDF, or Word, deliberately: the share extension is where those are accepted. Keep
  in step with `LibraryFiles.SONG_EXTENSIONS`. Other apps' backup types are imported types with no document type, only
  so the extension's activation rule can name them. `.abc`, `.musicxml`, and `.mxl` are `Viewer`
  types (Campfire is no editor of them).
- `CFBundleLocalizations` tells UIKit which languages the app speaks (Compose resources are invisible to iOS); without
  it system UI stays English and Settings offers no per-app language. Keep in step with `:presentation:resources`'
  `values-*`; each language also needs `<lang>.lproj/InfoPlist.strings`.
- `UIBackgroundModes` `audio` is for the metronome; the session is active only while a click plays (what App Review
  checks). The tuner never listens out of sight.

## `PrivacyInfo.xcprivacy`

No tracking; one collected data type, Product Interaction (the update check), which must match the App Store's App
Privacy label. The extensions' manifests collect nothing. Required-reason APIs: file timestamps (C617.1, 3B52.1), boot
time (35F9.1), disk space (E174.1), and the app's own user defaults (CA92.1). The framework is static, so Compose's,
skiko's, and the Kotlin runtime's calls are the app's to declare. After updating any of them, run `nm -u` on a Release
`Campfire` executable to spot a new category.

## Sync, imports, and the metronome in the background

- `IosSyncNotifier.kt` follows the sync state itself (Compose stops collecting once the scene leaves the foreground),
  holding a background task for the run; on expiry the system's stop is taken up again on return.
- A local notification is posted only while in the background (iOS silences foreground ones), at most once a second.
- Imports on iOS 26+ use a continued processing task, a fresh identifier registered just before each submit (one
  registered twice, or submitted unregistered, ends the app). A refused submit (always, on the simulator) and older iOS
  hold a background task instead, whose expiry only pauses the import (`ImportKeepAlive`, tested).
- `IosMetronomeNotifier.kt` only draws Now Playing and answers remote commands (`:libs:metronome:api`'s
  `…FromSession`); a song's backing paused stays there as paused, for its Play to resume
  (`MediaSessionFace`). The audio session belongs to `:libs:metronome:implementation` and is let go of during a pause,
  so other apps' audio can come back; Play wakes the suspended app, which a background task then keeps awake until the
  click is heard.

## Xcode project and building

- Team id and app name are in `iosApp/Configuration/Config.xcconfig`; **change the team there, not in Xcode's Signing
  tab**, which writes a literal over `$(TEAM_ID)`. Debug is `com.pandulapeter.campfire.debug`, an app of its own
  (library, preferences, Keychain item, App Group, widgets, URL scheme); everything follows from `BUNDLE_ID`.
- **Debug signing on a device** needs the debug App IDs with the App Groups and Associated Domains capabilities, and the
  group `group.com.pandulapeter.campfire.debug`. The website's `apple-app-site-association` lists the debug app too.
- Version and build number come from `set-version.sh`, the last build phase of every target (App Store Connect refuses
  an extension whose version differs from its app's); MARKETING_VERSION and CURRENT_PROJECT_VERSION are deliberately
  unset. "Compile Kotlin Framework" always runs Gradle, without the KMP template's skip for IDE builds (the IDE's iOS
  runs then failed on `import ComposeApp`). Its script names `$OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED` in a comment, which
  is all Android Studio's KMP plugin looks for: without it the plugin's "Apply fix" writes the skip back.
- The `.run/` iOS configurations make the KMP plugin write shared schemes, which are gitignored: a shared scheme removes
  the automatic `iosApp` scheme `publish-ios.yml` archives with. So commands name the target: `xcodebuild -project
  app/ios/iosApp/iosApp.xcodeproj -target iosApp -sdk iphonesimulator -arch arm64 SYMROOT=<dir> OBJROOT=<dir> build`.
- **A crash in a user's log** (`ui/platform/exits`) is addresses: match the UUID after `Campfire` with `dwarfdump --uuid`
  on the dSYM of that version and build (`publish-ios.yml` keeps it 90 days, the `ios-symbols-…` artifact), then `atos -arch arm64 -o
  Campfire.app.dSYM/Contents/Resources/DWARF/Campfire -l <loaded at> <address> …`.
- Simulator builds exclude `x86_64`: there is no Intel simulator target.
