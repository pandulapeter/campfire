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
import com.pandulapeter.campfire.data.formats.document.parseXml
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Companion.TICKS_PER_QUARTER

/**
 * Reads a MusicXML document, partwise or timewise, into a [MusicXmlScore]. Written from the specification and lenient: it
 * reads the elements it knows, and one that makes no sense costs only itself. Layout, dynamics, and sound settings are
 * never read.
 */
object MusicXmlReader {

    private const val HEAD_LENGTH = 4_096

    /**
     * The most parts times measures read, since every part is filled up to the longest one's measures. A score whose parts
     * all have every measure cannot reach it, a measure being two of the XML reader's 600,000 events.
     */
    private const val MAX_PART_MEASURES = 300_000

    private val ROOT = Regex("^<(?:[A-Za-z][\\w.-]*:)?(score-partwise|score-timewise)[\\s>]")
    private val DIGITS = Regex("\\d+(?:\\.\\d+)?")

    /** What notation programs write where nobody typed a title or a composer. */
    private val PLACEHOLDERS = setOf("title", "untitled", "untitled score", "composer", "composer / arranger", "music21", "music21 fragment")

    /** Whether [text] is a MusicXML score, told by the start of its root element without parsing it. */
    fun isScore(text: String): Boolean {
        var rest = text.take(HEAD_LENGTH).trimStart('\uFEFF').trimStart()
        while (true) {
            // The XML declaration, comments, and the DOCTYPE, which stand before the root in any order but the first's.
            val end = when {
                rest.startsWith("<?") -> "?>"
                rest.startsWith("<!--") -> "-->"
                rest.startsWith("<!") -> ">"
                else -> return ROOT.containsMatchIn(rest)
            }
            rest = rest.substringAfter(end, missingDelimiterValue = "").trimStart()
        }
    }

    /**
     * The score [text] holds, or null where it is none, is malformed, has no measure, or is past the XML reader's bounds or
     * [MAX_PART_MEASURES].
     */
    fun read(text: String): MusicXmlScore? {
        val root = try {
            parseXml(text)
        } catch (_: IllegalArgumentException) {
            return null
        } catch (_: IllegalStateException) {
            return null
        }
        val measuresByPart = when (root.localName) {
            "score-partwise" -> root.childrenNamed("part").map { it.attribute("id").orEmpty() to it.childrenNamed("measure") }
            "score-timewise" -> pivoted(root) ?: return null
            else -> return null
        }.filter { it.second.isNotEmpty() }
        if (measuresByPart.isEmpty()) return null
        val measureCount = measuresByPart.maxOf { it.second.size }
        if (isTooLarge(parts = measuresByPart.size, measures = measureCount)) return null
        val names = root.child("part-list")?.childrenNamed("score-part").orEmpty()
            .associate { part -> part.attribute("id").orEmpty() to part.child("part-name")?.takeIf { it.attribute("print-object") != "no" }?.text?.oneLine() }
        val bars = MusicXmlBars(count = measureCount)
        val parts = measuresByPart.map { (id, measures) -> MusicXmlPartReader(bars).read(name = names[id], measures = measures) }
        val creators = root.child("identification")?.childrenNamed("creator").orEmpty()
        fun creator(type: String) = creators.firstOrNull { it.attribute("type")?.lowercase() == type }?.text?.oneLine()?.takeUnless(::isPlaceholder)
        return MusicXmlScore(
            title = title(root),
            composer = creator("composer") ?: creators.firstOrNull { it.attribute("type") == null }?.text?.oneLine()?.takeUnless(::isPlaceholder),
            lyricist = creator("lyricist") ?: creator("poet"),
            tempo = tempo(measuresByPart.mapNotNull { it.second.firstOrNull() }),
            bars = bars.read(),
            parts = parts,
        )
    }

    /** A timewise score's parts, each with its measures: the same elements nested the other way around; null past [MAX_PART_MEASURES]. */
    private fun pivoted(root: XmlElement): List<Pair<String, List<XmlElement>>>? {
        val measures = root.childrenNamed("measure")
        val partsByMeasure = measures.map { measure -> measure.childrenNamed("part").associateBy { it.attribute("id").orEmpty() } }
        val ids = partsByMeasure.flatMapTo(linkedSetOf()) { it.keys }
        if (isTooLarge(parts = ids.size, measures = measures.size)) return null
        return ids.map { id ->
            id to measures.mapIndexed { index, measure -> XmlElement("measure", measure.attributes, partsByMeasure[index][id]?.children ?: mutableListOf()) }
        }
    }

    private fun isTooLarge(parts: Int, measures: Int) = parts.toLong() * measures > MAX_PART_MEASURES

    private fun title(root: XmlElement): String? = sequenceOf(
        root.child("work")?.value("work-title"),
        root.value("movement-title"),
        creditTitle(root),
    ).filterNotNull().firstOrNull { !isPlaceholder(it) }

    /** The words printed largest on the first page, or the ones the score calls its title. */
    private fun creditTitle(root: XmlElement): String? {
        val credits = root.childrenNamed("credit").filter { (it.attribute("page") ?: "1") == "1" }
        val named = credits.firstOrNull { credit -> credit.value("credit-type")?.lowercase() == "title" }?.childrenNamed("credit-words")
        if (named != null) return named.joinToString(" ") { it.text }.oneLine()
        return credits.flatMap { it.childrenNamed("credit-words") }
            .filter { it.attribute("font-size")?.toDoubleOrNull() != null && it.text.isNotBlank() }
            .maxByOrNull { it.attribute("font-size")!!.toDouble() }?.text?.oneLine()
    }

    private fun isPlaceholder(text: String) = text.lowercase() in PLACEHOLDERS

    /** The first tempo of the opening [measures], as its metronome mark counts it, else as the quarter notes the score plays at. */
    private fun tempo(measures: List<XmlElement>): MusicXmlScore.Tempo? {
        val directions = measures.flatMap { it.childrenNamed("direction") }
        val metronomes = directions.flatMap { it.childrenNamed("direction-type") }.flatMap { it.childrenNamed("metronome") }
        metronomes.forEach { metronome ->
            val perMinute = metronome.child("per-minute")?.text?.let(DIGITS::find)?.value ?: return@forEach
            val beat = metronome.value("beat-unit")?.let(MusicXmlNoteReader.TYPES::get) ?: return@forEach
            return MusicXmlScore.Tempo(beat = MusicXmlNoteReader.dotted(beat, dots = metronome.childrenNamed("beat-unit-dot").size), perMinute = perMinute)
        }
        val sounds = directions.mapNotNull { it.child("sound") } + measures.flatMap { it.childrenNamed("sound") }
        return sounds.firstNotNullOfOrNull { it.attribute("tempo")?.trim()?.takeIf { tempo -> DIGITS.matches(tempo) && tempo.toDouble() > 0 } }
            ?.let { MusicXmlScore.Tempo(beat = TICKS_PER_QUARTER, perMinute = it.removeSuffix(".0")) }
    }
}
