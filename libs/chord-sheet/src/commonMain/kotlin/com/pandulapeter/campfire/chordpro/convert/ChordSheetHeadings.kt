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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetPersianText.folded
import com.pandulapeter.campfire.chordpro.convert.ChordSheetPersianText.isSpaceOrMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProRowMarks.repeatCount

/**
 * The section headings chord and lyrics sites write, in the languages the app's users paste from. A heading is a whole
 * line: optionally wrapped in brackets or parentheses, optionally numbered before (`1. versszak`) or after (`Verse 1`,
 * `Parte 1 de 3`), optionally marked as repeated (`Chorus x2`, `[Chorus] (x2)`), and optionally ending in a colon.
 * Free text after the heading (`[Verse 1: Some Artist]`, the singer Genius names) is read only where the line is
 * wrapped or ends in a colon, since without either "Chorus of angels sing" would be one. A Greek word is listed with its
 * accent and without it, as a heading in capitals is written.
 */
internal object ChordSheetHeadings {
    /**
     * A recognized heading. [label] is the line without its wrapping and trailing colon, [type] the ChordPro section it
     * opens (`verse`, `chorus` or `bridge`), null for one written as a comment. [isAmbiguous] is a bare word that is as
     * likely sung, which only the lines around it can decide.
     */
    data class Heading(val label: String, val type: String?, val isAmbiguous: Boolean)

    fun parse(line: String): Heading? {
        var text = line.trim(::isSpaceOrMark)
        val endsWithColon = text.endsWith(':')
        text = text.removeSuffix(":").trim(::isSpaceOrMark)
        val wrapped = folded(text).let { bracketed.matchEntire(it) ?: parenthesized.matchEntire(it) }
        // Cut from the line rather than from its folded form, right after the bracket, so that a label keeps its own digits.
        val inner = wrapped?.let { text.substring(1, 1 + it.groupValues[1].length).trim(::isSpaceOrMark).removeSuffix(":").trim(::isSpaceOrMark) } ?: text
        val match = heading.matchEntire(folded(inner)) ?: return null
        val tail = match.groupValues[3]
        if (tail.isNotEmpty() && wrapped == null && !endsWithColon) return null
        val word = match.groupValues[1].lowercase()
        val isBare = inner.length == match.groupValues[1].length
        val repeatAfter = wrapped?.groupValues?.get(2).orEmpty()
        return Heading(
            label = if (repeatAfter.isEmpty()) inner else "$inner $repeatAfter",
            type = types[word],
            isAmbiguous = isBare && wrapped == null && !endsWithColon && word in sung,
        )
    }

    /**
     * The type of a [label] known to be one, as Campfire's export prints its sections' labels, by the heading word it opens
     * with whatever follows it (`Chorus (twice)`, `Bridge \u2014 build`): `pre-chorus` for the editor's own kind, which
     * a site's heading is read as a bridge for, the [Heading.type] otherwise, and null for a label opening with none.
     */
    fun labelType(label: String): String? {
        val text = folded(label.trim())
        fun opensWith(word: String) = text.startsWith(word, ignoreCase = true) && text.getOrNull(word.length)?.isLetter() != true
        if (preChorus.any(::opensWith)) return PRE_CHORUS
        return labelWords.firstOrNull(::opensWith)?.let { types[it.lowercase()] }
    }

    /**
     * The section a [label] known to be one opens: a verse, chorus, bridge, or pre-chorus by the heading word it opens
     * with ([labelType]) or by its abbreviation ([abbreviatedType], `Ch1`), any other kind by its last word (`Intro`,
     * `Organ solo`) or by the whole label where its language writes one as two words, in English or in a language that
     * spells it otherwise, and a verse under its own name where it names no kind (`A1`).
     */
    fun sectionType(label: String): String = labelType(label)
        ?: abbreviatedType(label)
        ?: localizedTypes[folded(label.trim().lowercase())]
        ?: folded(label.trim().lowercase()).split(' ').lastOrNull { it.isNotEmpty() }?.let { word -> word.takeIf { it in customTypes } ?: localizedTypes[word] }
        ?: "verse"

