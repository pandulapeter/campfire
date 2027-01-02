/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.library.withoutConflictCopyNumbers
import com.pandulapeter.campfire.data.sync.implementation.SyncOperation

/** Whether it moves a content file (in Campfire, a picture or an attachment). */
internal val SyncOperation.isImage get() = key.kind.role == SyncCollection.Role.CONTENT_FILE

/** Whether it moves a numbered copy of a document its app folds ([SyncCollection.foldsCopies]). */
internal val SyncOperation.isFoldedCopy get() = key.kind.foldsCopies && withoutConflictCopyNumbers(key.name) != key.name

/** The place of an operation's group in a pass, see `SyncEngine.apply`. */
internal val SyncOperation.order
    get() = when (this) {
        is SyncOperation.Upload -> if (isImage) 0 else if (isFoldedCopy) 4 else 3
        is SyncOperation.Resolve -> 1
        is SyncOperation.Download -> 2
        is SyncOperation.DeleteLocal -> 5
        is SyncOperation.DeleteRemote -> 6
        is SyncOperation.Forget -> 7
    }
