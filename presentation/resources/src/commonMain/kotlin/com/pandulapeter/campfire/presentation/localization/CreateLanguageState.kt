/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.localization

/**
 * Creates [currentLanguage] on the calling thread. The generated file it is declared in is initialized by whichever
 * thread first reads a string, and Compose refuses a state to a composition that was already under way when another
 * thread created it, which ends the app as it starts. So this is called before anything is composed or runs in the
 * background.
 */
fun createLanguageState() {
    currentLanguage.value
}