    /** Whether a [label] known to be one is a section's name and nothing more (`Chorus`, `Ref.`, `Ch`): no number, count, or note. */
    fun isBareName(label: String): Boolean = folded(label.trim()).lowercase().let { it in types || it.trimEnd('.') in abbreviations }

    /**
     * The type a [label] known to be one names by an abbreviation (`Ch1`, `Br`), numbered or not, which no heading in
     * running text would be; null for any other label.
     */
    fun abbreviatedType(label: String): String? = abbreviations[folded(label).trim().trimEnd { it.isDigit() || it.isWhitespace() || it == '.' }.lowercase()]

    /** The abbreviations labels printed apart from the lyrics name their sections with. */
    private val abbreviations = mapOf(
        "v" to "verse", "vs" to "verse", "vrs" to "verse",
        "c" to "chorus", "ch" to "chorus", "cho" to "chorus", "chor" to "chorus", "ref" to "chorus", "refr" to "chorus",
        "b" to "bridge", "br" to "bridge", "brg" to "bridge",
        "pc" to PRE_CHORUS, "pre" to PRE_CHORUS,
    )

    private val customTypes = setOf("intro", "outro", "solo", "interlude", "instrumental", "coda", "tag", "ending", "break", "riff")

    /** The words for the kinds [customTypes] names, where a language spells them otherwise. */
    private val localizedTypes = mapOf(
        "sz\u00f3l\u00f3" to "solo",
        "assolo" to "solo",
        "\u05e4\u05ea\u05d9\u05d7\u05d4" to "intro",
        "\u05e1\u05d5\u05dc\u05d5" to "solo",
        "\u05e1\u05d9\u05d5\u05dd" to "outro",
        "s\u00f3lo" to "solo",
        "\u0432\u0441\u0442\u0443\u043f" to "intro",
        "\u0441\u043e\u043b\u043e" to "solo",
        "\u043a\u043e\u0434\u0430" to "outro",
        "\u043f\u0440\u043e\u0433\u0440\u0430\u0448" to "interlude",
        "\u03b5\u03b9\u03c3\u03b1\u03b3\u03c9\u03b3\u03ae" to "intro",
        "\u03b5\u03b9\u03c3\u03b1\u03b3\u03c9\u03b3\u03b7" to "intro",
        "\u03c3\u03cc\u03bb\u03bf" to "solo",
        "\u03c3\u03bf\u03bb\u03bf" to "solo",
        "\u03c6\u03b9\u03bd\u03ac\u03bb\u03b5" to "outro",
        "\u03c6\u03b9\u03bd\u03b1\u03bb\u03b5" to "outro",
        "\u03b9\u03bd\u03c4\u03b5\u03c1\u03bb\u03bf\u03cd\u03b4\u03b9\u03bf" to "interlude",
        "\u03b9\u03bd\u03c4\u03b5\u03c1\u03bb\u03bf\u03c5\u03b4\u03b9\u03bf" to "interlude",
        "\u0645\u0642\u062f\u0645\u0647" to "intro",
        "\u0627\u06cc\u0646\u062a\u0631\u0648" to "intro",
        "\u062a\u06a9\u200c\u0646\u0648\u0627\u0632\u06cc" to "solo",
        "\u062a\u06a9 \u0646\u0648\u0627\u0632\u06cc" to "solo",
        "\u0633\u0648\u0644\u0648" to "solo",
        "\u067e\u0627\u06cc\u0627\u0646\u200c\u0628\u0646\u062f\u06cc" to "outro",
        "\u067e\u0627\u06cc\u0627\u0646 \u0628\u0646\u062f\u06cc" to "outro",
        "\u067e\u0627\u06cc\u0627\u0646" to "outro",
        "\u0627\u0648\u062a\u0631\u0648" to "outro",
        "\u0645\u06cc\u0627\u0646\u200c\u067e\u0631\u062f\u0647" to "interlude",
        "\u0645\u06cc\u0627\u0646 \u067e\u0631\u062f\u0647" to "interlude",
    )

    private const val PRE_CHORUS = "pre-chorus"

