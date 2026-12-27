/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.labels

import com.pandulapeter.campfire.data.model.follow.FollowedMark
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_cloud_off
import com.pandulapeter.campfire.presentation.resources.ic_person
import com.pandulapeter.campfire.presentation.resources.songs_tags_followed
import com.pandulapeter.campfire.presentation.resources.songs_tags_no_longer_updated

/** What the mark of a followed song or setlist reads as, on a card, a header, and its filter chip alike. */
val FollowedMark.label
    get() = when (this) {
        FollowedMark.FOLLOWED -> Res.string.songs_tags_followed
        FollowedMark.NO_LONGER_UPDATED -> Res.string.songs_tags_no_longer_updated
    }

/** The icon of the mark, which tells it from a tag somebody gave that name. */
val FollowedMark.icon
    get() = when (this) {
        FollowedMark.FOLLOWED -> Res.drawable.ic_person
        FollowedMark.NO_LONGER_UPDATED -> Res.drawable.ic_cloud_off
    }
