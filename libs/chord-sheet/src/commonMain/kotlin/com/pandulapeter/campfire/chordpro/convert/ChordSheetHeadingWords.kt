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
 * The words sheets head their sections with, in the languages the app's users paste from, which [ChordSheetHeadings] reads
 * a heading by. A Greek word is listed with its accent and without it, as a heading in capitals is written.
 */
internal object ChordSheetHeadingWords {

    private val verse = listOf(
        "Verse", "Verses", "Vers", "Versszak", "Vsz", "Stanza", "Strophe", "Strofa", "Strof\u0103", "Strofe",
        "Zwrotka", "Zwr", "Couplet", "Estrofa", "Estrofe", "Verso", "\u05d1\u05d9\u05ea", "Sloka", "Sloha",
        "\u041a\u0443\u043f\u043b\u0435\u0442", "\u039a\u03bf\u03c5\u03c0\u03bb\u03ad",
        "\u039a\u03bf\u03c5\u03c0\u03bb\u03b5", "\u03a3\u03c4\u03c1\u03bf\u03c6\u03ae",
        "\u03a3\u03c4\u03c1\u03bf\u03c6\u03b7", "\u0628\u0646\u062f", "Antra", "Ver",
        "\u0417\u0430\u0441\u043f\u0456\u0432",
    )

    private val chorus = listOf(
        "\u043f\u0440\u0438\u0441\u043f\u0456\u0432\u0443", "\u043f\u0440\u0438\u043f\u0435\u0432\u0430",
        "Chorus", "Refrain", "Refr\u00e9n", "Ref", "Refr", "Reff", "R", "Ritornello", "Rit", "Refren", "Refrein",
        "Refr\u00e3o", "Refrao", "Coro", "Estribillo", "Hook", "\u05e4\u05d6\u05de\u05d5\u05df",
        "\u041f\u0440\u0438\u0441\u043f\u0456\u0432", "\u041f\u0440\u0438\u043f\u0435\u0432",
        "\u03a1\u03b5\u03c6\u03c1\u03ad\u03bd", "\u03a1\u03b5\u03c6\u03c1\u03b5\u03bd",
        "\u03a1\u03b5\u03c6\u03c1\u03b1\u03af\u03bd", "\u03a1\u03b5\u03c6\u03c1\u03b1\u03b9\u03bd",
        "\u062a\u0631\u062c\u06cc\u0639\u200c\u0628\u0646\u062f",
        "\u062a\u0631\u062c\u06cc\u0639 \u0628\u0646\u062f", "\u06a9\u0648\u0631\u0633", "\u06a9\u0631",
        "\u06a9\u064f\u0631", "Curf\u00e1", "Chorous", "Chourus", "\u041f\u0440\u0438\u043f\u0456\u0432",
    )

    private val bridge = listOf(
        "Bridge", "Puente", "Ponte", "Pont", "Brug", "\u00c1tk\u00f6t\u00e9s", "\u00c1tvezet\u00e9s", "\u00c1tvezet\u0151",
        "\u05d2\u05e9\u05e8", "Brid\u017e", "\u0411\u0440\u0438\u0434\u0436", "\u0411\u0440\u0456\u0434\u0436",
        "\u041c\u0456\u0441\u0442", "\u0393\u03ad\u03c6\u03c5\u03c1\u03b1", "\u0393\u03b5\u03c6\u03c5\u03c1\u03b1",
        "\u067e\u0644", "Middle 8", "Middle Eight", "\u05de\u05e2\u05d1\u05e8", "Post-Chorus", "Post Chorus",
        "Postchorus", "Post-refrain", "P\u00f3s-Refr\u00e3o", "Post-coro",
    )

