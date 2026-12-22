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

**Status:** not started. The audience screen itself is built (`presentation/feature-audience`, `ui/audience`): the
performer's page as an `AudienceFrame`, drawn by `AudienceScreen` on another screen of a computer, in a window of the
browser's, on a display connected to an Android device, and, from iOS 27 on, on one connected to an iPhone or iPad. What is
left is Google Cast, the only wireless route from an Android phone without Miracast.

## Decisions

- **Google Cast is wanted** although it costs a $5 developer registration, the sender SDKs (proprietary, like Play's
  in-app updates already are), and a receiver page served over HTTPS: the web build's deployment, so there is still no
  Campfire server.
- **Discovery only on request.** Cast devices are searched for (mDNS on the local network) only while the picker is open or
  a session is live, never in the background. The "Audience screen" switch removes every Cast request with the feature.
- **A frame carries a protocol version** (`AudienceFrames`). The deployed receiver is always the latest build and the phone
  may be older or, on a stale cache, newer: the receiver draws every older version it knows and shows "Update Campfire" for
  a newer one, which nothing says yet.

## Steps

### 1. Spike: how the receiver is drawn

Needs a Chromecast with Google TV (2020) and a Google TV Streamer, or whichever the owner has; a device must be registered by
serial number in the Cast console for development.

- **Receiver: Kotlin/Wasm or plain JS.** Load a throwaway receiver that starts the Cast Application Framework
  (`cast_receiver_framework.js`, which Google requires the page to load from its own address) and a minimal Compose for
  Web page drawing a hard-coded frame. Record whether WasmGC is supported, the time to the first frame, memory, and
  whether a page change animates smoothly at 1080p. If it passes, the receiver is the web build's display mode
  (`?display=`) and the Cast route shares `AudienceScreen`. If not, the receiver is a small HTML/JS page drawing the same
  frame with the DOM (sections, lines, chords over lyrics); `AudienceScreen`'s fit and style rules are then written down
  for both, and a frame test fixture is shared so both render the same frames.
- **iOS: the Cast SDK in this Xcode project.** Which distribution of the Google Cast iOS SDK fits beside the Kotlin
  framework (Swift Package Manager, if offered, over CocoaPods), its size, and the permissions it needs now: Local
  Network with `NSBonjourServices` `_googlecast._tcp` and `_<APPID>._googlecast._tcp`; whether Location is still asked.

The spike ends in a note added here: the receiver verdict, versions, sizes, and times.

### 2. Cast

- **Registration:** a Cast developer account and a Custom Web Receiver app whose URL is the web deployment's
  `/app/?display=cast`. Its ID is `campfire.cast.appId` in `gradle.properties`, empty by default (no Cast route, as the
  empty Dropbox key leaves Sync unconfigured), set in `local.properties` and CI secrets (`.github/CLAUDE.md`).
- **Receiver:** the display mode of the web build (or the JS page, if the spike said so), which also loads the Cast
  Application Framework, listens on `urn:x-cast:com.pandulapeter.campfire.audience`, and keeps the TV awake while a
  sender is connected.
- **Senders** live in `:data:source:remote:implementation`, the module every network call belongs to, behind a
  `CastSource` in `:data:source:remote:api`: discovery as a `Flow` of devices, connect, send a frame, disconnect.
  Android uses Play Services `cast-framework` with its own picker (not the SDK's dialog, so the route picker stays one
  list); iOS the Google Cast SDK. A frame is sent when it changes, throttled to the frame rate of page changes.
- **Chrome on the web** (cheap once the receiver exists): the Cast Web Sender SDK from the same `CastSource` on
  wasmJs, offered only where `chrome.cast` loads.
- Credits: the Cast SDKs' terms under `composeResources/files/licenses` of the shipping source sets,
  `OpenSourceComponents.kt`, and `THIRD_PARTY_SOFTWARE.md`.

### 3. Docs

- Root `CLAUDE.md` → **Privacy: what reaches the network** gains a bullet: Cast discovery on the local network only
  while the picker is open or a session is live, frames sent to the chosen device, and the TV loading the receiver from
  the web deployment and Google's framework; the Features switch removes it.
- Release-time, not part of this plan: the privacy policy, the store listings' feature lists, and the website.

## iOS before 27

iOS 27 has an app register for a connected screen (`registerSceneAccessory`); before it, a scene of the external display
role comes unasked. The older way needs a simulator or a device on iOS 26 or earlier to be proven on, so it is not offered.

## Not in v1

- A title card between songs, per-section slides chosen by tapping, a "next" preview, backgrounds and logos.
- Casting from the desktop JVM app (no Cast SDK; the open CASTV2 protocol would need TLS and mDNS of our own).
- More than one audience screen at a time.