    /** Every pre-chorus heading, the app's own label in each of its languages included. */
    private val preChorus = listOf(
        "Pre-Chorus", "Pre Chorus", "Prechorus", "Pr\u00e9-Refr\u00e3o", "Pre-Coro", "Pre-Estribillo", "Preestribillo", "Pr\u00e9-refrain",
        "Pre-refrain", "Pre-ritornello", "Pre-refren", "Pre-refr\u00e9n", "\u05d8\u05e8\u05d5\u05dd\u05be\u05e4\u05d6\u05de\u05d5\u05df",
        "Predrefr\u00e9n", "P\u0159edrefr\u00e9n", "\u041f\u0435\u0440\u0435\u0434\u043f\u0440\u0438\u0441\u043f\u0456\u0432",
        "\u03a0\u03c1\u03bf\u03c1\u03b5\u03c6\u03c1\u03ad\u03bd", "\u03a0\u03c1\u03bf\u03c1\u03b5\u03c6\u03c1\u03b5\u03bd",
        "\u067e\u06cc\u0634\u200c\u062a\u0631\u062c\u06cc\u0639", "\u067e\u06cc\u0634 \u062a\u0631\u062c\u06cc\u0639", "\u067e\u06cc\u0634\u200c\u06a9\u0648\u0631\u0633",
    )

    private val verse = listOf(
        "Verse", "Versszak", "Vsz.", "Vsz", "Ver.", "Ver", "Strophe", "Strofa", "Strof\u0103", "Zwrotka", "Couplet", "Estrofa", "Estrofe", "Verso", "\u05d1\u05d9\u05ea",
        "Sloka", "Sloha", "\u041a\u0443\u043f\u043b\u0435\u0442",
        "\u039a\u03bf\u03c5\u03c0\u03bb\u03ad", "\u039a\u03bf\u03c5\u03c0\u03bb\u03b5", "\u03a3\u03c4\u03c1\u03bf\u03c6\u03ae", "\u03a3\u03c4\u03c1\u03bf\u03c6\u03b7",
        "\u0628\u0646\u062f",
    )
    private val chorus = listOf(
        "Chorus", "Refrain", "Refr\u00e9n", "Ref.", "Ref", "R.", "R", "Ritornello", "Refren", "Refrein", "Refr\u00e3o", "Refrao", "Coro",
        "Estribillo", "Hook", "\u05e4\u05d6\u05de\u05d5\u05df", "\u041f\u0440\u0438\u0441\u043f\u0456\u0432",
        "\u03a1\u03b5\u03c6\u03c1\u03ad\u03bd", "\u03a1\u03b5\u03c6\u03c1\u03b5\u03bd", "\u03a1\u03b5\u03c6\u03c1\u03b1\u03af\u03bd", "\u03a1\u03b5\u03c6\u03c1\u03b1\u03b9\u03bd",
        "\u062a\u0631\u062c\u06cc\u0639\u200c\u0628\u0646\u062f", "\u062a\u0631\u062c\u06cc\u0639 \u0628\u0646\u062f", "\u06a9\u0648\u0631\u0633", "\u06a9\u0631", "\u06a9\u064f\u0631",
    )
    private val bridge = listOf(
        "Bridge", "Post-Chorus", "Post Chorus", "Postchorus", "Puente", "Ponte", "Pont", "Brug",
        "\u00c1tk\u00f6t\u00e9s", "\u00c1tvezet\u00e9s", "\u05d2\u05e9\u05e8", "\u05de\u05e2\u05d1\u05e8", "Brid\u017e", "\u0411\u0440\u0438\u0434\u0436",
        "\u0393\u03ad\u03c6\u03c5\u03c1\u03b1", "\u0393\u03b5\u03c6\u03c5\u03c1\u03b1", "\u067e\u0644",
    ) + preChorus
    private val untyped = listOf(
        "Intro", "Outro", "Solo", "Interlude", "Instrumental", "Instrumental break", "Tag", "Coda", "Ending", "Break", "Breakdown", "Vamp",
        "Turnaround", "Parte", "Sz\u00f3l\u00f3", "Assolo", "\u05e4\u05ea\u05d9\u05d7\u05d4", "\u05e1\u05d9\u05d5\u05dd", "\u05e1\u05d5\u05dc\u05d5",
        "S\u00f3lo", "\u0412\u0441\u0442\u0443\u043f", "\u0421\u043e\u043b\u043e", "\u041a\u043e\u0434\u0430", "\u041f\u0440\u043e\u0433\u0440\u0430\u0448", "Tussenspel",
        "\u0395\u03b9\u03c3\u03b1\u03b3\u03c9\u03b3\u03ae", "\u0395\u03b9\u03c3\u03b1\u03b3\u03c9\u03b3\u03b7", "\u03a3\u03cc\u03bb\u03bf", "\u03a3\u03bf\u03bb\u03bf", "\u03a6\u03b9\u03bd\u03ac\u03bb\u03b5", "\u03a6\u03b9\u03bd\u03b1\u03bb\u03b5",
        "\u0399\u03bd\u03c4\u03b5\u03c1\u03bb\u03bf\u03cd\u03b4\u03b9\u03bf", "\u0399\u03bd\u03c4\u03b5\u03c1\u03bb\u03bf\u03c5\u03b4\u03b9\u03bf",
        "\u0645\u0642\u062f\u0645\u0647", "\u0627\u06cc\u0646\u062a\u0631\u0648", "\u062a\u06a9\u200c\u0646\u0648\u0627\u0632\u06cc", "\u062a\u06a9 \u0646\u0648\u0627\u0632\u06cc", "\u0633\u0648\u0644\u0648", "\u067e\u0627\u06cc\u0627\u0646\u200c\u0628\u0646\u062f\u06cc", "\u067e\u0627\u06cc\u0627\u0646 \u0628\u0646\u062f\u06cc", "\u067e\u0627\u06cc\u0627\u0646", "\u0627\u0648\u062a\u0631\u0648", "\u0645\u06cc\u0627\u0646\u200c\u067e\u0631\u062f\u0647", "\u0645\u06cc\u0627\u0646 \u067e\u0631\u062f\u0647",
    )