    /** Every pre-chorus heading, the app's own label in each of its languages included, read as a bridge. */
    val preChorus = listOf(
        "Pre-Chorus", "Pre Chorus", "Prechorus", "Pr\u00e9-Refr\u00e3o", "Pre-Refr\u00e3o", "Pre-Coro", "Precoro",
        "Pre-Estribillo", "Preestribillo", "Pr\u00e9-refrain", "Pre-refrain", "Pre-ritornello", "Pre-refren",
        "Pre-refr\u00e9n", "\u05d8\u05e8\u05d5\u05dd\u05be\u05e4\u05d6\u05de\u05d5\u05df", "Predrefr\u00e9n",
        "P\u0159edrefr\u00e9n", "\u041f\u0435\u0440\u0435\u0434\u043f\u0440\u0438\u0441\u043f\u0456\u0432",
        "\u041f\u0435\u0440\u0435\u0434 \u043f\u0440\u0438\u0441\u043f\u0456\u0432",
        "\u041f\u0440\u0435\u0434\u043f\u0440\u0438\u043f\u0435\u0432",
        "\u03a0\u03c1\u03bf\u03c1\u03b5\u03c6\u03c1\u03ad\u03bd",
        "\u03a0\u03c1\u03bf\u03c1\u03b5\u03c6\u03c1\u03b5\u03bd",
        "\u067e\u06cc\u0634\u200c\u062a\u0631\u062c\u06cc\u0639",
        "\u067e\u06cc\u0634 \u062a\u0631\u062c\u06cc\u0639", "\u067e\u06cc\u0634\u200c\u06a9\u0648\u0631\u0633",
        "Przed refrenem", "Pre coro", "Pre-Refrein",
    )

    /** What a sheet plays rather than sings, by the kind of section the app writes it as. */
    private val played = mapOf(
        "intro" to listOf(
            "Intro", "Intr\u00f3", "Introduction", "Introducci\u00f3n", "Introdu\u00e7\u00e3o", "Introduzione",
            "Introduktion", "Vorspiel", "El\u0151j\u00e1t\u00e9k", "\u05e4\u05ea\u05d9\u05d7\u05d4",
            "\u0412\u0441\u0442\u0443\u043f", "\u0412\u0441\u0442\u0443\u043f\u043b\u0435\u043d\u0438\u0435",
            "\u0406\u043d\u0442\u0440\u043e", "\u0418\u043d\u0442\u0440\u043e", "P\u0159edehra", "Predohra",
            "Wst\u0119p", "\u0395\u03b9\u03c3\u03b1\u03b3\u03c9\u03b3\u03ae",
            "\u0395\u03b9\u03c3\u03b1\u03b3\u03c9\u03b3\u03b7", "\u0645\u0642\u062f\u0645\u0647",
            "\u0627\u06cc\u0646\u062a\u0631\u0648",
        ),
        "outro" to listOf(
            "Outro", "Nachspiel", "Schluss", "Ut\u00f3j\u00e1t\u00e9k", "\u05e1\u05d9\u05d5\u05dd",
            "\u041a\u043e\u0434\u0430", "\u0410\u0443\u0442\u0440\u043e", "\u0424\u0456\u043d\u0430\u043b",
            "\u0424\u0438\u043d\u0430\u043b", "Dohra", "Z\u00e1v\u011br", "Z\u00e1ver", "Zako\u0144czenie", "Koniec",
            "Final", "Finale", "Fin", "Fade out", "\u03a6\u03b9\u03bd\u03ac\u03bb\u03b5",
            "\u03a6\u03b9\u03bd\u03b1\u03bb\u03b5", "\u067e\u0627\u06cc\u0627\u0646\u200c\u0628\u0646\u062f\u06cc",
            "\u067e\u0627\u06cc\u0627\u0646 \u0628\u0646\u062f\u06cc", "\u067e\u0627\u06cc\u0627\u0646",
            "\u0627\u0648\u062a\u0631\u0648",
        ),
        "solo" to listOf(
            "Solo", "Sz\u00f3l\u00f3", "Assolo", "\u05e1\u05d5\u05dc\u05d5", "S\u00f3lo", "Sol\u00f3wka",
            "\u0421\u043e\u043b\u043e", "\u03a3\u03cc\u03bb\u03bf", "\u03a3\u03bf\u03bb\u03bf",
            "\u062a\u06a9\u200c\u0646\u0648\u0627\u0632\u06cc", "\u062a\u06a9 \u0646\u0648\u0627\u0632\u06cc",
            "\u0633\u0648\u0644\u0648",
        ),
        "interlude" to listOf(
            "Interlude", "Interludio", "Interl\u00fadio", "Interludium", "Interval", "Inter", "Intermezzo",
            "Intermedio", "Zwischenspiel", "Tussenspel", "K\u00f6zj\u00e1t\u00e9k", "Mezihra", "Medzihra",
            "Przej\u015bcie", "\u041f\u0440\u043e\u0433\u0440\u0430\u0448",
            "\u041f\u0440\u043e\u0438\u0433\u0440\u044b\u0448", "\u041f\u0435\u0440\u0435\u0445\u0456\u0434",
            "\u0399\u03bd\u03c4\u03b5\u03c1\u03bb\u03bf\u03cd\u03b4\u03b9\u03bf",
            "\u0399\u03bd\u03c4\u03b5\u03c1\u03bb\u03bf\u03c5\u03b4\u03b9\u03bf",
            "\u0393\u03cd\u03c1\u03b9\u03c3\u03bc\u03b1", "\u0393\u03c5\u03c1\u03b9\u03c3\u03bc\u03b1",
            "\u0645\u06cc\u0627\u0646\u200c\u067e\u0631\u062f\u0647",
            "\u0645\u06cc\u0627\u0646 \u067e\u0631\u062f\u0647",
        ),
        "instrumental" to listOf(
            "Instrumental", "Instrumental break", "Instrumentaal", "Strumentale",
            "\u0406\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442\u0430\u043b",
        ),
        "riff" to listOf(
            "Riff",
        ),
        "coda" to listOf(
            "Coda",
        ),
        "tag" to listOf(
            "Tag", "\u0422\u0435\u0433",
        ),
        "ending" to listOf(
            "Ending",
        ),
        "break" to listOf(
            "Break", "Breakdown", "Stacco",
        ),
    )

