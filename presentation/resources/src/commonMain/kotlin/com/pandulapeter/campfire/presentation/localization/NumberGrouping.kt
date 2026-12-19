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
 * [value] with its digits grouped in threes as [language] writes a count ("6,000", "6.000", "6 000"), Latin digits in
 * every language (the app writes Persian numbers in them too). A table rather than a platform's number formatting, so
 * every target answers alike (CLDR's group symbol and minimumGroupingDigits; French takes the no-break space rather
 * than CLDR's narrow one, as its strings write it, and the bundled JetBrains Mono has no narrow one). Negative values
 * keep their minus sign in front.
 */
fun groupedNumber(value: Long, language: AppLocale): String {
    val (separator, groupsFrom) = language.grouping
    val digits = value.toString().removePrefix("-")
    val sign = if (value < 0) "-" else ""
    if (digits.length < groupsFrom) return sign + digits
    val grouped = digits.reversed().chunked(3).joinToString(separator.toString()).reversed()
    return sign + grouped
}

/** [groupedNumber] in the app's language, for a count a sentence or a label shows. */
fun Int.grouped(language: AppLocale = currentLanguage.value): String = groupedNumber(toLong(), language)

/**
 * The group separator of each language and the fewest digits it groups (5 where CLDR's minimumGroupingDigits is 2, so
 * "6000" stays whole there). The `when` names every language, so a new one does not build until it has a row.
 */
private val AppLocale.grouping: Pair<Char, Int>
    get() = when (this) {
        AppLocale.DEFAULT, AppLocale.HE, AppLocale.FA -> ',' to 4
        AppLocale.DE, AppLocale.EL, AppLocale.NL, AppLocale.PT, AppLocale.RO -> '.' to 4
        AppLocale.IT, AppLocale.ES -> '.' to 5
        AppLocale.FR, AppLocale.CS, AppLocale.SK, AppLocale.UK -> NO_BREAK_SPACE to 4
        AppLocale.HU, AppLocale.PL -> NO_BREAK_SPACE to 5
    }

/** The space every space-grouping language takes, so that a count never wraps; U+202F is missing from JetBrains Mono. */
private const val NO_BREAK_SPACE = '\u00A0'
