/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.sync

interface CancelSynchronizationBySystemUseCase {

    /**
     * Stops a run for the platform ending the time it gave the app in the background, which the user did not ask for: the
     * run is not reported as stopped, and coming back to the front takes it up again.
     */
    operator fun invoke()
}
