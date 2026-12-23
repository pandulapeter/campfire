<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: registering Campfire with Google Cast

**Status:** not started. For an agent guiding the owner through it live. It takes a one-time $5 and gives a Cast
**application ID** and a TV allowed to load an unpublished receiver, which the
[Chromecast plan](audience-screen.md) needs from its spike on. No code changes here.

Facts are from Google's pages listed at the end, read 2026-12-23. The console is behind a sign-in and was not seen: its
labels below are the documentation's, so follow the screen where it differs and correct this file.

## Who does what

Only the owner signs in, accepts Google's terms, types contact, account, and payment details, and pays. The agent never
enters or asks to be told any of these, and never presses the button that accepts or pays. It explains each page, gives
the values under "Choices", and checks the result with the owner.

At hand: a computer with Chrome, a payment method Google Payments takes, a phone number for the account's contact
details, and the Cast device, set up on the same Wi-Fi as the computer.

## Before paying

The fee is not refundable, so say these first, and stop if the owner would rather settle them:

- **[The SDK's terms](https://developers.google.com/cast/docs/terms) ask for things the Audience screen does not do
  today**: Google's Cast button at the top level, never in a dropdown (5.1.2), on every page whose content can be cast
  (5.1.3). The audience screen is opened from song details' overflow menu. The Chromecast plan lists what else they ask.
- **The Cast SDK needs iOS 16**; the app still runs on 15.3.

## Choices

| Choice | Recommendation | Why |
| --- | --- | --- |
| Google account | The one that owns the Play Console, if it will be kept for good; never a sync test account | The account's address can never be changed |
| Receiver type | Custom Receiver | The styled and default ones only play media |
| Name | `Campfire` | Shown on the TV while the receiver loads |
| Receiver URL | `https://campfire-songbook.com/app/?display=cast` | The Chromecast plan's address, HTTPS as publishing needs |
| Supports relay casting | Off | It lets senders on another network cast; Campfire's stay on the same Wi-Fi |
| Supports casting to audio-only devices | Off | There is nothing to hear |
| Guest mode | Off, if a field for it is still there | Google removed the feature in July 2023 |
| Published | No | Only registered devices can load it, and there is nothing to load yet |

## Steps

1. **Create the developer account** (owner): sign in with the chosen account at <https://cast.google.com/publish>, accept
   the terms, pay the $5, and fill in the contact details. *Worked when* the console shows its Overview page with
   **Add New Application**. Google says processing can take up to 48 hours: if the console is not open yet, stop here,
   note it in the status above, and go on another day. Never pay twice.
2. **Register the application**: Overview → **Add New Application** → **Custom Receiver**, fill in the choices above, and
   **Save**. *Worked when* the page shows the application ID, name, type, and status. Copy the ID, then **Done**. If the
   URL is refused for its query, stop: the receiver then needs a path of its own, which is the Chromecast plan's to change.
3. **Find the device's serial number**: open the console in Chrome on the computer and cast that tab to the device
   (Chrome's menu → Cast). The TV shows the number and reads it aloud, which tells 0 from O. On Google TV and Android TV
   use this software (Cast) number, not one printed on the device; it is also in the Cast settings once developer mode is on.
4. **Register the device**: Overview or Devices → **Add New Device**, the serial number, and a description that is only a
   label ("Living room TV"). Google may tie the number to the account, and the device is then for development only, not
   to be made available to third parties (terms, 3.5).
5. **Wait 15 minutes**, until the device's status reads **Ready for Testing**.
6. **Restart the device** by unplugging its power and plugging it in again; standby is not a restart. A factory reset
   later changes the software serial number, and the device has to be registered again.

## Where the ID goes

`campfire.cast.appId`, **which does not exist in the code yet**: nothing reads it, and the Chromecast plan adds it with its
empty default. Until then the agent puts `campfire.cast.appId=<ID>` in the main checkout's `local.properties` (never
committed), where it does nothing. The CI secret is added with the workflows that read it. The ID is no secret in itself,
being in every shipped app, and the console always shows it.

## What waits for a receiver

Everything above can be done before one is deployed: no page says that the URL is checked on saving. What cannot:

- **Proof that the ID works.** The website's build has no display mode yet, so today the address would open the app itself.
  The first proof is the spike's page on the TV.
- **Publishing**, which every user's TV needs: see the Chromecast plan's step 3.

The spike's throwaway page needs an address of its own (HTTP on the local network will do, but not `localhost`). Register
a second application, "Campfire Debug", for it then: the documentation says that edits take effect only once an application
is published, and not whether that holds for one never published. The fee is for the account, not per application.

## Done when

The ID is in `local.properties` and the device reads "Ready for Testing" and has been restarted. Then remove this plan and
its roadmap entry, and in the Chromecast plan replace the links here with "registered", and with the device's model.

## Not confirmed

What the console looks like now, whether it accepts a query in the URL or checks the page, whether two applications have
any limit, and which payment methods and countries the signup takes.

## Sources

Read 2026-12-23:

- [Registration](https://developers.google.com/cast/docs/registration) (updated 2026-12-14): the fields, devices, serial
  numbers, the wait, the restart, publishing, and the account's fixed address.
- [Cast developer help](https://support.google.com/cast-developer/answer/4512496): the signup, the fee, and the 48 hours.
- [Additional Developer Terms](https://developers.google.com/cast/docs/terms) and the
  [design checklist](https://developers.google.com/cast/docs/design_checklist) they refer to.
- [Design checklist changelog](https://developers.google.com/cast/docs/design_checklist/changelog): guest mode's removal.
- [Receiver codelab](https://developers.google.com/cast/codelabs/cast-receiver): working with an unpublished application.
- [iOS sender setup](https://developers.google.com/cast/docs/ios_sender): iOS 16 and Swift Package Manager.
