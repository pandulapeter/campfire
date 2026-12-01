/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module

/** The definitions of every package of this module, which are spread over `ui`, hence the scan from its root. */
@Module
@ComponentScan("com.pandulapeter.campfire.presentation.ui")
object PresentationStateModule
