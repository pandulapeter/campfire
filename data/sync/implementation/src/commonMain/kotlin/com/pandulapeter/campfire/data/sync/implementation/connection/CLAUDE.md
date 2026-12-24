<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# data/sync/connection

- The connected provider is the one the stored credentials name (`SyncProviders.connected`), for restoring, runs, and
  disconnecting alike, never the first that says it is connected; credentials naming a provider the build lacks restore
  nothing. Unreadable credentials are reported against the provider they name when readable, else the first. A consent
  page's answer for a missing provider is dropped with a log line, and the stored connection restored.
- `restore` runs once per view model; finding `Connected` it reads nothing (a running run's marker would read as one to
  take up). It shows the stored account before asking the service, so a slow network never shows disconnected. Refused
  credentials are a `ConnectionFailed` (authorization), nothing deleted and no launch run; credentials unreadable right
  now are a connection failure with the file left alone. A run marker left by a dead process is taken up by the launch
  run, never reported; only the user's Stop in this process is (`wasInterrupted`), and starts nothing. A start carrying
  a consent page's answer shows `Connecting` (and tells the UI, which returns the user to where they tapped Connect)
  before the token exchange; Cancel cancels that exchange and forgets what it stored.
- A previous installation's credentials that could not be forgotten are noted and retried by every `restore` first;
  until then it answers disconnected. A start carrying the answer to a waiting authorization forgets nothing, even if it
  looks like a first launch.
- Backing out of `connect` (Cancel, a closed consent page) returns to the starting state while its credentials are still
  stored: `ConnectionFailed` stays failed, and a `Connected` account (connected again for the permission to make links)
  stays connected, its index kept (`ConnectionBeforeConnecting`).
- `connect` from a stored connection first stops the running run, a waiting one, and the account refresh (after
  remembering the state, so backing out shows what the user saw); backing out asks for a run again. A reconnect whose
  token exchange fails backs out too, keeping the working tokens (a provider stores nothing before the exchange), and so
  does one of a working connection that fails before it (no browser, a refused write, an answer that is none). One
  finished at a later start (web, Android after process death) does the same: the pending authorization says that it is
  a reconnect of a working connection, which that start reads again before the exchange (`StoredConnection`).
- `connect` never throws but cancellation; every exit not ending connected forgets the credentials the authorization
  stored, so an abandoned authorization is never restored next launch.
- `ConnectionFailed.isStored` says whether the next launch would restore the failed connection, which decides what the
  UI offers. A refusal at restore or in a run, and credentials unreadable at restore, are stored (a run finding them
  gone is not); a failure of `connect` or of a consent page's answer asks the provider after its clean up, so a first
  connection is not stored and a reconnect that kept the old tokens is; credentials that cannot be read then count as
  stored too
  (`mayHoldStoredCredentials`), since offering the other service over them would replace them without a disconnect.
- A provider without a redirect signs in through the platform's own accounts (`authorizeNatively`, Google Drive on
  Android): nothing is written down, so nothing outlives the process, and its grant ends in `AuthorizationCompletion`
  like a code, so every rule here holds for it too.
- An authorization ending with another account resets the index and the run steps (`SyncRunStep.forget`) under the run
  lock, as `disconnect` does, and shows the new account inside it. Not covered: the shared links' journal applier and
  sharing actions never take that lock, so one started for the old account a moment before could write into the new
  account's list.
- A run refused by the service (after renewal fails) sets `ConnectionFailed`, not a failed outcome: Disconnect would
  delete the index, Connect keeps it.
- Disconnecting cancels and awaits a running run, deletes the index under the run lock, and shows Disconnected,
  completing regardless of caller cancellation (run in the manager's scope, a move's note included, the caller only
  waiting; a second disconnect waits for the first, `DetachedOperation`); the service is told afterwards, in the
  background, with the token captured before the credentials were forgotten. A new authorization cancels a revocation
  of its own service still going (cut short, the grant stays until removed in the service); another service's goes on.
  A run writes its outcome only into a state still `Connected`.

## The moved library note (`library-moved.json`)

- Written only by a disconnect the user calls a move (`LibraryMove.leaveNote`), before the credentials go, bounded to
  15 s, over whatever note is there; the disconnect goes ahead either way and answers whether it was written. Written
  under the run lock, and the runs asked for meanwhile are dropped before the lock is let go, so that no run reads this
  device's own note as another device's. A plain Disconnect writes nothing: only the user knows the library is going
  elsewhere, and a note left on every disconnect would tell the other devices of a move that never happened.
- Read by `LibraryMovedNotes`, a run step (its timing, the feed's reading of its document, and forgetting with the
  index), downloaded only when the listing names an unread revision. Its `movedAt` is the moving device's clock and only
  shown as a day; nothing is decided by it. Undecodable, or of another `version`, it is no note.
- Dismissing ("Keep syncing here") is per connection: the note's id in the index (`dismissedLibraryMovedNote`), so it
  goes with a disconnect or another account, and a later move's new id shows again. Written under the run lock, the
  notice hidden at once.
- **Arriving from a move**: every disconnect writes whether the connection
  ended in a move or with the notice on screen (`sync-arriving-from-move`, under the run lock); the next connection's
  first completed run takes the note it finds as dismissed (saved into the index through `SyncRunStep.addTo`, since the
  run's own save comes after the step) and crosses the mark off, note or none. No remote write and no clock: a note
  written later shows.
- **Coming back**: a written note's id is kept (`sync-left-move-notes`, the last eight, across connections); a run that
  finds one of them in its folder withdraws it, writing a note with no id (no note to any version) over the revision it
  read, so a newer note another device wrote stays, and only then forgets the id. A failed write is logged and tried
  again by the next run; the step never fails for it.
