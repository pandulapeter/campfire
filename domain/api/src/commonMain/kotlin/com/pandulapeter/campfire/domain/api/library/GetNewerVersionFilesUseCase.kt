/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.library

import com.pandulapeter.campfire.data.model.library.NewerVersionFiles
import kotlinx.coroutines.flow.Flow

/** The library's files only a later version of the app knows all of, each time the whole library has been read or changed. */
interface GetNewerVersionFilesUseCase {

    operator fun invoke(): Flow<NewerVersionFiles>
}
