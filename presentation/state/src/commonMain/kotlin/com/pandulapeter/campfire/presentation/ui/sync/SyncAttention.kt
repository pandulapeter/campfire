/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncState

/**
 * Whether sync waits for an answer only the user can give: a question about deletions, another device's move to keep
 * syncing despite, or a failed connection whose credentials are still stored. Every automatic run stops at the first and
 * none runs during the last, so edits stay on the device until the answer; the dot it puts on Settings, in the navigation
 * and on its Sync category, is the only sign of it outside the Sync section. A first connection that failed is not one: the
 * user is looking at it, and nothing is stored that would sync.
 */
val SyncState.isWaitingForUser
    get() = when (this) {
        is SyncState.Connected -> lastOutcome is SyncOutcome.DeletionsNeedConfirmation || libraryMovedNotice != null
        is SyncState.ConnectionFailed -> isStored
        SyncState.Disconnected, is SyncState.Connecting -> false
    }
