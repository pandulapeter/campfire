<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Declare the iOS app's URL scheme from the build configuration: `campfire` in Release, `campfire-debug` in Debug

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** iOS
**Files:** `app/ios/iosApp/iosApp/Info.plist`, `app/ios/iosApp/Configuration/Debug.xcconfig`,
`app/ios/iosApp/Configuration/Release.xcconfig`, `app/ios/CLAUDE.md`, `CLAUDE.md` (root)

## Problem

`app/ios/iosApp/iosApp/Info.plist` declares the scheme as a literal:

```xml
<key>CFBundleURLTypes</key>
<array>
    <dict>
        <key>CFBundleURLName</key>
        <string>com.pandulapeter.campfire.oauth</string>
        <key>CFBundleTypeRole</key>
        <string>Editor</string>
        <key>CFBundleURLSchemes</key>
        <array>
            <string>campfire</string>
        </array>
    </dict>
</array>
```

The Debug configuration builds the same `Info.plist` as `com.pandulapeter.campfire.debug` ("Campfire Debug",
`Debug.xcconfig`), so with both apps installed both claim `campfire`, and iOS gives no guarantee which one a
`campfire://` URL opens. The ones that reach the app through the system's URL routing: the website's landing page
"Open in Campfire" button (`campfire://s/…`), a `campfire://s/…` link tapped in Messages or Notes, and any `campfire://`
app link typed into Safari. With the debug app installed (the owner's devices), a shared song may open in the debug
app's library instead of the store app's. The root `CLAUDE.md` promises "Debug builds are apps of their own"; Android's
debug build has its own sign-in scheme, iOS's has nothing of its own here.

## Fix

**1. An xcconfig variable.** Both configuration files already set the per-build values the project reads (the
project-level `baseConfigurationReference` of the Debug and Release configurations in `project.pbxproj`, so every
target inherits them; no `project.pbxproj` change). Add:

```
// Debug.xcconfig
CAMPFIRE_URL_SCHEME=campfire-debug
// Release.xcconfig
CAMPFIRE_URL_SCHEME=campfire
```

(Not in `Config.xcconfig`: each configuration must name its own, as `BUNDLE_ID` and `APP_DISPLAY_NAME` do.)

**2. `Info.plist`** uses it, as it already does `$(APP_GROUP_ID)`, `$(APP_DISPLAY_NAME)`, and
`$(PRODUCT_BUNDLE_IDENTIFIER)`:

```xml
<key>CFBundleURLSchemes</key>
<array>
    <string>$(CAMPFIRE_URL_SCHEME)</string>
</array>
```

Keep `CFBundleURLName` as the literal `com.pandulapeter.campfire.oauth` (it is only a label; changing it would change
the release plist). Rewrite the XML comment above `CFBundleURLTypes`, which is stale twice over (it names a
`REDIRECT_SCHEME` that is now `CAMPFIRE_OAUTH_REDIRECT`, and says the scheme is "the only URL Campfire claims that is
not a file", while `campfire://s/…` shared links and the app's own links use it too): say the scheme is the Dropbox
redirect URI's (Release) and the landing page's shared links, and that the debug build declares its own so the store
app is the one a `campfire://` link opens. Comments are not in the built plist.

**3. Every place that builds or matches a `campfire://` URL, and why none needs to change:**

- **Sign-in** (`IosSyncAuthenticator`, `ASWebAuthenticationSession(…, callbackURLScheme = redirect.scheme)` with
  `redirect` = `CAMPFIRE_OAUTH_REDIRECT`, `campfire://oauth`): the session hands its callback to the app that started
  it whatever the Info.plist declares (`app/ios/CLAUDE.md`: "`ASWebAuthenticationSession` doesn't need it";
  `SyncRedirectScheme`'s KDoc says the same), and Dropbox matches redirect URIs as exact strings, where
  `campfire://oauth` is registered. So the debug app keeps signing in on `campfire://oauth`; iOS keeps
  `SyncRedirectScheme.Default` (`startCampfireDependencyGraph()` is called with no scheme in `CampfireViewController.kt`).
  Do **not** move it to `campfire-debug`: that would only add a dependency on the Android owner step for nothing.
  `isSyncRedirect` in `openUrl` keeps matching `campfire://oauth`, which the debug app no longer receives at all.
- **Widgets** (`WidgetSnapshot.swift` `appLink`, `.widgetURL(…)` in `SetlistWidget.swift`/`RandomPicksWidget.swift`,
  `Link(destination:)` in `WidgetStyle.swift`; the links are `AppLinks`' `campfire://…` written by `:presentation`'s
  widget snapshot): a widget's URL is always delivered to its containing app's `onOpenURL`, not routed by scheme, so the
  debug app's widgets keep opening the debug app with `campfire://…`, and `IosFileImport.openUrl`'s
  `url.scheme.equals(APP_LINK_SCHEME)` (`APP_LINK_SCHEME = "campfire"`) must keep matching `campfire`. Unchanged.
- **Quick actions** (`QuickActions.swift`: `IosFileImportKt.openUrl(url: url)` with the link from the item's
  `userInfo`, set by `IosQuickActions.kt`): handed to `openUrl` directly, never through the system's URL routing.
  Unchanged.
- **Share extension**: `ShareNotification.swift` posts a notification that routes nothing (opening it only brings the
  app forward); `ShareInboxWriter.isCampfireLink` matches `campfire://s/` in shared *text*, which is content, not a URL
  the system opens. Unchanged.
- **`ShareLinks`** (`campfire://s/…`, `data/model/.../share/ShareLinks.kt`) is the format of the link itself, the same for
  every build. Unchanged.

So the only change is the declaration. Nothing builds a `campfire-debug://` URL, and one arriving (typed by hand) is
neither a sync redirect, a share link, an app link, nor a file, so `openUrl` ignores it, as it does any unknown URL.

**What the debug app then no longer does:** a `campfire://s/…` link opened by the system (the landing page's button, a
tap in another app) and a `campfire://` link typed in Safari always open the store app; the debug app gets a shared
link only pasted (or shared as text) into it, or through the Universal Link, which is unchanged
(`apple-app-site-association` lists the debug App ID for `/s/*`, "so a link reaches a debug build installed alone").
Sign-in, widgets, and quick actions work as before.

**4. Documentation that becomes stale:**

- `app/ios/CLAUDE.md`, `## Info.plist`: "`CFBundleURLTypes` declares `campfire`: `ASWebAuthenticationSession` doesn't
  need it, but it is Dropbox's registered redirect URI." → "`CFBundleURLTypes` declares `$(CAMPFIRE_URL_SCHEME)`:
  `campfire` (Release), Dropbox's registered redirect URI and the landing page's shared links (`ASWebAuthenticationSession`
  doesn't need it), and `campfire-debug` in Debug, so a `campfire://` link always opens the store app; the debug app
  still signs in on `campfire://oauth`, which the session hands back to it whatever claims the scheme."
- `app/ios/CLAUDE.md`, `## Files in and out`, **Shared links**: "… and `campfire://s/…`" → add "(the store app's
  only: the debug build gets one pasted, or as the Universal Link)".
- `app/ios/CLAUDE.md`, `## Xcode project and building`: the list of what Debug has of its own ("its own library,
  preferences, Keychain item, App Group, and widgets") → add "and URL scheme (`CAMPFIRE_URL_SCHEME`)", and name
  `CAMPFIRE_URL_SCHEME` beside `APP_DISPLAY_NAME` among what the two xcconfig files set.
- Root `CLAUDE.md`, `## Build`: "Android's `.debug` ID with the sign-in scheme `campfire-debug`, iOS's
  `com.pandulapeter.campfire.debug` (`Debug.xcconfig`)" → "iOS's `com.pandulapeter.campfire.debug` with the URL scheme
  `campfire-debug` (`Debug.xcconfig`; its sign-in stays on `campfire://oauth`)". No new owner step: no redirect URI is
  added.

Out of scope, noted for the owner: Android's debug build has its own sign-in scheme but still declares `campfire` for
`campfire://s/…` and the app links (`AndroidManifest.xml`'s two `android:scheme="campfire"` filters), so on Android
too a `campfire://s/…` link may offer the debug app; a chooser there, not a silent wrong pick.

## Tests

None can run in CI: the scheme lives only in the built `Info.plist`, and no Kotlin code receives it (the sign-in scheme,
the one scheme Kotlin is handed, does not change on iOS). Nothing is unit-testable.

## Manual check

A mistake here would make the release app lose `campfire` (shared links from the landing page stop opening it, and the
plist would differ from the one App Review saw). Check both configurations once before committing:

```
xcodebuild -project app/ios/iosApp/iosApp.xcodeproj -target iosApp -configuration Release -showBuildSettings | grep CAMPFIRE_URL_SCHEME   # campfire
xcodebuild -project app/ios/iosApp/iosApp.xcodeproj -target iosApp -configuration Debug -showBuildSettings | grep CAMPFIRE_URL_SCHEME     # campfire-debug
```

Then the built plists: build the Release configuration for the simulator before the change and after it (the
`xcodebuild … -target iosApp -sdk iphonesimulator -arch arm64 SYMROOT=<dir> OBJROOT=<dir> build` line in
`app/ios/CLAUDE.md`, adding `-configuration Release`), and compare
`plutil -convert xml1 -o - <SYMROOT>/Release-iphonesimulator/Campfire.app/Info.plist` of the two: they must be
identical. For Debug, `plutil -p <SYMROOT>/Debug-iphonesimulator/Campfire.app/Info.plist | grep -A3 CFBundleURLSchemes`
shows `campfire-debug` (the Debug product is named by `APP_NAME`; use the `.app` the build prints if it differs).
