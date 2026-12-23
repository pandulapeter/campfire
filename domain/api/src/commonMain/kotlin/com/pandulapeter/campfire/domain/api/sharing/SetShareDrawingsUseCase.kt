/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.sharing

import com.pandulapeter.campfire.data.model.share.SharingFailure

interface SetShareDrawingsUseCase {

    /**
     * Changes whether the share [shareId] carries what is drawn on its songs, its link staying the same. Drawings left out
     * are out of what the link gives once this answers; ones included again reach it with the sync run this asks for. Null
     * when it worked, and otherwise the share still says that it includes them, or leaves them out, as it did; never throws
     * but cancellation.
     */
    suspend operator fun invoke(shareId: String, isIncluded: Boolean): SharingFailure?
}
