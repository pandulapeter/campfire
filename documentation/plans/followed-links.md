<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: following a shared link

**Status:** not started; the update checks are measured (below). The recipient of a shared setlist or song may follow
its link instead of importing it: the sender's later changes then arrive by themselves, the item is marked and cannot be
edited, and a copy of it can be saved to the library. The sender sees what they share and that it stays current. `ui/`
is the `com.pandulapeter.campfire.presentation.ui` package, in whichever `:presentation` module holds it.

## Decisions

- **Followed content is not library content.** Each followed link is kept as the zip it arrived as, one file in a
  `followed/` folder beside `library/`, named by a hash of the link's `importKey`. An update replaces that one file, so
  it is whole or not at all. Sync, the deletion guard, exports, the picture prune, and the import's duplicate check read
  `library/` and never see it.
  - Rejected: library files with a read only mark. It would need no second source, but two devices taking different
    versions would make ` (2)` conflict copies, songs the sender removes would count against the deletion guard, a song
    the recipient already owns could be overwritten, and older versions would edit the files.
- **One repository, one collection.** `FollowedRepository` reads the bundles; `ScreenData` gets a `followed` collection
  beside its songs and setlists, which only the songs list, the setlists screen, and song details read, so the library's
  own counts, tag sheet, and exports stay the library's. Nothing followed enters `SongRepository` or
  `SetlistRepository`. On screen a song is keyed `followed:<key>/<file name>`, as the import preview's songs are keyed
  `import-preview:…`; storage refuses a `/` in a name (`isValidFileName`), so a key that leaks into a library write
  throws, never writes.
- **Read only means the content.** The key, tempo, and capo stay the reader's to change, kept in the link's own record
  on the device: not in the per-song preference maps, which sync empties of names the library does not hold
  (`MergedFolderDocument`), and which a song opened from a setlist never reads. Each remembers the sender's value it was
  set over and gives way once the sender changes that value, so a new key for the band reaches everybody.
- **Follow is a button beside Import**, not a switch that changes what the review means. Import is as today; Follow
  takes the whole link, with no ticks and no name conflicts. It is still pressed on the review, so nothing unseen is
  taken.
- **No account, no server, no switch in Settings.** Following is chosen per link, and Unfollow ends its requests.
- **"Followed" and "No longer updated" are marks the app works out, shown as tags, never written as one.** A `{tag}` in
  the file would travel with every export and copy, and could be typed by hand or clash with a tag of that name. They
  are values of the tag filter's group, as "No tags" is (`Tag.NONE`), but first in it, with an icon of their own.
- **What the sender removes goes; what the sender can no longer send stays.** A song taken out of a followed setlist
  leaves the recipient's songs with it, silently: it was there only as part of that setlist, and keeping it would fill
  the list with leftovers nobody chose. A link that no longer works removes nothing: its setlist and songs keep their
  last version and change their mark to "No longer updated". Only Unfollow, which asks first, removes those.
- **A followed bundle makes no other request**: a picture named by its web address is not downloaded, and a cover only
  as covers are for any song on screen. The copy already carries the sender's own pictures.

## Update checks (measured 2026-12-22)

| Where | Request | Unchanged costs |
|---|---|---|
| Dropbox, native | the download with `If-None-Match` | a 304 with no body |
| Dropbox, web | the plain download: CORS refuses `If-None-Match` and hides `ETag`, but the browser's cache revalidates by itself | a 304 on the network (headless Chrome); the app gets the cached bytes and compares their hash |
| Google Drive | `files/<id>?fields=md5Checksum,headRevisionId,size` with the links API key, CORS allowed | under 1 KB |

- Not measured: Safari's and Firefox's caches, a bundle too large for a browser to cache, and the ETag of a copy
  Campfire itself updates in place. Step 1 settles them.
