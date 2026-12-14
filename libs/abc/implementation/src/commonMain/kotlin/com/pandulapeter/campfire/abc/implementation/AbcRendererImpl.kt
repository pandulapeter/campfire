/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.implementation

import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcRenderer
import com.pandulapeter.campfire.abc.api.AbcTablature
import com.pandulapeter.campfire.abc.api.AbcRendering
import com.pandulapeter.campfire.abc.api.AbcSystem
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import kotlinx.coroutines.CancellationException
import org.koin.core.annotation.Single
import kotlin.math.roundToInt

/**
 * abc2svg in the platform's [AbcScriptEngine]. The page and the chord symbols' class are set by format lines put in
 * front of the tune, which the tune's own lines may still override, as abc2svg reads them in order.
 */
@Single
internal class AbcRendererImpl : AbcRenderer {

    private val engine = createAbcScriptEngine()

    override suspend fun render(tune: String, width: Int, transposition: Int, tablature: AbcTablature?): AbcRendering {
        if (tune.length > MAX_TUNE_LENGTH) return AbcRendering.Failed("A tune longer than $MAX_TUNE_LENGTH characters")
        if (voiceCountOf(tune) > MAX_TUNE_VOICES) return AbcRendering.Failed("A tune of more than $MAX_TUNE_VOICES voices")
        val readable = withSeparatorsBlanked(tune)
        val zeroDurations = zeroDurationsIn(readable)
        if (zeroDurations.isNotEmpty()) return AbcRendering.Failed(ZERO_DURATION_MESSAGE, zeroDurations)
        return rendered(readable, width, transposition, tablature)
    }

    override suspend fun perform(tune: String, transposition: Int): AbcPerformance {
        if (tune.length > MAX_TUNE_LENGTH) return AbcPerformance.Failed("A tune longer than $MAX_TUNE_LENGTH characters")
        if (voiceCountOf(tune) > MAX_TUNE_VOICES) return AbcPerformance.Failed("A tune of more than $MAX_TUNE_VOICES voices")
        val readable = withSeparatorsBlanked(tune)
        if (zeroDurationsIn(readable).isNotEmpty()) return AbcPerformance.Failed(ZERO_DURATION_MESSAGE)
        // The host tells a performance from a rendering by its first line, so every engine runs both through one call.
        val header = "$PERFORM_LINE\n%%transpose $transposition\n"
        return try {
            val output = engine.render(source = header + readable).substringBefore(RECORD_SEPARATOR)
            if (output.startsWith(SEPARATOR)) AbcPerformance.Failed(output.drop(1)) else abcPerformanceOf(output, headerLength = header.length)
        } catch (exception: CancellationException) {
            throw exception
        } catch (throwable: Throwable) {
            AbcPerformance.Failed(throwable.message ?: throwable.toString())
        }
    }

