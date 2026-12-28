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

**Status:** decided and registered, not started; not in the next release. The audience screen itself is built (`presentation/feature-audience`, `ui/audience`): the
performer's page as an `AudienceFrame`, drawn by `AudienceScreen` on another screen of a computer, in a window of the
browser's, on a display connected to an Android device, and, from iOS 27 on, on one connected to an iPhone or iPad. What is
left is Google Cast, the only wireless route from an Android phone without Miracast.

## Decisions

- **Google Cast is wanted** although it costs a $5 developer registration, the sender SDKs (proprietary, like Play's
  in-app updates already are), and a receiver page served over HTTPS: the web build's deployment, so there is still no
  Campfire server.
- **Discovery only on request.** Cast devices are searched for (mDNS on the local network) only once the Cast button is
  tapped, while its dialog is open or a session is live, never in the background or because a song is open.
- **Cast is a row of the audience sheet, never a button in the app bar** (the owner's, 2026-12-28): casting is no
  primary action of song details, and more important ones were kept out of its bar. The "Chromecast" row stands beside
  the other screens with Google's own button in it, there whenever the device is on Wi-Fi rather than only once a TV is
  found, which would need the discovery refused above. While casting, the row names the TV. The "Audience screen" switch
  removes it and every Cast request with the feature.
- **The accepted risk**: the [terms](https://developers.google.com/cast/docs/terms) want the button at the top level (5.1.2)
  and on every page showing content that can be sent (5.1.3), which a sheet does not meet on a plain reading. Google can
  de-register the application for it, which would end casting and nothing else. Should Google object, the fallback is a
  Chromecast switch, off by default, that puts the button in song details' app bar for those who turn it on.
- **Cast devices are chosen in Google's own dialog**, opened by the row: the
  [checklist](https://developers.google.com/cast/docs/design_checklist/cast-button) wants them "never under another dialog,
  menu, or control", so the sheet lists none of them. One audience screen at a time still: starting either route ends the
  other, which also settles a TV that takes both AirPlay and Cast.
- **Cast counts as a route of its own**: where it is the only one (iOS before 27), the audience screen's menu entry, key,
  and switch are there for it, which today go away without a target.
- **The terms also ask for** protection against burn-in, nothing stored on the TV, casting only when asked, working on
  every Cast device, and reasonable compliance with the
  [design checklist](https://developers.google.com/cast/docs/design_checklist), which wants an introduction the first time.
- **Android and iOS, Android first**, on the same receiver. AirPlay takes the audience screen to a TV only from iOS 27 on,
  so Cast is what brings it to the older ones.
- **iOS's minimum goes from 15.3 to 16 in the release that adds Cast**, not before: the SDK needs it, and hardly anyone
  installs Campfire on iOS 15 (App Store Connect, 2026-12-24).
- **A frame carries a protocol version** (`AudienceFrames`). The deployed receiver is always the latest build and the phone
  may be older or, on a stale cache, newer: the receiver draws every older version it knows and shows "Update Campfire" for
  a newer one, which nothing says yet.

## Steps

### 1. Spike: how the receiver is drawn

The owner's Google TV Streamer is registered in the [Cast console](https://cast.google.com/publish) for development, so it
loads unpublished receivers; a factory reset changes its serial number, and it then has to be registered again. The
throwaway page needs an address of its own (HTTP on the local network will do, but not `localhost`): register a second
application, "Campfire Debug", for it, since Google documents edits as taking effect only once an application is published,
and not whether that holds for one never published. The $5 fee was for the account, not per application.

- **Receiver: Kotlin/Wasm or plain JS.** Load a throwaway receiver that starts the Cast Application Framework
  (`cast_receiver_framework.js`, which Google requires the page to load from its own address) and a minimal Compose for
  Web page drawing a hard-coded frame. Record whether WasmGC is supported, the time to the first frame, memory, and
  whether a page change animates smoothly at 1080p. If it passes, the receiver is the web build's display mode
  (`?display=`) and the Cast route shares `AudienceScreen`. If not, the receiver is a small HTML/JS page drawing the same
  frame with the DOM (sections, lines, chords over lyrics); `AudienceScreen`'s fit and style rules are then written down
  for both, and a frame test fixture is shared so both render the same frames. The terms want every Cast device to work,
  so passing on the newest ones alone does not settle it: an old Chromecast without WasmGC would need the JS page.
- **The button without discovery.** That Google's button can stand in the audience sheet, a Compose one, with nothing
  searched for until it is tapped, on Android (the media router) and on iOS (`disableDiscoveryAutostart`, after the first
  launch too).
- **iOS: the Cast SDK in this Xcode project.** Whether the static or the dynamic product of Google's Swift package
  (`google-cast-ios-sdk`; CocoaPods gets no updates after 4.8.6) fits beside the Kotlin framework, and its size.
  Permissions: Local Network (`NSLocalNetworkUsageDescription`) with `NSBonjourServices` `_googlecast._tcp` and
  `_<APPID>._googlecast._tcp`, so the ID goes into the `Info.plist` too; Google's page on permissions names no Location.

The spike ends in a note added here: the receiver verdict, versions, sizes, and times.

### 2. Cast

- **Registration:** done on 2026-12-24, unpublished: a Custom Receiver, ID `E98FBA19`, whose URL is the web deployment's
  `/app/?display=cast` (`display` is the window's language today, which the receiver has to be sent instead). The ID is
  `campfire.cast.appId` in `gradle.properties`, empty by default (no Cast button, as the empty Dropbox key leaves Sync
  unconfigured), set in `local.properties` (the owner's has it already) and CI secrets (`.github/CLAUDE.md`).
- **Receiver:** the display mode of the web build (or the JS page, if the spike said so), which also loads the Cast
  Application Framework, listens on `urn:x-cast:com.pandulapeter.campfire.audience`, and keeps the TV awake while a
  sender is connected.
- **Senders** live in `:data:source:remote:implementation`, the module every network call belongs to, behind a
  `CastSource` in `:data:source:remote:api`: whether casting is possible, the session as a `Flow`, send a frame, and
  disconnect. Finding and choosing a device is the SDK's button and dialog, which the platform's own code hosts. Android
  uses Play Services `cast-framework`, iOS the Google Cast SDK. A frame is sent when it changes, throttled to the frame
  rate of page changes.
- **iOS 16**: `IPHONEOS_DEPLOYMENT_TARGET` in the Xcode project, and the comments and docs that name 15.3 or iOS 15,
  only once a release with the update check's `minimumOs` (6.3.0) is live on the App Store (`ui/update`).
- **Chrome on the web** (cheap once the receiver exists): the Cast Web Sender SDK from the same `CastSource` on
  wasmJs, after Android and iOS, offered only where `chrome.cast` loads (never Safari, Firefox, or a browser on iOS). Its
  script comes from Google, which the Privacy section then names.
- Credits: the Cast SDKs' terms under `composeResources/files/licenses` of the shipping source sets,
  `OpenSourceComponents.kt`, and `THIRD_PARTY_SOFTWARE.md`.

### 3. Docs

- Root `CLAUDE.md` → **Privacy: what reaches the network** gains a bullet: Cast discovery on the local network only
  while Google's dialog is open or a session is live, frames sent to the chosen device, and the TV loading the receiver from
  the web deployment and Google's framework; the Features switch removes it.
- Release-time: **publishing the receiver application** in the Cast console, without which only registered devices can load
  it. It needs the receiver live over HTTPS, the sender details (Android package, App Store and bundle IDs, launch URI,
  website), a category, countries, a title (50 characters), a description (80), and a 512 × 512 icon.
- Release-time, not part of this plan: the privacy policy, the store listings' feature lists, and the website.

## iOS before 27

iOS 27 has an app register for a connected screen (`registerSceneAccessory`); before it, a scene of the external display
role comes unasked. The older way needs a simulator or a device on iOS 26 or earlier to be proven on, so it is not offered.

## Not in v1

- A title card between songs, per-section slides chosen by tapping, a "next" preview, backgrounds and logos.
- More than one audience screen at a time.

## Never: casting from the desktop app

There is no Cast SDK for it, and speaking the CASTV2 protocol ourselves goes against the
[terms](https://developers.google.com/cast/docs/terms) the registration was made under: no functionality equivalent to the
SDK's APIs (3.2), and no means of casting without the SDK (3.4.2). A desktop user has the web build in Chrome, a connected
screen, or AirPlay from a Mac.
