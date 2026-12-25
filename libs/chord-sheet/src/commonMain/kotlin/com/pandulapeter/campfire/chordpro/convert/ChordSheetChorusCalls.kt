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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.headingLabel

/**
 * Which of a song's chorus headings only call for the chorus, over the next verse or over nothing, and which head its
 * words. A call seldom says so itself: it stands otherwise than the heading the chorus was written under (a colon there
 * and none here, its words right under it there and a blank line here).
 * Asked about each heading in the order they are printed ([isCall]).
 */
internal class ChordSheetChorusCalls(
    private val lines: List<Rendered>,
    private val features: List<LineFeatures>,
    private val kinds: List<LineKind>,
    private val omitted: Set<Int>,
    private val verseNumbers: Set<Int>,
    labels: Map<Int, ChordSheetChorusLabels.Label>,
    private val headsVerse: Boolean,
    headings: List<Int>,
    isCue: (Int) -> Boolean,
) {
    /** How a heading stands: [name] is null where it says more than the chorus's name (`Chorus 2`), a count aside. */
    private data class Form(val name: String?, val hasColon: Boolean, val isApart: Boolean, val isUnderText: Boolean, val isEmpty: Boolean, val isOverVerse: Boolean = false)

    private val forms = headings.associateWith { form(it, isCue) }

    /** The first chorus whose label stands on its own first line, which is a chorus written out under no heading. */
    private val firstLabelled = labels.entries.minByOrNull { it.key }

    /** The heading of the first chorus written out. */
    private var written: Form? = null

    /**
     * Whether the chorus heading at [at] stands for the chorus alone. [isOwn] is whether the first lyric after it is a
     * line of the first chorus, for one written out again, and [hasChorus] whether the song wrote any chorus before it.
     */
    fun isCall(at: Int, isOwn: Boolean, hasChorus: Boolean): Boolean {
        val form = forms.getValue(at)
        val first = written ?: labelledBefore(at) ?: unheaded.takeIf { hasChorus }
        // One that says more over a verse, before any chorus, may hold the chorus's words itself (`Ref.: /: Sing it out :/`).
        val isCall = form.isEmpty || form.isOverVerse && (first != null || form.name != null) || !isOwn && (asks(at, form, first) || form.name != null && (closesVerse(at, form) || first != null && differs(form, first)))
        if (!isCall && written == null) written = form
        return isCall
    }

    /** A heading asking for the chorus in words or in dots, which stand for a chorus only once there is a [first] one, or apart from what follows. */
    private fun asks(at: Int, form: Form, first: Form?) = features[at].heading?.let { it.isRepeat || it.trailsOff && (first != null || form.isApart) } == true

    /**
     * Whether the heading at [at], right under a line of the song and apart from what follows, belongs to the verse it
     * closes, whether or not a chorus was written before it. What is under it then is one more verse, printed without the
     * chords it shares with the first one; a chorus written there has its own. Where the verses are headed or numbered, one
     * under it would be too.
     */
    private fun closesVerse(at: Int, form: Form) = !headsVerse && verseNumbers.isEmpty() && form.isApart && !form.hasColon &&
        kinds.getOrNull(at - 1) == LineKind.LYRIC && at - 1 !in omitted && under(at)?.let { kinds[it] } == LineKind.LYRIC

    /** Whether [form] stands otherwise than the heading of the [first] chorus, so that what is under it is no chorus. */
    private fun differs(form: Form, first: Form) = form.isApart && !first.isApart ||
        // Where the verses are headed too, one of them would have a heading of its own.
        !headsVerse && first.hasColon && !form.hasColon ||
        // Right under a verse it closes that verse; a colon would introduce words of its own.
        form.isUnderText && !form.hasColon && !first.isUnderText

    private fun labelledBefore(at: Int) = firstLabelled?.takeIf { it.key < at }?.let { (_, label) ->
        Form(label.name, label.hasColon, isApart = false, isUnderText = false, isEmpty = false)
    }

    private fun form(at: Int, isCue: (Int) -> Boolean): Form {
        val next = under(at)
        return Form(
            name = ChordSheetHeadings.bareName(headingLabel(lines[at].text)),
            hasColon = lines[at].text.trimEnd { !it.isLetterOrDigit() && it != ':' }.endsWith(':'),
            isApart = isSpace(at + 1),
            isUnderText = at > 0 && !isSpace(at - 1),
            isEmpty = next == null || kinds[next] == LineKind.SECTION && !isCue(next),
            isOverVerse = next != null && (next in verseNumbers || kinds[next] == LineKind.CHORD && next + 1 in verseNumbers),
        )
    }

    /** The next written line under the heading at [at] that is still the song's. */
    private fun under(at: Int) = (at + 1..lines.lastIndex).firstOrNull { !isSpace(it) && it !in omitted }

    private fun isSpace(at: Int) = kinds.getOrNull(at).let { it == LineKind.BLANK || it == LineKind.RULE }

    private companion object {
        /** How a chorus set apart by its look alone stands: right over its words, saying nothing of what a heading would. */
        val unheaded = Form(name = null, hasColon = false, isApart = false, isUnderText = true, isEmpty = false)
    }
}
