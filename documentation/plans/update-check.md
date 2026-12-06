<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: rolling out the update check (by hand)

**Status:** built, shipping with 5.8.2. The design is in `ui/update/CLAUDE.md`, `app/web/CLAUDE.md`, and
`.github/CLAUDE.md` (`live-versions.yml`). What is left is the owner's, after the GitHub release is published and the
website's commits are pushed (the privacy policy must go live with the release, not before). Delete this plan and its
roadmap entry once every step is done.

## Right after the release

1. **Start `live-versions.yml` by hand** (Actions → Live versions → Run workflow) and check it ends green. Red names the
   channel: Play (the service account's edit permission), Microsoft Store (the `microsoft-store` environment's OIDC
   sign-in), App Store Connect (the key). A channel still in review (App Store, Mac App Store) keeps 5.8.1 until it is
   `READY_FOR_SALE`; that is correct, not a failure.
2. **Check the files**: https://campfire-songbook.com/latest/versions.json lists android, ios, macos, windows, linux,
   and web, and https://campfire-songbook.com/latest/linux/5.8.2.json answers. The home page's download buttons show
   the six versions (a hard reload; Cloudflare and GitHub Pages cache for about ten minutes).
3. **Check the web app counts**: https://campfire-songbook.com/app/daily/build.json answers (the same as
   `app/build.json`).

## The stores' privacy forms

The listings and the App Store review notes go out with the release by themselves; these two forms do not.

4. **App Store Connect → Campfire → App Privacy** (one label for iPhone, iPad, and Mac): Data Not Collected becomes
   **Usage Data → Product Interaction**: not linked to the user's identity, not used for tracking, purposes Analytics
   and App Functionality. Publish it (no new version needed). The app's `PrivacyInfo.xcprivacy` declares the same
   (`NSPrivacyCollectedDataTypeProductInteraction`), shipped with the build.
5. **Play Console → App content → Data safety**: data is collected: **App activity → App interactions**, not shared,
   encrypted in transit, purposes Analytics and App functionality, optional (Settings → Features → Update check). No
   account, so no deletion request applies. Submit it.
6. **Microsoft Partner Center**: nothing to change beyond the privacy policy URL being set (it is).

## The dashboard

7. **Push CampfireStats and run `collect.yml` by hand.** The "Cloudflare update checks" source must say up to date. A
   failure quotes Cloudflare: `clientRequestPath_like`, `limit: 5000`, or the `clientAsn` dimension refused on the
   free plan; hand the message to Claude (the fix is a query per platform, a lower limit, or dropping the network
   filter).
8. **The day after the release**: the first full UTC day shows daily active devices per platform and country. Compare
   them with the stores' figures for plausibility; Apple's "App Store usage" is the closest. A platform at zero while
   its store shows installs of 5.8.2 means its requests are not arriving: check Cloudflare's dashboard (Analytics →
   Traffic, path `/latest/`) and tell Claude.

## Later

9. **Before 5.8.3's release**, check the prompt once on a real device: a 5.8.2 build sees "Campfire 5.8.3 is out" once
   5.8.3 is live in its store (Update opens the store; Later never shows that version again).
