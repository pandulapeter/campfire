<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the audience screen on a Chromecast

**Status:** decided, reviewed on 2026-12-28, not started, not in the next release. Step 1 can begin once an Android 17
phone with Play services is at hand on the TV's network; nothing else before it has passed. The audience screen itself
is built (`presentation/feature-audience`, `ui/audience`): the performer's page as an `AudienceFrame`, drawn by
`AudienceScreen` on a connected screen or in a window. What is left is Google Cast, the only wireless route from an
Android phone without Miracast, and from an iPhone before iOS 27.

## Decisions

### The sheet

- **One list, in the audience sheet** (the owner's, 2026-12-28): on Android and iOS every TV found is a row beside the
  other screens, and one tap connects. No button in the app bar, no Google dialog, and no row to tap before the TVs are
  looked for: the reader picks a screen, not a technology. Chromecasts come last, so that rows arriving move none above
  them. One audience screen at a time: starting either route ends the other. The "Audience screen" switch removes every
  Cast request with the feature.
- **The search starts as the sheet opens** and ends as it closes, or once a connection begun from it has succeeded or
  failed. We never start one otherwise. On Android the SDK also searches now and then as the app comes to the front once
  `CastContext` exists, so that is created at the sheet's first opening, never at launch. On iOS
  `startDiscoveryAfterFirstTapOnCastButton` is off (there is no button to tap), `disableDiscoveryAutostart` on, and
  `startDiscovery` called by us.
- **iOS asks for the local network at the first opening.** Google
  [expects](https://developers.google.com/cast/docs/ios_sender/permissions_and_discovery) a custom picker to explain
  itself once before it, so the sheet's own line on looking for TVs says why, with no page or tap of its own. Refused,
  the line says so and opens the system's settings.
- **Android asks too, from Android 17 on**, if the spike finds the search needs it: an app targeting 37, as ours does,
  has the local network [blocked](https://developer.android.com/privacy-and-security/local-network-permission) without
  `ACCESS_LOCAL_NETWORK`. Asked and worded as on iOS. Play wants a
  [declaration](https://support.google.com/googleplay/android-developer/answer/16935362) for it from 2027-08-25, saying
  why the system's picker is not enough; "Media casting" is one of its categories. Our reason: the system's output
  switcher is for apps that play media, and would split the one list. The owner accepts making it (2026-12-28), and the
  one list is what we aim for. Only should Play refuse, a single "Chromecast" row opens the output switcher instead,
  which needs no permission; if that cannot work without media, Cast leaves the Android build.
- **Cast counts as a route of its own**: where the app ID is set and, on Android, Play services are there, the audience
  screen's menu entry, key, and switch are shown for it, without a search. Elsewhere no trace of it is.
- **New texts**: looking for TVs (with why), none found, permission refused, connecting, could not connect to the named
  TV. "No other screen is connected" waits until the search has found nothing, and the hints on connecting a screen
  (Android's names only cables and Miracast) name Chromecast.

### The session

| When | What happens |
|---|---|
| A TV is picked | The sheet closes, the app bar's pill says it is connecting, and Stop cancels |
| It is picked while another screen is shown | That one ends at the pick, and does not come back if the connection fails |
| The screen is blacked out while connecting | The TV starts black |
| The connection fails | One message naming the TV; no audience screen |
| The phone is locked, or the app left | The TV keeps its page; the current frame is sent again on return |
| An iPhone stays locked past the receiver's own time limit | The session is over; on return, "The audience screen was disconnected" |
| The song is left, or an import preview is opened | The TV is black and the session stays, as on a connected screen |
| The "Audience screen" switch is turned off | The session and the receiver end, with no message |
| The Wi-Fi drops | The SDK reconnects and the frame is sent again; given up, "The audience screen was disconnected" |
| Another sender takes the TV, or it is stopped there | The same message |
| Stop | The session ends and the receiver with it (`stopReceiverApplicationWhenEndingSession`, off by default) |
| The app is killed | Never resumed (`resumeSavedSession` off); the receiver goes black and closes minutes after its last sender |

- **Sound stays on the phone**: no `CastMediaOptions`, so no media session and no Cast notification, and the volume keys
  go on changing the phone's own.

### The receiver

- **One small HTML/JS page for every Chromecast**, not the web build. Google's
  [guidelines](https://developers.google.com/cast/docs/ux_guidelines) say a receiver has no WebGL, which Compose needs;
  the web build also refuses anything before Chrome 119, is 33 MB of Wasm before compression, and keeps no copy without
  the app's page. The terms want every Cast device to work, so the page is needed whatever a new one could run. It draws
  a frame with the DOM (sections, chords over lyrics, right to left, the bundled fonts) in script old Chromecasts can
  read. The cost is the fit and style rules of `ui/screens/audience` written a second time, so both are tested on the
  same frames.
- **A frame carries a protocol version** (`AudienceFrames`). The page draws every older version it knows. A newer one is
  not drawn: the page goes black, and picking the TV again loads it anew. The web deployment therefore goes out before
  any app that raises `VERSION`.
- **It stores nothing**, and starts with `disableIdleTimeout`, meant for apps that play no media.

### The rest

- **The accepted risk** (the owner's, 2026-12-28): the [terms](https://developers.google.com/cast/docs/terms) want
  Google's button (5.1.1), at the top level (5.1.2), and on every page showing content that can be sent (5.1.3), and the
  [design checklist](https://developers.google.com/cast/docs/design_checklist) an introduction, volume control, and a
  notification. Google can remove the Cast application for it, which stops casting until a corrected one is published
  and is a strike against the Cast developer account
  ([registration](https://developers.google.com/cast/docs/registration)). The fallback then is Google's button in the
  app bar, behind a switch that is off by default.
- **Android first, then iOS, then Chrome on computers**, on the same receiver. Recommended, so that no platform gets
  ahead: Android's rows stay off in releases (an empty `campfire.cast.appId`) until iOS is done.
- **iOS's minimum goes from 15.3 to 16 in the release that adds Cast there**, not before: the SDK needs it, and hardly
  anyone installs Campfire on iOS 15 (App Store Connect, 2026-12-24).

## Steps

### 1. Spike, on Android with the owner's Google TV Streamer

It is registered in the [Cast console](https://cast.google.com/publish) for development, so it loads unpublished
receivers; a factory reset changes its serial number, and it then has to be registered again. The throwaway page needs a
second application, "Campfire Debug", with an address of its own (HTTP on the local network will do, not `localhost`),
whose ID goes into `local.properties` meanwhile. The $5 fee was for the account, not per application.

Go only if all of these hold, noted here with what was seen:

- **The page stays**: a page of lyrics, and a blackout, each on the TV for 30 minutes with nothing sent. Google TV
  starts its screen saver after 10 idle minutes and may ignore `disableIdleTimeout`; a page vanishing in a song would
  end the plan.
- **A list of our own**: the media router's routes for the receiver's ID, `selectRoute` starting the session, and
  closing the sheet not cancelling it.
- **The permission**: whether the search finds anything on Android 17 without `ACCESS_LOCAL_NETWORK`, and with it
  refused. If it is needed, also whether the system's output switcher can start our session with no media playing: the
  declaration may only say that it cannot if that was seen, and it is the fallback if it can. This one decides nothing
  about going on.
- **The phone locked** for five minutes with the TV keeping its page, and the next page turn reaching it.
- **The volume keys** changing the phone's own volume while a backing plays.

### 2. The controller and the sheet, over a fake source

- **First, in a commit that changes no behaviour**: `AudienceController.isSupported` replaces every `targets != null`
  outside the controller (the app bar, the Preferences sheet, Settings, and the shortcuts sheet), true where there are
  screens or windows to offer or where casting is possible. Before iOS 27 `targets` stays null, which would hide Cast
  there.
- `AudienceTarget.Cast(id, name)`, in a list of its own in `AudienceController`, since `onTargetsChanged` replaces the
  whole list each time displays are reported. A Cast target ends with its session alone. iOS's and the web's effects act
  on any target today, and take only `Screen` and `NewWindow` from this step on.
- **The search runs while `AudienceController.isPickerOpen`** is true. What the sheet says of it is an
  `AudienceScreenListing` of the Cast list (`PENDING` while looking, `NOT_PERMITTED` when refused, `LISTED` once
  answered), worded by `unlistedHintOf`: no second signal and no second enum.
- `CastSource` in `:data:source:remote:api`: whether casting is possible, the devices as a `Flow` that searches only
  while collected, the session as another, connect, send, and disconnect. It takes the encoded text, `AudienceFrame`
  being `:presentation:state`'s. Presentation reaches it through a repository and use cases, as it does everything.
- A frame is sent as it changes, only the latest. A message holds 64 KB: the encoded size is checked, and a frame past
  it is sent in parts only if a test on the longest demo song as one page comes near it.
- Tests: the controller's Cast states, a frame's size, and the sheet with fake TVs offscreen.

### 3. The receiver

- **3a. A frame drawn**: sections, chords over lyrics, right to left, and what is not playing dimmed, as Node tests
  beside `app/web`'s over frames the Kotlin tests encode.
- **3b. The fit**, which Node cannot measure, in headless Chrome at 1280 × 720 and 1920 × 1080: for every frame of the
  demo songs, the page is no taller or wider than the screen, since it is never cut short
  (`presentation/feature-audience`).
- **3c. On the TV**: a page of its own path in the web deployment, listening on
  `urn:x-cast:com.pandulapeter.campfire.audience` (declared in `customNamespaces`). Google's framework
  (`cast_receiver_framework.js`) is loaded from Google's address, as it requires. The page shifts by a few pixels now
  and then against burn-in.
- **Registration:** done on 2026-12-24, unpublished: a Custom Receiver, ID `E98FBA19`. Its URL is `/app/?display=cast`
  and has to become the page's before it is published.

### 4. Android

- Play services' `cast-framework` in `:data:source:remote:implementation`, behind the check Google Drive's sign-in makes
  for Play services, with the `OptionsProvider` the manifest must name. Called on the main thread.
- `campfire.cast.appId`, added to `gradle.properties` empty (no TV rows, as the empty Dropbox key leaves Sync
  unconfigured), and set in `local.properties` (the owner's has it) and CI's secrets (`.github/CLAUDE.md`).

### 5. iOS

- Google's Swift package (`google-cast-ios-sdk`; CocoaPods gets nothing after 4.8.6): static or dynamic, by which fits
  beside the static Kotlin framework, and its size. Kotlin cannot see a package Xcode fetches, so a Swift class
  implements the source and is handed in at start, as the external screen's is: the one network code outside
  `:data:source:remote:implementation`.
- `NSLocalNetworkUsageDescription`, in every language, and `NSBonjourServices` with `_googlecast._tcp` and
  `_<APPID>._googlecast._tcp`.
- `IPHONEOS_DEPLOYMENT_TARGET` to 16, with the comments and docs that name 15.3 or iOS 15, only once a release with the
  update check's `minimumOs` (6.3.0) is live on the App Store (`ui/update`).

### 6. Chrome on computers

- The Cast Web Sender SDK, only where `chrome.cast` loads. A page is told only whether there is a TV, never which, so
  the sheet has a single "Chromecast" row there, shown once there is one, and Chrome's own picker opens from it.
  Google's script is loaded as the sheet opens. Phones are left to the app, as the audience's window is.

### With each platform

- Credits: the SDK's terms, and those of what it brings along, under `composeResources/files/licenses` of the shipping
  source sets, `OpenSourceComponents.kt`, and `THIRD_PARTY_SOFTWARE.md`.
- Root `CLAUDE.md` → **Privacy: what reaches the network**: the search on the local network while the sheet is open (and
  Android's own, above), frames sent to the chosen TV, the TV loading the receiver from the web deployment and Google's
  framework, Google's script on the web, and the Swift exception. `presentation/feature-audience/CLAUDE.md`: its last
  bullet.
- Release-time: publishing the receiver in the Cast console, without which only registered devices load it (sender
  details, category, countries, title of 50 characters, description of 80, 512 × 512 icon), and Play's declaration.

## iOS before 27

iOS 27 has an app register for a connected screen (`registerSceneAccessory`); before it, a scene of the external display
role comes unasked. The older way needs a simulator or a device on iOS 26 or earlier to be proven on, so it is not
offered.

## Not in v1

- A title card between songs, per-section slides chosen by tapping, a "next" preview, backgrounds and logos.
- More than one audience screen at a time.

## Never: casting from the desktop app

There is no Cast SDK for it, and speaking the CASTV2 protocol ourselves goes against the
[terms](https://developers.google.com/cast/docs/terms) the registration was made under: no functionality equivalent to
the SDK's APIs (3.2), and no means of casting without the SDK (3.4.2). A desktop user has the web build in Chrome, a
connected screen, or AirPlay from a Mac.