    /** Words that are also sung, which make a heading on their own only with brackets, a colon, or a chord row or blank line after them. */
    private val sung = setOf(
        "r", "ver", "ver.", "coro", "parte", "tag", "break", "ending", "hook", "verso", "pont", "ponte", "\u05d1\u05d9\u05ea", "\u05d2\u05e9\u05e8", "\u05de\u05e2\u05d1\u05e8",
        "\u03b3\u03ad\u03c6\u03c5\u03c1\u03b1", "\u03b3\u03b5\u03c6\u03c5\u03c1\u03b1", "\u03c3\u03c4\u03c1\u03bf\u03c6\u03ae", "\u03c3\u03c4\u03c1\u03bf\u03c6\u03b7", "\u03c6\u03b9\u03bd\u03ac\u03bb\u03b5", "\u03c6\u03b9\u03bd\u03b1\u03bb\u03b5",
        "\u0628\u0646\u062f", "\u06a9\u0631", "\u06a9\u064f\u0631", "\u067e\u0644", "\u067e\u0627\u06cc\u0627\u0646",
    )

    private val types = buildMap<String, String?> {
        verse.forEach { put(it.lowercase(), "verse") }
        chorus.forEach { put(it.lowercase(), "chorus") }
        bridge.forEach { put(it.lowercase(), "bridge") }
        untyped.forEach { put(it.lowercase(), null) }
    }

    private val labelWords = (verse + chorus + bridge + untyped).sortedByDescending { it.length }

    /** The longest word is tried first, so that "Instrumental break" is one word rather than "Instrumental" with a tail. */
    private val heading = Regex(
        "^(?:[0-9]+\\. *)?(" + (verse + chorus + bridge + untyped).sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) } + ")" +
            "(?: *[0-9]+(?: +de +[0-9]+)?)?(?: *(${repeatCount.pattern}))?(?:(?: *: *| +[-\u2013] +)(.+))?$",
        RegexOption.IGNORE_CASE,
    )
    private val bracketed = Regex("^\\[([^\\[\\]]+)\\](?: *(${repeatCount.pattern}))?$", RegexOption.IGNORE_CASE)
    private val parenthesized = Regex("^\\(([^()]+)\\)(?: *(${repeatCount.pattern}))?$", RegexOption.IGNORE_CASE)
}
