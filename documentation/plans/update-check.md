<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the update check

**Status:** steps 1 to 3 done: the files, and in the apps the request, the Update check switch, and the prompt
(`ui/update/CLAUDE.md`). The web build sends none: its own `build.json` check asks `app/daily/build.json` instead on its
first launch of each UTC day per browser profile, which is what is counted for it (`app/web/CLAUDE.md`). Every native
build learns once per UTC day whether a newer version is out for its platform, and says so; the same request is
counted, by country, platform, and version, as Campfire's only usage statistic of its own.

## Why

Linux has no updater at all, and the stores' own updates are unreliable in practice: people run old versions for months
without knowing. The web app already asks its deployment which build is current on every launch (`app/web`), and that
request is how the stats dashboard counts web launches; this gives every native build the same.

**This is telemetry, and it is said so.** The privacy policy's "no analytics" sentence goes; in its place one paragraph
naming exactly what the request carries. Nothing else is ever added to it.

## The request

`GET https://campfire-songbook.com/latest/<platform>/<versionName>.json`, once per launch, after the app is on
screen (`LaunchState.isAppOnScreen`), from `:data:source:remote:implementation` like every other request.

- `<platform>`: `android`, `ios`, `macos`, `windows`, `linux`. The web build keeps its own `build.json`, asked as
  `daily/build.json` on its first launch of each UTC day (`app/web/CLAUDE.md`).
- It carries the platform and the version (both in the path), and what any request carries (the address, from which
  Cloudflare names the country). **No identifier, no device model, no OS version, no settings, nothing of the library.**
- The answer is the platform's entry, `{"version": "5.9.0"}`. A failure, a timeout, or an answer that
  does not parse is silence: no retry, no message, a breadcrumb.
- Debug builds send nothing (they are apps of their own and would count the owner), and neither does a launch a
  script marks as automated, release builds included (`ui/update/CLAUDE.md`); the web asks its daily copy only from
  the website's own origin.
- **A Settings → Features switch in the Online group, "Update check"**, on by default, removes the request, as the other
  Online switches remove theirs.

## The files (done)

Static files on the website (GitHub Pages behind Cloudflare: no Worker, no server), saying per platform the version its
own channel serves **now**: the App Store's review and Play's staged rollout mean one release goes live on each platform
on a different day, and a message for a version the store does not have yet would send people to nothing.

- `latest/versions.json` (`{"android": {"version": "5.8.1"}, "ios": …, "macos": …, "windows": …, "linux": …, "web": …}`)
  is written by `live-versions.yml` (hourly), which asks each channel with keys CI already has; the web's entry by
  `publish-web.yml` as it deploys (`.github/CLAUDE.md`). A channel that cannot be read keeps its entry.
- The same workflow writes `latest/<platform>/<versionName>.json`, the platform's entry, for every platform but the web
  and every tag from 5.0.0 on, so a build asks under its own version. Only `latest/` is written; the website's download
  buttons fetch `versions.json` at runtime and show the same versions.

## The message

- A newer version than the running one (by `versionName`, compared numerically) shows a dismissible banner, once per
  version: "Campfire 5.9.0 is out", with Update opening the platform's store page (the GitHub release on Linux), which
  the app names itself. Dismissed, that version is never mentioned again; the next one is.
- **Android keeps Play's in-app updates** (`ui/update`); the banner is shown there only when Play's check answered with
  an error (a build Play did not install), so one update is never offered twice. iOS, macOS, and Windows open their
  store's page; the App Store allows that.
- Lives beside the Play gate in `ui/update`, whose `CLAUDE.md` ("No other platform has this") is rewritten.

## Counting

The stats repository (`~/Projects/CampfireStats`) already reads Cloudflare's `httpRequestsAdaptiveGroups` for the web
app's path; it reads `/latest/<platform>/*` the same way, grouped by `clientCountryName` and `clientRequestPath`, which
names both the platform and the version. (Cloudflare's docs do not confirm `clientRequestQuery` there, hence the version
in the path.)

- **Requests stay apart**: the website only ever requests `/latest/versions.json`, the apps only ever
  `/latest/<platform>/<versionName>.json`, so the dashboard counts only the per-platform paths and never a page view.
- Counts are launches, not people, and sampled ("some days are estimates", as the web's already are). The dashboard
  gains launches per day by platform, by country, and by version, for every platform.

## What else changes

- The root `CLAUDE.md`'s privacy list gains the request; `ui/update/CLAUDE.md` and `ui/screens/settings/CLAUDE.md`
  describe it; breadcrumbs for checked, newer, dismissed, opened, and failed.
- Strings in every language (the banner, the switch and its description).
- **Owner steps, at release:** the privacy policy (the "no analytics" sentence, and a section of its own), the App
  Store's privacy label ("Usage Data", not linked to you, not used for tracking), Play's Data safety form, and the
  `cloudflare-proxy-stays-on` and `campfire-stats-repo` memories, which say nothing in the apps counts usage.

## Steps

1. ~~Spikes: the channels' live versions, and Cloudflare's query dimension.~~ Done.
2. ~~The workflow and the files on the website, before any build asks for them.~~ Done.
3. ~~The request, the switch, and the banner, with tests of the comparison, the once-per-version rule, and the Android
   rule.~~ Done: once per UTC day per installation rather than per launch, the banner the flexible update's dialog.
4. The stats repository's reading and dashboard rows.
5. The privacy policy and the stores' forms, with the release that ships step 3.
