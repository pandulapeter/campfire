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

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.list_of_two
import com.pandulapeter.campfire.presentation.resources.list_with_last

/**
 * What stands between two items of a list in [language], with its space: Persian writes a comma of its own. The `when`
 * names every language, so a new one does not build until its comma is chosen.
 */
fun listSeparator(language: AppLocale = currentLanguage.value): String = when (language) {
    AppLocale.FA -> "\u060C "
    AppLocale.DEFAULT, AppLocale.CS, AppLocale.DE, AppLocale.EL, AppLocale.ES, AppLocale.FR, AppLocale.HE, AppLocale.HU,
    AppLocale.IT, AppLocale.NL, AppLocale.PL, AppLocale.PT, AppLocale.RO, AppLocale.SK, AppLocale.UK -> ", "
}

/**
 * [items] as a sentence lists them, in the app's language: "A and B", "A, B, and C". The others are parted by its
 * [listSeparator]; whether the last one is joined with a comma too is the language's as well ([Res.string.list_with_last]).
 */
@Composable
fun listText(items: List<String>) = when (items.size) {
    0 -> ""
    1 -> items.single()
    2 -> textResource(Res.string.list_of_two, items[0], items[1])
    else -> textResource(Res.string.list_with_last, items.dropLast(1).joinIsolated(listSeparator()), items.last())
}
