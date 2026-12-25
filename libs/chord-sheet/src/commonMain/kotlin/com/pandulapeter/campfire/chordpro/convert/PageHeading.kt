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

import com.pandulapeter.campfire.chordpro.text.findAllInOnePass

/**
 * The song a line heading a chord page names: its [title] without the words saying what the page holds, and its [artist]
 * where the line says which of its names that is. [isOfPage] tells a line holding such words, which only a page prints.
 *
 * This is the one reading of such a line, whether the converter takes it for a sheet's title ([ChordSheetTitles]) or it
 * is a web page's own title ([PageTitle]). Two names joined by a dash or a colon stay one title here, since nothing on
 * the line tells their order: [sides] splits them for a caller that knows no artist from elsewhere.
 */
internal data class PageHeading(val title: String, val artist: String?, val isOfPage: Boolean) {

    companion object {

        /**
         * What [line] names. The page's kind is read behind the title (`Riverlight Guitar Chords & Lyrics (ver 2) by The
         * Invented Band`, `Riverlight – Akkorde und Text`, `Riverlight (Tab)`) and in front of it (`Chords: Riverlight`,
         * `Paroles de la chanson Riverlight par …`). A word that is an ordinary one too (`text`, `letra`, `noten`) says it
         * only beside another or before a word for the song, so that a title ending in it is kept whole; and `by` tells
         * the artist only after the page's kind or a quoted title, since it is as often part of a title ("Stand by Me").
         */
        fun of(line: String): PageHeading {
            val spaced = spaced(line)
            if (spaced.length > MAX_HEADING) return PageHeading(spaced, artist = null, isOfPage = false)
            val text = (label.matchEntire(spaced)?.groupValues?.get(1) ?: spaced).substringBefore(" | ")
                .replace(parenthesizedVersion, " ").replace(gluedVersion, "$1 $2").let(::spaced)
            quotedBy.matchEntire(text)?.let { return PageHeading(it.groupValues[1].trim(), withoutKind(it.groupValues[2]), isOfPage = false) }
            kindFirst(text)?.let { return it }
            kindBy.matchEntire(text)?.takeIf { isKind(it.groupValues[2]) && withoutKind(it.groupValues[3]) == it.groupValues[3] }?.let { match ->
                return PageHeading(cut(match.groupValues[1]), closed(match.groupValues[3]), isOfPage = true)
            }
            val title = withoutKind(text)
            return PageHeading(title.withoutMarks(), artist = null, isOfPage = title != text)
        }

        /** A heading opening with the page's kind, its artist after the last word for "of", which a title holds more often than a name does. */
        private fun kindFirst(text: String): PageHeading? {
            val match = kindInFront.matchEntire(text)?.takeIf { isKind(it.groupValues[1]) || it.groupValues[2].isNotEmpty() && !it.groupValues[2].equals("for", ignoreCase = true) } ?: persianKindInFront.matchEntire(text) ?: return null
            val named = match.groupValues.last()
            if (named.none(Char::isLetter)) return null
            // A colon has a title of any words after it (`Chords: Stand by Me`).
            val credited = if (match.groupValues[2].isEmpty()) null else lastBy.matchEntire(named)
            // "Chords for the song" has the song's name right after it, so a dash there sets the artist off behind it.
            val sides = if (credited == null && match.groupValues[2].trim().trimEnd(':') == HEBREW_FOR_THE_SONG) sides(named) else null
            return PageHeading(
                title = withoutKind(credited?.groupValues?.get(1) ?: sides?.first ?: named).withoutMarks(),
                artist = credited?.groupValues?.get(2) ?: sides?.second,
                isOfPage = true,
            )
        }

        /** [text] without the words for the page's kind it ends in, which may stand there more than once. */
        fun withoutKind(text: String): String {
            var rest = spaced(text)
            if (rest.length > MAX_HEADING) return rest
            while (true) {
                val match = kindBehind.matchEntire(rest) ?: return rest
                if (match.groupValues[1].none(Char::isLetter) || !isKind(match.groupValues[2])) return rest
                val named = cut(match.groupValues[1])
                // Brackets around more than the kind (`(Chords + Romanized Lyrics)`) are not taken apart.
                if (named.count { it == '(' } > named.count { it == ')' }) return rest
                rest = named
            }
        }

        /** What follows the page's kind [text] opens with, null where it opens with none; a title may open with such a word too (`Text for a Lantern`). */
        fun behindKind(text: String): String? = openingKind.matchEntire(text)?.groupValues?.get(1)

        /** What stands before the page's kind inside [text], or at its end; null for none. */
        fun beforeKind(text: String): String? = innerKind.matchEntire(text)?.groupValues?.get(1)?.let(::cut)

        /** The title a [line] labels as one (`Title: Riverlight`), null for any other. */
        fun labelledTitle(line: String): String? = label.matchEntire(spaced(line))?.groupValues?.get(1)?.withoutMarks()

        /** The two names of a [title] joined by a dash or a colon, in the line's order; null for a title that is one. */
        fun sides(title: String): Pair<String, String>? {
            if (title.firstOrNull()?.let { it in QUOTES } == true) return null
            val parts = title.split(joint, limit = 2).map(String::trim)
            return if (parts.size == 2 && parts.all { part -> part.any(Char::isLetter) }) parts[0] to parts[1] else null
        }

        /**
         * [title] without the [name] of its artist where the two are joined by a separator, a `by`, or brackets, in either
         * order; and as it is where nothing but a space joins them, since a title may hold its singer's name.
         */
        fun without(title: String, name: String): String {
            val bare = spaced(name)
            if (bare.none(Char::isLetter)) return title
            val open = title.trimEnd(')', ']')
            val behind = if (open.endsWith(bare, ignoreCase = true)) nameBehind.matchEntire(open.substring(0, open.length - bare.length)) else null
            val rest = (behind ?: if (title.startsWith(bare, ignoreCase = true)) nameInFront.matchEntire(title.substring(bare.length)) else null)?.groupValues?.get(1)
            return rest?.let(::cut)?.takeIf { it.any(Char::isLetter) } ?: title
        }

        /** Whether [first] and [second] name the same artist, who is called with a "the" on one line and without it on another. */
        fun isSameName(first: String, second: String) = comparable(first).removePrefix("the ").let { it.isNotEmpty() && it == comparable(second).removePrefix("the ") }

        /** The words of [text] alone, for telling whether two lines name the same. */
        fun comparable(text: String) = text.filterNot { it in APOSTROPHES }.lowercase().split(wordGap).filter { it.isNotEmpty() }.joinToString(" ")

        fun spaced(text: String) = text.replace(whitespace, " ").trim()

        /** [text] without the separators and the open bracket left at its cut ends; a title may open with a bracket of its own. */
        private fun cut(text: String) = text.trim { it.isWhitespace() || it in SEPARATORS }.trimEnd { it.isWhitespace() || it in SEPARATORS || it in "([" }

        /** [name] without a bracket whose other half was left with the page's kind. */
        private fun closed(name: String) = if (name.none { it in "([" }) name.trim().trimEnd(')', ']') else name.trim()

        /**
         * [title] without the brackets at its end about the page or the record rather than the song (a year, an instrument,
         * `Official Video`), for the title of a web page only: in a sheet of the user's own they tell `Riverlight (Bass)`
         * from `Riverlight (Guitar)`.
         */
        fun withoutAside(title: String) = aside.matchEntire(title)?.groupValues?.get(1)?.takeIf { it.any(Char::isLetter) } ?: title

        /** [this] without the quotation marks around all of it, a songbook's number before it, and a comma or a site's ornaments at its end. */
        private fun String.withoutMarks(): String {
            val bare = trim { it.isWhitespace() || it in ORNAMENTS }.trimEnd(',')
            return (quoted.matchEntire(bare)?.groupValues?.get(1)?.trim() ?: bare).replace(numbered, "").ifEmpty { this }
        }

        /** Whether [text] is no more than an instrument, or what a page holds. */
        fun isOnlyKind(text: String) = onlyKind.matches(spaced(text))

        private fun isKind(phrase: String) = pageWord.containsMatchIn(phrase) || ordinaryWord.findAllInOnePass(phrase).take(2).count() > 1

        const val APOSTROPHES = "'’`´‘"
        private const val MAX_HEADING = 300
        private const val SEPARATORS = "-–—:|,•"
        private const val ORNAMENTS = "*♫♪"
        private const val QUOTES = "“\"„«"

        /** The words that say what a page holds, in the app's languages, and that no title ends in by itself. */
        private const val PAGE_WORDS = "chords|tabs?|tablatures?|tabulatur(?:e|en|y|a|ă|i)?|lyrics|sheet music|song sheets?|akkordok|akkord|gitártab|" +
            "dalszövege?|akkorde|songtext|liedtext|acordes|cifras?|accordi|accords|akordy|akordi|chwyty|tekst piosenki|versuri|acorduri|" +
            "akkoorden|songtekst|акорди|аккорды|текст пісні|συγχορδίες|אקורדים|טאבים|آ[کك]ورد|تبلچر"

        /** Those that are ordinary words as well. */
        private const val ORDINARY_WORDS = "chord|text|testo|tekst|letras?|paroles|noten|слова|текст|στίχοι|מילים|متن"

        /** The instruments a page's kind is for, which some languages say before it (`guitar chords`) and others behind it. */
        private const val INSTRUMENT_BEFORE = "(?:guitar|bass|piano|ukulele|ukelele|uke|gitár|zongora|gitarren?|klavier|gitaar)"
        private const val INSTRUMENT_BEHIND = "(?:(?:for|für|pour|per|para|pro|voor|na|для|за) )?(?:guitar|gitarre|guitare|chitarr[ae]|chitară|" +
            "guitarra|violão|gitar[ęeuyaă]|kytaru|ukulele|piano|klavier|гітари|גיטרה|گیتار|پیانو)"
        private const val ONE_KIND = "(?:$INSTRUMENT_BEFORE )*(?:$PAGE_WORDS|$ORDINARY_WORDS)(?: $INSTRUMENT_BEHIND| pdf)*"
        private const val AND = "(?: ?[,&+/] ?| (?:and|és|und|et|y|i|e|a|și|si|oraz|en|та|і|και|و) | ו)"
        private const val VERSION = "(?:ver(?:sion)?\\.? ?|v)[0-9]+"
        private const val KIND = "$ONE_KIND(?:$AND$ONE_KIND)*(?: $VERSION)?"
        private const val SEPARATOR = "(?: ?[-–—|:]+ ?| ?• ?)"

        /** What stands between a page's kind and the song it is of: a colon, or words that no title follows a kind word with. */
        private const val HEBREW_FOR_THE_SONG = "לשיר"
        private const val FOR_THE_SONG = "for the song|for|de la chanson|de la canción|da música|della canzone|do piosenki|k písni|" +
            "k piesni|$HEBREW_FOR_THE_SONG:?|آهنگ:?"

        /** The words between a title and its artist, one of which may open a line naming the artist alone. */
        const val BY = "by|por|par|von|של|از"

        private val onlyKind = Regex("^(?:$KIND|$INSTRUMENT_BEFORE|$INSTRUMENT_BEHIND)$", RegexOption.IGNORE_CASE)
        private val pageWord = Regex("(?:^|[^\\p{L}])(?:$PAGE_WORDS)(?!\\p{L})", RegexOption.IGNORE_CASE)
        private val ordinaryWord = Regex("(?:^|[^\\p{L}])(?:$ORDINARY_WORDS)(?!\\p{L})", RegexOption.IGNORE_CASE)
        private val kindBy = Regex("^(.+?)(?:$SEPARATOR| )[\\[(]?($KIND)[\\])]?(?: \\([^()]*\\))? (?:(?:$BY)|[-–—]) (.+)$", RegexOption.IGNORE_CASE)
        private val kindInFront = Regex("^($KIND)(?: ?: ?| ($FOR_THE_SONG) )(.+)$", RegexOption.IGNORE_CASE)

        /** A Persian page heads its song with "chords" and nothing between the two, which a title of its own hardly opens with. */
        private val persianKindInFront = Regex("^((?:آ[کك]ورد|تبلچر)(?: $INSTRUMENT_BEHIND)?)( )(.+)$")
        private val kindBehind = Regex("^(.+?)(?:$SEPARATOR| ?[\\[(]| )($KIND)(?: ?[\\])]| ?\\([^()]*\\))?$", RegexOption.IGNORE_CASE)
        private val openingKind = Regex("^$KIND (.+)$", RegexOption.IGNORE_CASE)
        private val innerKind = Regex("^(.+?) $KIND(?!\\p{L}).*$", RegexOption.IGNORE_CASE)
        private val lastBy = Regex("^(.+) (?:$BY) (.+)$", RegexOption.IGNORE_CASE)
        private val label = Regex(
            "^(?:title|song(?: name| title)?|(?:a )?dal címe|cím|titlul?|titel|liedtitel|título(?: da música)?|titre|titolo|canzone|" +
                "שם השיר|tytuł|název|skladba|píseň|názov|pieseň|назва|пісня|τίτλος|τραγούδι|عنوان|نام آهنگ|آهنگ) ?: ?(.+)$",
            RegexOption.IGNORE_CASE,
        )
        private val quoted = Regex("^[$QUOTES]([^“\"„«”»]+)[”\"“»]$")
        private val aside = Regex(
            "^(.+?) ?[\\[(] ?(?:(?:1[5-9]|20)[0-9]{2}(?: ?[-–] ?(?:1[5-9]|20)[0-9]{2})?|official [^()\\[\\]]*(?:video|audio|version)|lyrics? video|" +
                "$INSTRUMENT_BEFORE|$INSTRUMENT_BEHIND) ?[\\])]$",
            RegexOption.IGNORE_CASE,
        )
        private val quotedBy = Regex("^[$QUOTES]([^“\"„«”»]+)[”\"“»] by (.+)$", RegexOption.IGNORE_CASE)

        /** With a dash only where a second one follows, since before the last one a number is a title (`1979 - The Invented Band`). */
        private val numbered = Regex("^[0-9]{1,4}(?:\\. | ?[-–—] (?=.+ [-–—] ))(?=\\p{L})")
        private val parenthesizedVersion = Regex("[\\[(] ?(?:ver(?:sion|sione|sión)?|v)\\.? ?[0-9]+ ?[\\])]", RegexOption.IGNORE_CASE)

        /** A version run onto the page's kind by a copy that lost the space between them (`chordsver. 1`). */
        private val gluedVersion = Regex("($PAGE_WORDS)(ver(?:sion)?\\.? ?[0-9])", RegexOption.IGNORE_CASE)
        private val joint = Regex(" +[-–—]+ +|: +")
        private val nameInFront = Regex("^ ?[-–—:|,•] ?(.+)$")
        private val nameBehind = Regex("^(.+?)(?: ?[-–—|,•] ?| (?:$BY) | ?[\\[(])$", RegexOption.IGNORE_CASE)

        private val wordGap = Regex("[^\\p{L}\\p{M}\\p{N}]+")

        /** The no-break space is named, since the JVM's `\s` leaves it out. */
        private val whitespace = Regex("[\\s\\u00A0]+")
    }
}
