/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.audioSession

/** What a holder needs the session for, weakest first: a session with several holders is what the last of theirs asks. */
enum class AudioSessionUse {

    /** Heard whatever the silent switch says, over the user's music rather than instead of it. */
    MIXED_PLAYBACK,

    /** Heard whatever the silent switch says, in place of other apps' audio. */
    PLAYBACK,

    /** The microphone, with sound playing beside it. Only ever asked for once recording is allowed. */
    RECORDING,
}
