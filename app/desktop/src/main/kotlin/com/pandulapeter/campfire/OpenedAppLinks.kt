/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The app's own `campfire://` links the operating system asks Campfire to open (`campfire://tuner`,
 * `campfire://song/<file name>`: the addresses Android's shortcuts and widgets open), which reach the desktop through the
 * scheme its packages register for the shared links of [SharedLinks], and the same ways: an argument on Windows and
 * Linux, an Apple event on macOS, or a second instance's hand-over. The shell opens them as Android and iOS do
 * (`AppLinksEffect`).
 *
 * A channel for [SharedLinks]' reason: the first link arrives before the window exists, and is opened once.
 */
internal object OpenedAppLinks {

    private val requests = Channel<String>(Channel.UNLIMITED)

    val links: Flow<String> = requests.receiveAsFlow()

    /** Safe to call from any thread, and before the window exists. */
    fun open(link: String) {
        requests.trySend(link)
    }
}
