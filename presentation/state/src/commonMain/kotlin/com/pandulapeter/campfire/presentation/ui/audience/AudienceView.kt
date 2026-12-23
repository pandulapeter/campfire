/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

import kotlinx.serialization.Serializable

/** How much of the song the audience screen shows at a time. How large its words are follows from that. */
@Serializable
enum class AudienceView {

    /** The page the performer reads. */
    PAGE,

    /** The part of the song being played, alone. */
    SECTION,

    /** The line being sung and the few after it, moving up as the song goes on. */
    LINES,
}
