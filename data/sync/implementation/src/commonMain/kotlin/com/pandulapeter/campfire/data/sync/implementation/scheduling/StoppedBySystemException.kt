/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.scheduling

import kotlinx.coroutines.CancellationException

/**
 * What a run is cancelled with when the platform ends the time it gave the app in the background, rather than the user
 * stopping it: [SyncRunner] then records no outcome instead of [com.pandulapeter.campfire.data.model.sync.SyncOutcome.Interrupted],
 * so the status does not claim the user stopped anything and coming back to the front takes the run up again. A job
 * cancelled with a [CancellationException] hands that same instance to every suspension point and child inside it.
 */
internal class StoppedBySystemException : CancellationException("Sync stopped by the system")
