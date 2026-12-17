/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * What the app's text fields know the keyboard by, in place of Compose's own: provided at the app's root and again in every
 * sheet, since Compose provides its own afresh in every layer it opens.
 */
@Composable
fun keyboardLocals(): Array<ProvidedValue<*>> = listOfNotNull(
    LocalSoftwareKeyboardController provides rememberKeyboardController(),
    sessionOnlyTextInput(),
).toTypedArray()

/**
 * Keeps the system's keyboard from writing into a field it is done with, on the one platform where Compose lets it (iOS),
 * null elsewhere. A field losing the focus or leaving the screen writes the word being composed itself.
 */
@Composable
internal expect fun sessionOnlyTextInput(): ProvidedValue<*>?
