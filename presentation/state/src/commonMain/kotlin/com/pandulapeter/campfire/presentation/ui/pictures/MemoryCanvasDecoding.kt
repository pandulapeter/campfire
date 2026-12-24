/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.pictures

import coil3.request.ImageRequest

/**
 * Has the picture decoded into pixels a canvas over a bitmap can draw: Android's own choice for the screen is one that
 * stays with the graphics hardware, which such a canvas refuses with an exception.
 */
internal expect fun ImageRequest.Builder.decodedForMemoryCanvas(): ImageRequest.Builder