    /** Names of a part that say neither what is sung in it nor what is played. */
    private val untyped = listOf(
        "Vamp", "Turnaround", "Parte", "Part", "Adlib", "Ad lib", "\u039b\u03cc\u03b3\u03b9\u03b1",
        "\u039b\u03bf\u03b3\u03b9\u03b1",
    )

    /** The section each word opens, in lowercase: `verse`, `chorus`, or `bridge`, null for one written as a comment. */
    val types: Map<String, String?> = buildMap {
        verse.forEach { put(it.lowercase(), "verse") }
        chorus.forEach { put(it.lowercase(), "chorus") }
        (bridge + preChorus).forEach { put(it.lowercase(), "bridge") }
        (played.values.flatten() + untyped).forEach { put(it.lowercase(), null) }
    }

    /** Each word by the letter it starts with, the longest first, so that "Instrumental break" is one word. */
    val byFirstLetter: Map<Char, List<String>> = types.keys.sortedByDescending { it.length }.groupBy { it.first() }

    /** The kind of section ([played]'s keys) each word for a played part names. */
    val playedKinds: Map<String, String> = buildMap {
        played.forEach { (kind, words) -> words.forEach { put(it.lowercase(), kind) } }
    }

    /** Words for a part played on its own: with one, a section's word says where it is played (`Verse riff`, `Solo intro`). */
    val instrumental: Set<String> = playedKinds.filterValues { it == "solo" || it == "instrumental" || it == "riff" }.keys

    /** Words that are also sung, which make a heading on their own only with brackets, a colon, or what follows them. */
    val sung = setOf(
        "antra", "break", "coro", "ending", "fade out", "fin", "final", "finale", "hook", "inter", "interval",
        "koniec", "part", "parte", "pont", "ponte", "przej\u015bcie", "r", "riff", "rit", "schluss", "stanza", "tag",
        "ver", "vers", "verso", "\u03b3\u03ad\u03c6\u03c5\u03c1\u03b1", "\u03b3\u03b5\u03c6\u03c5\u03c1\u03b1",
        "\u03bb\u03bf\u03b3\u03b9\u03b1", "\u03bb\u03cc\u03b3\u03b9\u03b1", "\u03c3\u03c4\u03c1\u03bf\u03c6\u03ae",
        "\u03c3\u03c4\u03c1\u03bf\u03c6\u03b7", "\u03c6\u03b9\u03bd\u03ac\u03bb\u03b5",
        "\u03c6\u03b9\u03bd\u03b1\u03bb\u03b5", "\u043c\u0456\u0441\u0442",
        "\u043f\u0435\u0440\u0435\u0445\u0456\u0434", "\u05d1\u05d9\u05ea", "\u05d2\u05e9\u05e8",
        "stacco", "\u05de\u05e2\u05d1\u05e8", "\u0628\u0646\u062f", "\u067e\u0627\u06cc\u0627\u0646", "\u067e\u0644",
        "\u06a9\u0631", "\u06a9\u064f\u0631", "\u0442\u0435\u0433",
    )

