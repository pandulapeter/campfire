/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

import com.pandulapeter.campfire.data.formats.document.XmlElement
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Companion.TICKS_PER_WHOLE_NOTE

/**
 * What the parts of a score share of its [count] measures, gathered as each part is read: the parts repeat it, but a
 * program may write a repeat or a meter into the first one only.
 */
internal class MusicXmlBars(val count: Int) {

    private class Draft {
        var length = 0
        var meter: String? = null
        var meterLength: Int? = null
        var isRepeatStart = false
        var isRepeatEnd = false
        var style = MusicXmlScore.Style.PLAIN
        var ending: String? = null
        var isEndingClosed = false
        var isSystemStart = false
    }

    private val drafts = List(count) { Draft() }

    fun reachedTo(measure: Int, position: Int) {
        drafts[measure].length = maxOf(drafts[measure].length, position)
    }

    fun systemStartsAt(measure: Int) {
        drafts[measure].isSystemStart = true
    }

    fun time(measure: Int, time: XmlElement) {
        val draft = drafts[measure]
        if (draft.meter != null) return
        val beats = time.value("beats")?.filterNot { it.isWhitespace() }
        val counted = beats?.split('+')?.sumOf { it.toIntOrNull()?.takeIf { count -> count in 1..MAX_BEATS } ?: return }
        val unit = time.child("beat-type")?.number()?.takeIf { it in BEAT_TYPES }
        when {
            time.child("senza-misura") != null -> {
                draft.meter = "none"
                draft.meterLength = 0
            }
            counted == null || unit == null -> return
            else -> {
                val meter = "$beats/$unit"
                draft.meter = when {
                    meter == "4/4" && time.attribute("symbol") == "common" -> "C"
                    meter == "2/2" && time.attribute("symbol") == "cut" -> "C|"
                    else -> meter
                }
                draft.meterLength = counted * (TICKS_PER_WHOLE_NOTE / unit)
            }
        }
    }

    fun barline(measure: Int, barline: XmlElement) {
        val draft = drafts[measure]
        when (barline.child("repeat")?.attribute("direction")) {
            "forward" -> draft.isRepeatStart = true
            "backward" -> draft.isRepeatEnd = true
        }
        barline.child("ending")?.let { ending ->
            if (ending.attribute("type") == "start") {
                draft.ending = ending.attribute("number").orEmpty().filter { it.isDigit() || it == ',' }.trim(',').takeIf { it.isNotEmpty() } ?: draft.ending
            } else {
                draft.isEndingClosed = true
            }
        }
        if ((barline.attribute("location") ?: "right") != "right") return
        draft.style = when (barline.value("bar-style")) {
            "dotted", "dashed" -> MusicXmlScore.Style.DOTTED
            "light-light", "heavy-light", "heavy", "heavy-heavy" -> MusicXmlScore.Style.DOUBLE
            "light-heavy" -> MusicXmlScore.Style.FINAL
            "none" -> MusicXmlScore.Style.HIDDEN
            else -> draft.style
        }
    }

    /** The measures, one no part wrote anything in as long as the meter it is in; none is a whole meter before one is known. */
    fun read(): List<MusicXmlScore.Bar> {
        var meterLength = 0
        return drafts.map { draft ->
            draft.meterLength?.let { meterLength = it }
            val length = draft.length.takeIf { it > 0 } ?: meterLength.takeIf { it > 0 } ?: TICKS_PER_WHOLE_NOTE
            MusicXmlScore.Bar(
                length = length,
                isWholeMeter = length == meterLength,
                meter = draft.meter,
                isRepeatStart = draft.isRepeatStart,
                isRepeatEnd = draft.isRepeatEnd,
                style = draft.style,
                ending = draft.ending,
                isEndingClosed = draft.isEndingClosed,
                isSystemStart = draft.isSystemStart,
            )
        }
    }

    private companion object {
        const val MAX_BEATS = 64
        val BEAT_TYPES = setOf(1, 2, 4, 8, 16, 32, 64)
    }
}