    private suspend fun rendered(tune: String, width: Int, transposition: Int, tablature: AbcTablature?): AbcRendering = try {
        val header = headerOf(width, transposition, hasStringTablature = AbcTablature.isReadBy(tune), tablature = tablature)
        // A percussion map and the tune's own page format are rewritten within their own lines, so the lines abc2svg counts
        // are still the tune's.
        val source = header + withAbc2svgPercussionMaps(withoutOwnPageFormat(tune))
        val result = engine.render(source = source)
        val output = result.substringBefore(RECORD_SEPARATOR)
        val messages = abcMessagesOf(records = result.substringAfter(RECORD_SEPARATOR, missingDelimiterValue = ""), headerLines = header.count { it == '\n' }, tune = tune)
        if (output.startsWith(SEPARATOR)) {
            AbcRendering.Failed(output.drop(1).ifBlank { "abc2svg rendered nothing" }, messages)
        } else if (output.count { it == SEPARATOR } + 1 > MAX_SYSTEMS) {
            AbcRendering.Failed("A rendering of more than $MAX_SYSTEMS systems", messages)
        } else {
            val offsets = AbcNoteOffsets(source = source, headerLength = header.length, tune = tune)
            val systems = output.split(SEPARATOR).map { svg ->
                AbcSystem(svg = offsets.inTune(svg), height = heightOf(svg) ?: return AbcRendering.Failed("An SVG with no height", messages))
            }
            AbcRendering.Systems(systems, messages)
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (throwable: Throwable) {
        // A native library that cannot be loaded (a noexec temporary folder, an install missing its ABI) is an Error, not
        // an Exception, and the contract is that the tune is then shown as its text rather than the app going down.
        AbcRendering.Failed(throwable.message ?: throwable.toString())
    }

    // Chord symbols, annotations, and lyrics are set at the size of the page's own chords and lyrics rather than
    // abc2svg's 12 and 13, which read as small print beside them, and chord symbols in bold, as the page's chords are.
    // Lyrics are measured as sans-serif rather than abc2svg's bold serif, and larger than they are drawn (see
    // AbcSystem.LYRICS_ROOM): the app draws them in Inter Regular, which its width tables measure narrower than it is.
    // A voice in the tab clef (a notation program's guitar or bass tablature) is engraved as tablature only by abc2svg's
    // string tablature module, which nothing but a %%strtab line loads; without it the voice is a bass-clef staff of notes.
    // The module sets a tab staff's chord symbols in a font of their own, drawn 1.6 times larger and without the chord
    // class, so it is given the class and the size that comes out as the page's chords.
    // The host reads how a tab is fretted for the reader from a comment line of its own, which abc2svg skips.
    private fun headerOf(width: Int, transposition: Int, hasStringTablature: Boolean, tablature: AbcTablature?) = """
        %%pagewidth ${width}px
        %%leftmargin 0
        %%rightmargin 0
        %%gchordfont sans-serif-Bold ${AbcSystem.TEXT_SIZE.roundToInt()} class=${AbcSystem.CHORD_SYMBOL_CLASS}
        %%annotationfont sans-serif ${AbcSystem.TEXT_SIZE.roundToInt()}
        %%vocalfont sans-serif ${(AbcSystem.TEXT_SIZE * AbcSystem.LYRICS_ROOM * 10).roundToInt() / 10.0} class=${AbcSystem.LYRICS_CLASS}
        %%transpose $transposition

    """.trimIndent() + if (hasStringTablature) STRING_TABLATURE + tablature?.let(::hostTablatureLineOf).orEmpty() else ""

    /**
     * The distinct voices [tune] names: in `V:` fields, inline `[V:` fields, and `%%score` / `%%staves` lines (or their
     * `I:` forms), as abc2svg creates every voice those lines name.
     */
    private fun voiceCountOf(tune: String) = buildSet {
        VOICE_FIELD.findAllInOnePass(tune).forEach { add(it.groupValues[1]) }
        SCORE_LINE.findAllInOnePass(tune).forEach { line -> SCORE_VOICE.findAllInOnePass(line.groupValues[1]).forEach { add(it.value) } }
    }.size

    /** The root element's own height, which abc2svg always writes in pixels (`height="76.00px"`). */
    private fun heightOf(svg: String) = HEIGHT.find(svg.substringBefore('>'))?.groupValues?.get(1)?.toFloatOrNull()

    internal companion object {
        /**
         * The longest tune rendered, in characters (about 3,800 dense bars). abc2svg's memory grows with the text, and iOS
         * and the web have no engine limit; QuickJsAbcScriptEngine's memory limit sits above what this lets through.
         */
        const val MAX_TUNE_LENGTH = 50_000

        /**
         * The most voices a rendered tune may name. abc2svg lays every staff out in every system, so its time grows with
         * the voices times the systems, not with the text: this keeps the web's main thread and iOS's engine thread, which
         * nothing can interrupt, to under a second on a desktop. QuickJsAbcScriptEngine's timeout sits above it.
         */
        const val MAX_TUNE_VOICES = 32

        /** The most systems of a rendering read: what the app parses, paints, and lays out (one note a line is a system a line). */
        const val MAX_SYSTEMS = 2_000

        /** abc2svg's string tablature module, and its chord symbols' font, which it draws [TAB_STAFF_SCALE] times larger. */
        private val STRING_TABLATURE = """
            %%strtab
            %%cstabfont sans-serif-Bold ${AbcSystem.TEXT_SIZE / TAB_STAFF_SCALE} class=${AbcSystem.CHORD_SYMBOL_CLASS}

        """.trimIndent()

        private const val TAB_STAFF_SCALE = 1.6f

        /** What `campfire-abc-host.js` joins the systems with, and puts in front of the messages when there are none. */
        private const val SEPARATOR = '\u0000'

        /** The first line of a source `campfire-abc-host.js` performs rather than draws (its `CAMPFIRE_PERFORM`). */
        private const val PERFORM_LINE = "%campfire-perform"

        private val HEIGHT = Regex("""\sheight="([\d.]+)(?:px)?"""")
        private val VOICE_FIELD = Regex("""(?m)(?:^|\[)V:[ \t]*([^\s\]]+)""")
        private val SCORE_LINE = Regex("""(?m)^(?:%%|I:)(?:score|staves)\b(.*)$""")
        private val SCORE_VOICE = Regex("""[^\s()\[\]{}|*]+""")
    }
}

/**
 * [tune] with the three characters the host splits its output at, which a tune has no use for, each blanked rather than
 * removed, so that the positions abc2svg reports are still the tune's. Built without boxing a character, since a tune
 * can be long.
 */
internal fun withSeparatorsBlanked(tune: String) = buildString(tune.length) {
    tune.forEach { append(if (it <= RECORD_SEPARATOR + 1) ' ' else it) }
}
