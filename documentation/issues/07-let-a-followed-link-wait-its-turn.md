<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Let a followed link wait for the onboarding and unsaved text

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/state/.../ui/state/following/SharedLinkFollowing.kt`, `presentation/shell/.../ui/FollowedLinks.kt`, `FollowedSongFlowTest.kt` (`tools/screenshots`), `ui/state/following/CLAUDE.md`

**Challenged:** amended — one lookup after the wait in `open`, the constructor limit, callers and deadlocks checked, the `commonTest` dropped.

## Problem

`SharedLinkFollowing.open` and `.follow` call `openLibraryItem(item)` as soon as the item is in the lists. An import
waits for its turn first (`ImportReportState.awaitNothingInTheWay`: no dialog, no editor with unsaved text, no
onboarding). A link to something followed already, opened during the onboarding of a restored device or over an editor
with unsaved text, is refused by the navigator or lands under what is on screen, and is then lost: nothing opens once
the way is clear.

## Fix

`awaitNothingInTheWay: suspend () -> Unit` is passed in (`importReportState::awaitNothingInTheWay`).

- `open`: where the link is followed, wait **before** the one `awaitItem`, so that what is opened is what the lists hold
  by then. Gone meanwhile, the import follows, as for a link not followed. The check for a newer version and the message
  come after, as now. A link not followed goes to its import at once, whose own report waits, and which the onboarding
  names.
- `follow`: the failure is said at once, as now; otherwise wait, then `awaitItem(link)?.let(openLibraryItem)`.

The constructor is at its limit of 12 parameters, so `links` goes: the followed keys are in `userPreferences`, which
`open` reads them from already, and `unfollowableKeys` combines that with `shares`.

Checked: nothing the wait is for needs the `Deferred`. The held link's question launches `follow` and closes itself in
the same press. `CampfireApp` (Android, desktop, web, iOS links), pastes, and drops ignore the `Deferred`; only the iOS
share inbox awaits it, which then keeps the share, and holds back the ones after it, until the link has opened, as it
does for a waiting import. Two links waiting open one after the other, the later on top, as without a wait. Read only
mode changes nothing. The onboarding neither names a followed link nor hands over to it, so the song slides in after
its last page: accepted, since a first run that already follows something is rare.

## Tests

In `FollowedSongFlowTest`: a followed song's link opened over an editor with unsaved text leaves the editor on top and its
`Deferred` open, and opens the song once the text is saved and the editor left; and one opened under a dialog opens
once that is closed.
