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
 * harcerskie`, `Misc Soundtrack`, `Unknown Artist`, or the part of a service it is sung at (`Ofertorio`, `Canto de entrada`,
 * `Áldozás`), but none a song is called or a person may be (`Gloria`, `Santo`). It is nobody's name, so a song keeps no artist rather than one of these.
 */
internal object PageCategory {

    /**
     * [name] without the categories in it (`Misc Soundtrack/The Invented Band`); null where nothing else is left. What
     * follows an unknown artist is no name but the site's (`Unknown - Example Tabs`).
     */
    fun withoutCategory(name: String): String? {
        val parts = name.split(joint).map(String::trim)
        val named = parts.takeWhile { !unknown.matches(it) }.filterNot { isCategory(it) || service.matches(it) || it != name && PageHeading.isOnlyKind(it) }
        return if (named.size == parts.size) name.trim().ifEmpty { null } else named.joinToString("/").ifEmpty { null }
    }

    /** Whether [name] is a category's rather than an artist's or a title's, which a part of a service (`Alleluia`) may be. */
    fun isCategory(name: String) = category.containsMatchIn(name.trim()) || unknown.matches(name.trim())

    /** Whether [name] is the part of a service a song is sung at, and what no song is called itself. */
    fun isServicePart(name: String) = service.matches(name.trim()) && !sungTitle.containsMatchIn(name)

    /** Whether [writers] says that nobody known wrote the song (`Traditional`, `lidová`). */
    fun isTraditional(writers: String) = traditional.matches(writers.trim())

    private val joint = Regex("/|\\s[-\u2013\u2014]\\s")
    private val unknown = Regex("(?:unknown(?: artists?)?|(?:autor )?nieznany|neznám[ýye]|neznámy autor|(?:verfasser )?unbekannt\\.?|невідомий(?: автор)?|desconocido|desconhecido|inconnu|sconosciuto|necunoscut|onbekend|άγνωστος|לא ידוע|ناشناس)", RegexOption.IGNORE_CASE)

    /** The parts of a service songs are chosen for, in the languages whose songbooks name them, with what a book adds behind a full stop. */
    private val service = Regex(
        "(?:(?:cantos?|canción|cântico|canção|canti?|chants?|ének|pieśń|song) (?:de |da |do |del |di |d['’]|a la |à |na )?)?" +
            "(?:entrada|aleluya|alleluia|ofertorio|ofertório|comunión|postcomunión|comunhão|pós-comunhão|virgen|ingresso|offertorio|comunione|congedo|entrée|offertoire|" +
            "bevonulás|bevonulásra|felajánlás|felajánlásra|áldozás|áldozásra|kivonulás|kivonulásra|wejście|ofiarowanie|komunię|rozesłanie|na (?:wejście|ofiarowanie|komunię|rozesłanie)|" +
            "einzug|gabenbereitung|kommunion|auszug|offertory|recessional|processional|obětování|přijímání|obetovanie|prijímanie|offerande)(?:\\.(?:\\s.*)?)?",
        RegexOption.IGNORE_CASE,
    )

    private val sungTitle = Regex("al+elu[iy]a|virgen", RegexOption.IGNORE_CASE)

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