- **One rule**: a link is checked when the app comes to the front, when its item is opened, and every five minutes while
  that item is on screen (a rehearsal), never more than once a minute (Dropbox's own `max-age`). Nothing runs in the
  background. A few links are asked at once; a 429 or a 5xx waits for the next occasion.
- **Scaling**: no Campfire server, and the traffic of each link is its sender's, spent only on real changes. The one
  shared limit is the quota of the Google project whose key every Drive link uses: check it in the Cloud console before
  release.

## The recipient's side

- **Setlists screen**: a followed setlist is listed among the others, with a "Followed" icon where the archive icon
  goes. Its menu holds Save a copy, Share, and Unfollow. Share offers the sender's own link, PDF, and files, never a new
  link.
- **Songs screen**: every followed song is listed among the others, whether it came by itself or in a setlist, with the
  mark first among its tags. The filter offers "Followed" and "No longer updated" first, each only while a song has it;
  they combine with other tags as tags do. A song has one of the two, never both.
  - A song in two followed links in the same version is listed once, and stays until neither holds it; it is "Followed"
    while either link works. One the library itself holds in the same version is listed as the library's own, unmarked.
    Different versions are all listed.
  - Followed songs take part in the search and the random picks, not in selection mode, the song picker, or the tag
    sheet, which all write.
- **Song details** reuses read only mode's hiding of every edit action, for that song alone.
- **Save a copy** goes through the ordinary import of the same zip, so names, conflicts, and pictures follow its rules.
- **Nothing changes under the reader**: while a song of a followed link is open, a new version of that link is
  downloaded but put in place only once song details is left, so a song changed, moved, or taken out by the sender stays
  readable to the end, and so does the setlist being paged through. An app ended meanwhile puts it in place at its next
  start. A setlist on screen changes in place.
- **The states said**, in one line under the title: when it was last updated; "No longer updated" (403 or 404, which
  goes on being checked once a day, since it may be a service's traffic limit, and is said only once a second check at
  least a day later fails too; a link that answers again is "Followed" again); "Update Campfire" for a copy only a newer
  version reads. The last good version is shown in each.
- The sender's archiving does not hide a followed setlist.

## The sender's side

What works already: every library edit starts a sync run a second later, whose last step rebuilds each shared copy whose
songs, setlist, or pictures changed, and uploads it in place under the same link. Reordering, adding and removing songs,
the setlist's keys, capos, and tempos, and edits to any song it names all reach the copy. What to add:

- **A mark on what is shared**: a link icon on a shared setlist's header and a shared song's row, from the shares list
  already loaded (`isShared`, `ui/sync`). Nothing for a song merely named by a shared setlist.
- **The link screen says what happens**: "Changes you make reach everyone who follows this link", in place of "copies
  already imported stay as they are", and a status line from states that exist: up to date, updating, waiting for a
  connection, sync needs attention (with a way to it), too large to update, or no longer in the library.
- **Disconnect says that shared links stop updating**, where today it says only that they keep working.
- **A shared song's own key**: the transposition, tempo, and capo set for a song in the library live in the preferences,
  so its link never carries them (a setlist's do travel). The link screen says so while there are any, with Move to song
  file beside it, rather than writing the file unasked.
- No count of followers: neither service tells, and nothing of ours may.

## Steps

Each lands on its own, with its tests, and leaves the app releasable: the sender's side is useful by itself, and Follow
is offered only from step 4.

1. **Spike**: with the test accounts, change a shared setlist and watch the ETag, the 304, and Drive's checksum change,
   the web build in Safari and Firefox included. A browser that revalidates nothing checks a link only when it is
   opened.
2. **The sender's side**, as above.
3. **Data**: a conditional download in `ImportDownloadRemoteSource` (unchanged, a new version, gone, unreachable), the
   `followed/` storage on every platform, and `FollowedRepository` over the zip reader of `:data:formats`, bounded by
   `ImportLimits`. The list of links (payload, title, validator, last update, own keys) is in `preferences.json` on the
   device. The system backup copies that list and not the zips, which are downloaded again.
4. **Followed setlists**: the Follow button, the setlists screen, their songs in the songs list with the marks and
   filters, song details, pictures and attachments out of the zip, Save a copy, Unfollow, the states, and the checks.
5. **The reader's own key, tempo, and capo.**
6. **Followed songs**: the Follow button for a link to one song, everything else being there from step 4.
7. **The list on all of the user's devices**: a document of its own in the cloud folder, holding only links; every
   device downloads the bundles itself. Until then each device follows for itself.

Step 4 also rewrites what the root `CLAUDE.md` says of shared links (Privacy's "keeping nothing beyond the import") and
`data/CLAUDE.md`'s library layout.

## Tests

- The conditional download against recorded answers of both services; a replaced, cut off, oversized, or newer zip
  leaves the last good one.
- The check rule on a test clock: never twice a minute, nothing in the background, a dead link once a day.
- `SyncSimulationTest`'s shared links gain a follower who, once everything has settled, holds what the sender has.
- A song taken out by the sender: gone from the songs list, kept while open and while another followed link holds it. A
  dead link: marked after the second day, unmarked once it answers.
- UI tests: follow, an update arriving with the setlist on screen and with a song on screen, save a copy, unfollow, and
  that no edit action is offered.

## Left out

Editing together (a second sync path), notifications, home screen widgets, adding a followed song to an own setlist
without saving a copy, following the website's own links, and turning past imports into followed ones: opening the link
again offers Follow.
