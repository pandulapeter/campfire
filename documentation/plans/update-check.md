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

**Status:** not started. Every native build learns once per launch whether a newer version is out for its platform, and
says so; the same request is counted, by country, platform, and version, as Campfire's only usage statistic of its own.

## Why

Linux has no updater at all, and the stores' own updates are unreliable in practice: people run old versions for months
without knowing. The web app already asks its deployment which build is current on every launch (`app/web`), and that
request is how the stats dashboard counts web launches; this gives every native build the same.

**This is telemetry, and it is said so.** The privacy policy's "no analytics" sentence goes; in its place one paragraph
naming exactly what the request carries. Nothing else is ever added to it.

## The request

`GET https://campfire-songbook.com/latest/<platform>.json?from=<versionName>`, once per launch, after the app is on
screen (`LaunchState.isAppOnScreen`), from `:data:source:remote:implementation` like every other request.

- `<platform>`: `android`, `ios`, `macos`, `windows`, `linux`. The web build keeps its own `build.json`, unchanged.
- It carries the platform (the path), the version (the query), and what any request carries (the address, from which
  Cloudflare names the country). **No identifier, no device model, no OS version, no settings, nothing of the library.**
- The answer is `{"version": "5.9.0", "url": "<the store page or the release>"}`. A failure, a timeout, or an answer that
  does not parse is silence: no retry, no message, a breadcrumb.
- Debug builds send nothing (they are apps of their own and would count the owner).
- **A Settings → Features switch in the Online group, "Update check"**, on by default, removes the request, as the other
  Online switches remove theirs.

## The files

Static files on the website (GitHub Pages behind Cloudflare: no Worker, no server), one per platform, so each says the
version its own channel serves **now**: the App Store's review and Play's staged rollout mean one release goes live on
each platform on a different day, and a message for a version the store does not have yet would send people to nothing.

- Written by a scheduled workflow in this repository (hourly), which asks each channel what it serves: the iTunes lookup
  endpoint for iOS and macOS, the Play Developer API's production track, the Microsoft Store's submission API, GitHub's
  latest release for Linux. It commits to `campfire-website` only when a file changes, with the token `publish-web.yml`
  already uses.
- **Spike first:** whether each channel's live version can be read with keys CI already has (`.github/CLAUDE.md` lists
  them). A channel that cannot be read is written by its publish workflow instead, at the end of the run, accepting a
  message a day early.

## The message

- A newer version than the running one (by `versionName`, compared numerically) shows a dismissible banner, once per
  version: "Campfire 5.9.0 is out", with Update opening the answer's `url` (the store page, or the GitHub release on
  Linux). Dismissed, that version is never mentioned again; the next one is.
- **Android keeps Play's in-app updates** (`ui/update`); the banner is shown there only when Play's check answered with
  an error (a build Play did not install), so one update is never offered twice. iOS, macOS, and Windows open their
  store's page; the App Store allows that.
- Lives beside the Play gate in `ui/update`, whose `CLAUDE.md` ("No other platform has this") is rewritten.

## Counting

The stats repository (`~/Projects/CampfireStats`) already reads Cloudflare's `httpRequestsAdaptiveGroups` for the web
app's path; it reads `/latest/*` the same way, grouped by `clientCountryName`, the path, and the query.

- **Spike first:** that the free plan returns `clientRequestQuery` as a dimension. If not, the version moves into the
  path (`/latest/<platform>/<version>.json`, every live version's file written by the workflow above).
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

1. Spikes: the channels' live versions, and Cloudflare's query dimension.
2. The workflow and the files on the website, before any build asks for them.
3. The request, the switch, and the banner, with tests of the comparison, the once-per-version rule, and the Android
   rule.
4. The stats repository's reading and dashboard rows.
5. The privacy policy and the stores' forms, with the release that ships step 3.
