/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.library

/**
 * Whether the app has never been used on this device, which is what the demo library is offered on and nothing else.
 *
 * What it actually asks is whether the preferences still owe the onboarding and have no version recorded as
 * introduced, which is how an installation without a preferences document starts and what the first run's own write
 * ends. It is told from what is in them and never from whether they are stored, since any of them may be saved in the
 * app's first frames, before this is asked, and a storage can answer slower than it writes (the web's). A library that
 * came without its preferences reads as a first run too, so the caller asks whether the library is empty as well.
 *
 * False where the preferences cannot be read. The first run's write turns it false, so it is asked once as the app
 * starts and shared rather than observed.
 */
interface IsFirstRunUseCase {

    suspend operator fun invoke(): Boolean
}
