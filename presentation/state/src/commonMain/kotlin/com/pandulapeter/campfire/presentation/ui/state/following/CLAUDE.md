<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# ui/state/following (followed shared links)

- **Followed content is never library content**: a link's copy is one zip in `followed/`, read in place through
  `FollowedRepository`. A library file with a read only mark was rejected: devices taking different versions would make
  ` (2)` copies, a song the sender removes would count against the deletion guard, and a song the reader owns could be
  overwritten.
- **A followed name (`followed:<key>/<file name>`) must never be written** into a setlist, the per-song preference maps,
  or anything synced. Storage refuses it as a file name, but those take any string, so not offering the action is the
  only guard: a new action on a song or setlist asks `FollowedName.isFollowed` first. `LibraryState.setlists` and
  `allSongs` stay the library's alone.
- **Read only means the content.** Key, tempo, capo, scrolling speed, accents, and folded sections stay the reader's, in
  the link's own record. A key, tempo, or capo gives way once the sender changes the value it was set over
  (`FollowedOverride.over`), so a new key for the band reaches everybody.
- **Nothing changes under the reader**: a link is held while any song details in the back stack shows a song of it, and
  until the popped screen has slid away. A setlist on the setlists screen changes in place.
- **What the sender removes goes, silently; what the sender can no longer send stays**, marked "No longer updated" only
  once a second check at least a day later fails too (a service refuses a busy link for a while). Only Unfollow and
  Delete library remove a link.
- **"Followed" and "No longer updated" are marks the app works out**, never a `{tag}`, which would travel with every copy.
- **A followed setlist goes only as a whole**: none of its songs is removed, moved, or deleted alone, and where a song of
  the library offers Delete, one of its songs offers Unfollow setlist, whose question names the setlist.
- A link opened again asks again: Follow in the review where something in it is new, and otherwise a question over the
  library's own copy (never a message that leaves by itself), until it is followed. From then on it only opens, with no
  question in the way: a message offers Save a copy, where the library has nothing of the same name. What it opens waits
  for its turn as an import does (`awaitNothingInTheWay`), or it would be lost under the onboarding or unsaved text.
- Checks run only in front: on coming to the front, on opening the item, and every five minutes while it is shown, never
  twice within a minute. A followed copy makes no other request: its pictures named by an address are not downloaded.
- The list of links is the same on all of the user's devices once sync is on (`data/sync/implementation`, `followed/`);
  the content is downloaded by each, only in front.
- Follow is chosen per link, so it has no switch in Settings, and the user's own shares and the website's links offer
  none. A followed item is passed on by its sender's own link, never a new one.