    /** Abbreviations that head a section only with a number, brackets, or a colon (`V1`, `[Ch]`). */
    val abbreviations = mapOf(
        "v" to "verse", "vs" to "verse", "vrs" to "verse", "ch" to "chorus", "cho" to "chorus", "chor" to "chorus",
        "br" to "bridge", "brg" to "bridge", "pc" to "bridge",
    )

    /** Words that say which part of a kind a heading names (`Final chorus`, `Guitar solo`). */
    val qualifiers = setOf(
        "first", "second", "third", "fourth", "last", "final", "end", "out", "alternate", "main", "rap", "rapped",
        "guitar", "bass", "piano", "organ", "keyboard", "harmonica", "lead", "sax", "git\u00e1r", "gitara",
        "gitarre", "guitare", "guitarra", "chitarra", "gitaar", "accord\u00e9on", "primeiro", "segundo", "terceiro",
        "\u00faltimo", "primer", "tercer", "premier", "deuxi\u00e8me", "dernier", "derni\u00e8re", "erster",
        "zweiter", "dritter", "letzter", "ultimo", "ostatni", "ostatnia", "posledn\u00ed", "posledn\u00fd",
        "utols\u00f3", "\u043e\u0441\u0442\u0430\u043d\u043d\u0456\u0439",
        "\u043f\u043e\u0441\u043b\u0435\u0434\u043d\u0438\u0439", "\u05e8\u05d0\u05e9\u05d5\u05df",
        "\u05e9\u05e0\u05d9", "\u05e9\u05dc\u05d9\u05e9\u05d9", "\u05d0\u05d7\u05e8\u05d5\u05df",
    )

    /** The words for a part, which an ordinal ([ordinals]) before it makes a verse (`Primeira Parte`). */
    val parts = setOf("part", "parte")

    val ordinals = setOf(
        "first", "second", "third", "fourth", "last", "primeira", "segunda", "terceira", "quarta", "\u00faltima",
        "primera", "tercera", "cuarta", "premi\u00e8re", "deuxi\u00e8me", "derni\u00e8re", "prima", "seconda",
        "terza", "ultima",
    )

    /** Words that join two parts under one heading (`Intro and verse`). */
    val joining = setOf(
        "and", "et", "y", "e", "und", "i", "\u00e9s", "a", "en", "\u0219i", "\u0438", "\u0456", "\u0439", "\u05d5",
        "\u03ba\u03b1\u03b9", "\u0648",
    )

    /** The Hebrew word for a passage, which heads what is sung as often as what is played between two verses. */
    val passages = setOf("\u05de\u05e2\u05d1\u05e8")

    /** Words that ask for a part again (`Repeat chorus`). */
    val repeating = setOf(
        "repeat", "again", "repetir", "r\u00e9p\u00e9ter", "ripetere", "wiederholen", "powt\u00f3rz", "opakovat",
        "opakova\u0165", "\u043f\u043e\u0432\u0442\u043e\u0440",
        "\u043f\u043e\u0432\u0442\u043e\u0440\u0438\u0442\u0438", "ripeti", "ripete",
    )

    /** Words that say a part is played like another (`Verse 2 (same as verse 1)`). */
    val likening = setOf(
        "like", "same", "as", "comme", "como", "come", "wie", "jak", "jako", "ako", "ca", "zoals", "mint",
        "\u044f\u043a", "\u043a\u0430\u043a", "\u05db\u05de\u05d5", "\u03cc\u03c0\u03c9\u03c2", "\u0645\u062b\u0644",
        "tak",
    )
}
