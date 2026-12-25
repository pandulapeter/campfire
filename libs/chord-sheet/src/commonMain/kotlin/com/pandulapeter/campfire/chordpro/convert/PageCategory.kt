/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

/**
 * The shelf a page files a song under where another names its artist: `Christmas Carols`, `Népdalok`, `Piosenki
 * harcerskie`, `Misc Soundtrack`, `Unknown Artist`. It is nobody's name, so a song keeps no artist rather than one of these.
 */
internal object PageCategory {

    /**
     * [name] without the categories in it (`Misc Soundtrack/The Invented Band`); null where nothing else is left. What
     * follows an unknown artist is no name but the site's (`Unknown - Example Tabs`).
     */
    fun withoutCategory(name: String): String? {
        val parts = name.split(joint).map(String::trim)
        val named = parts.takeWhile { !unknown.matches(it) }.filterNot { isCategory(it) || it != name && PageHeading.isOnlyKind(it) }
        return if (named.size == parts.size) name.trim().ifEmpty { null } else named.joinToString("/").ifEmpty { null }
    }

    /** Whether [name] is a category's rather than an artist's. */
    fun isCategory(name: String) = category.containsMatchIn(name.trim()) || unknown.matches(name.trim())

    /** Whether [writers] says that nobody known wrote the song (`Traditional`, `lidová`). */
    fun isTraditional(writers: String) = traditional.matches(writers.trim())

    private val joint = Regex("/|\\s[-\u2013\u2014]\\s")
    private val unknown = Regex("(?:unknown(?: artists?)?|(?:autor )?nieznany|neznám[ýye]|neznámy autor|(?:verfasser )?unbekannt\\.?|невідомий(?: автор)?|desconocido|desconhecido|inconnu|sconosciuto|necunoscut|onbekend|άγνωστος|לא ידוע|ناشناس)", RegexOption.IGNORE_CASE)

    private val traditional = Regex(
        "(?:trad(?:itional)?\\.?|anon(?:ymous)?\\.?|ismeretlen|népdal|tradițional[ăe]?|volksweise|volkslied|tradicional|traditionnel(?:le)?|anonim|tradizionale|popolare|" +
            "ludow[ae]|tradycyjn[ae]|lidov[áé]|ľudov[áé]|народн[аіе]|volksliedje|παραδοσιακ[όά]|עממי|محلی)",
        RegexOption.IGNORE_CASE,
    )

    /** The plural words for songs of a kind in the app's languages; "songs" and its like alone are in bands' names too. */
    private val category = Regex(
        "^(?:misc(?:ellaneous)?(?: .*)?|unknown(?: artists?)?|українські народні)$|" +
            "(?:^|[^\\p{L}])(?:(?:christmas|folk|worship|praise|gospel|children.?s?|kids|sea|nursery) (?:songs|rhymes|shanties)|carols|" +
            "\\p{L}*(?:dalok|énekek)|cântece|colinde|\\p{L}+lieder|canciones|villancicos|chansons|comptines|canzoni|canti|canções|" +
            "músicas|cantigas|piosenki|kolędy|pastorałki|szanty|pieśni|písně|písničky|koledy|piesne|pesničky|пісні|колядки|щедрівки|" +
            "liederen|\\p{L}+liedjes|τραγούδια|κάλαντα|שירי (?:שבת|חנוכה|חג|ילדים|ארץ ישראל|עם)|ترانه‌های محلی)(?!\\p{L})",
        RegexOption.IGNORE_CASE,
    )
}
