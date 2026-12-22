/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.haveSharedCopiesFailed
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncState

/** Whether a shared link carries what the library holds, as its screen says it, see [linkStatusOf]. */
internal enum class LinkStatus {

    /** The item left the library, and the link goes on giving its last version. */
    ORPHANED,

    /** The latest version does not fit, and the link goes on giving the last one that did. */
    TOO_LARGE,

    UPDATING,

    WAITING_FOR_CONNECTION,

    /** Sync stopped, or could not move something the link carries: the Library tab of Settings says what. */
    NEEDS_ATTENTION,

    UP_TO_DATE,
}

/**
 * Whether the copy behind [share] is current, from what the account's list and the last run say: the copies are brought
 * up to date by a run's last step, so only a run that got there and moved every file of the item ([fileNames], a
 * setlist's songs included) left it so. An edit of the last second, whose run has not started, reads as up to date.
 */
internal fun linkStatusOf(share: Share, syncState: SyncState.Connected, fileNames: List<String>): LinkStatus {
    if (share.state == ShareState.ORPHANED) return LinkStatus.ORPHANED
    if (share.state == ShareState.TOO_LARGE) return LinkStatus.TOO_LARGE
    if (syncState.isSyncing) return LinkStatus.UPDATING
    return when (val outcome = syncState.lastOutcome) {
        null -> LinkStatus.UPDATING
        is SyncOutcome.Failure -> if (outcome.reason == SyncFailureReason.NETWORK) LinkStatus.WAITING_FOR_CONNECTION else LinkStatus.NEEDS_ATTENTION
        is SyncOutcome.DeletionsNeedConfirmation, SyncOutcome.Interrupted -> LinkStatus.NEEDS_ATTENTION
        is SyncOutcome.Success -> if (outcome.summary.haveSharedCopiesFailed || outcome.summary.failed.any { failed -> fileNames.any { LibraryFiles.isSameLibraryName(it, failed) } }) {
            LinkStatus.NEEDS_ATTENTION
        } else {
            LinkStatus.UP_TO_DATE
        }
    }
}
