<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Ask again, once, for a web app file whose download went silent

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** web
**Files:** `app/web/src/wasmJsMain/resources/index.html`, `app/web/tests/offline.test.cjs`, `app/web/CLAUDE.md` (the
sentence on what is retried).

**Decision awaited:** whether a stalled download is retried at all (see Fix); the code's own comment says no.

## Problem

Reviewed at `5c7fcc1c71`. A download that stops arriving for `STALL_TIMEOUT` (15 s) is aborted, and an abort is final:

```js
function retryDelay(failures, status) {
    var isPassing = status === 0 || status === 429 || status >= 500;
    return isPassing && failures <= RETRY_DELAYS.length ? RETRY_DELAYS[failures - 1] : null;
}
…
// fetch() and a body cut short report a broken connection as a TypeError, and an abort as another error.
var status = error.status || (error instanceof TypeError ? 0 : null);
```

(`retryDelay`'s KDoc: "null for everything that would only fail the same way again: silence, or content that is not
the build's".) On a phone a connection going silent (a handover, a tunnel, a dead flow) is the commonest failure, and a
new request on a new connection is what usually cures it, yet only a broken connection or a 429/5xx gets the two
retries. Live run, first visit, the 22.7 MB binary stalled mid-body: the bar froze at 63 %, the download was given up
at 15 s with what had arrived thrown away, the start from the network then stalled the same way, and "This is taking
longer than usual." with Try again came 47 s after navigation. Try again reloads and starts the download from zero.

## Fix

Options:

- **A (recommended):** a stall is retried **once**, at once: `giveUpWhenStalled` marks its abort (a flag on the
  closure that `fetchOnce`'s rejection carries, for example `error.isStalled = true`), `fetchChecked` passes a status
  of its own for it (say `-1`) and `retryDelay(failures, -1)` answers `0` for `failures === 1` and `null` after. One
  more 15 s wait at worst, so a launch with a kept build is held at most 15 s longer by an update's download (the
  settled "launch holding for a download with a kept build" grows by that much).
- B: leave it: silence is final, as the comment says, and the user's way out is Try again after 47 s.

Keep the retried attempt's bytes out of the bar as a broken download's are (`received -= length`). Update
`retryDelay`'s KDoc and the sentence in `app/web/CLAUDE.md` that lists what is retried.

## Tests

`offline.test.cjs` tests `retryDelay` as a pure helper: add that a stall's status is retried at once the first time
and given up the second, and that 404 and a digest mismatch stay final. The stall path itself (`fetchOnce`) is in a
script the Node tests do not load; none is added for it.
