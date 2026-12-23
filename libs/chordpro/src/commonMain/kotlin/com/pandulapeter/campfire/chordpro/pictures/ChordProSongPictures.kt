/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.pictures

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.svg.SvgSource
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProImageDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.InlinePictures
import com.pandulapeter.campfire.chordpro.syntax.SvgBlock

/**
 * The pictures a song gives an `id`, by it: the files of its `{image: id=… src=…}` directives and the drawings of its
 * `{start_of_svg}` blocks, found wherever in the song they are written, as ChordPro finds them, the last of an id being the
 * one it names.
 */
public class ChordProSongPictures private constructor(private val named: Map<String, Named>) {

    /** What an id names: the file [src], or the drawing [svg] with the [options] its block asks it to be drawn by. */
    internal class Named(val src: String?, val svg: SvgSource?, val options: Map<String, String>)

    internal fun find(id: String): Named? = named[id]

    /** [line] with each of its pictures told what its id names; one that names a file of its own keeps it, as an `{image}` does. */
    public fun named(line: ChordProLine.Lyrics): ChordProLine.Lyrics {
        if (named.isEmpty() || line.pictures.none { it.id in named }) return line
        return line.copy(
            pictures = line.pictures.map { picture ->
                val found = picture.id?.takeIf { picture.src == null }?.let(named::get) ?: return@map picture
                val (scaleX, scaleY) = found.options[SCALE]?.let(InlinePictures::scales) ?: (1.0 to 1.0)
                picture.copy(src = found.src, svg = found.svg, scaleX = picture.scaleX * scaleX, scaleY = picture.scaleY * scaleY)
            },
        )
    }

    /**
     * The block that draws what the `{image}` line [image] names by an id, or null where that is no drawing of the song: what
     * a text holding the line has to hold too for the picture to be in it.
     */
    public fun drawingNamedBy(image: String): String? {
        val directive = ChordProDirectives.matchDirective(image.trim())?.takeIf { it.name == ChordProImageDirectives.IMAGE } ?: return null
        val id = ChordProImageDirectives.attributeMap(ChordProImageDirectives.attributes(directive.value.orEmpty()))[ChordProImageDirectives.ID]
        val found = named[id]
        return found?.svg?.let { svg -> (listOf("{$START_OF_SVG}") + found.options.map { (key, value) -> "$key=\"$value\"" } + svg.text + "{end_of_svg}").joinToString("\n") }
    }

    /** [block] with each picture in its lines told what its id names. */
    internal fun named(block: ChordProBlock): ChordProBlock {
        if (named.isEmpty() || block !is ChordProBlock.Section || block.lines.none { it is ChordProLine.Lyrics && it.pictures.isNotEmpty() }) return block
        return block.copy(lines = block.lines.map { if (it is ChordProLine.Lyrics) named(it) else it })
    }

    public companion object {
        private const val SCALE = "scale"
        private const val START_OF_SVG = "start_of_svg"
        private val NONE = ChordProSongPictures(emptyMap())

        /** The pictures [text], a whole song, names. */
        public fun definedIn(text: String): ChordProSongPictures {
            if (!ChordProVocabulary.mayHold(text, START_OF_SVG) && !ChordProVocabulary.mayHold(text, ChordProImageDirectives.IMAGE)) return NONE
            val named = mutableMapOf<String, Named>()
            var startOptions = emptyMap<String, String>()
            var isInSvg = false
            val block = mutableListOf<String>()
            fun endBlock() {
                val svg = SvgBlock.read(block, startOptions)
                val id = svg.id
                if (id != null && svg.source != null) named[id] = Named(src = null, svg = svg.source, options = svg.options)
                block.clear()
            }
            ChordProLineScanner.read(text).forEach { line ->
                val directive = line.directive
                if (directive == null) {
                    if (isInSvg) block += line.raw
                    return@forEach
                }
                val started = ChordProEnvironments.startOfEnvironment(directive.name)?.lowercase()
                if (isInSvg && (started != null || line.environmentAfter == null)) endBlock()
                if (started == ChordProEnvironments.SVG) startOptions = SvgBlock.startOptionsOf(directive.value)
                isInSvg = line.environmentAfter == ChordProEnvironments.SVG
                if (directive.name == ChordProImageDirectives.IMAGE) fileNamedBy(directive)?.let { (id, src) -> named[id] = Named(src, svg = null, options = emptyMap()) }
            }
            if (isInSvg) endBlock()
            return if (named.isEmpty()) NONE else ChordProSongPictures(named)
        }

        private fun fileNamedBy(directive: ChordProDirectives.Directive): Pair<String, String>? {
            val attributes = ChordProImageDirectives.attributes(directive.value.orEmpty())
            val id = ChordProImageDirectives.attributeMap(attributes)[ChordProImageDirectives.ID]?.takeIf { it.isNotEmpty() } ?: return null
            val src = ChordProImageDirectives.sources(attributes).firstOrNull()?.value?.takeIf { it.isNotEmpty() } ?: return null
            return id to src
        }
    }
}
