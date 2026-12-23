/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.voicings.ChordProDefinitions
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.ChordProSummary
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.syntax.ChordProAttachmentDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProChorusRecalls
import com.pandulapeter.campfire.chordpro.syntax.ChordProColors
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProImageDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyNames
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.chordpro.syntax.ChordProMetaItems
import com.pandulapeter.campfire.chordpro.syntax.ChordProRowMarks
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.syntax.GridShapes
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ANNOTATION_MARKER
import com.pandulapeter.campfire.chordpro.abc.AbcLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ABC
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.STYLE
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.HIDDEN
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.OVER
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.CHORD_COLOUR
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GRID
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TAB
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TAB_PLAY
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TEXT_COLOUR
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TRANSPOSE
import com.pandulapeter.campfire.chordpro.syntax.LineMode
import com.pandulapeter.campfire.chordpro.syntax.SectionGroup
import com.pandulapeter.campfire.chordpro.syntax.SongReading
import com.pandulapeter.campfire.chordpro.grid.GridSectionHiding
import com.pandulapeter.campfire.chordpro.grid.SungOverDirectives
import com.pandulapeter.campfire.chordpro.syntax.ImageBlocks
import com.pandulapeter.campfire.chordpro.syntax.MetadataBuilder
import com.pandulapeter.campfire.chordpro.syntax.SectionBuilder
import com.pandulapeter.campfire.chordpro.syntax.TimingChanges
import com.pandulapeter.campfire.chordpro.syntax.Transposition
import com.pandulapeter.campfire.chordpro.text.Graphemes

/**
 * Turns ChordPro text into a [ChordProSong].
 */
public object ChordProParser {

    /** The section names the Campfire 3 dialect used as `{comment}` headings. */
    private val legacyHeadings = mapOf(
        "intro" to SectionType.Custom("intro"),
        "verse" to SectionType.Verse,
        "pre-chorus" to SectionType.Custom("pre-chorus"),
        "chorus" to SectionType.Chorus,
        "bridge" to SectionType.Bridge,
        "solo" to SectionType.Custom("solo"),
        "outro" to SectionType.Custom("outro"),
    )

    /**
     * The song in the notation the app works in, [text] being written in [notation]: a file is in the standard one,
     * which an `H` chord anywhere in it overrules (see [ChordNotation]), and the editor's field in the reader's own.
     */
    public fun parse(text: String, notation: ChordNotation = ChordNotation.STANDARD): ChordProSong = ChordProNotation.normalized(parseAsWritten(text), notation)

    /** The song with every chord spelled the way its file spells it. */
    internal fun parseAsWritten(text: String): ChordProSong =
        readAsWritten(text, recordsGroups = ChordProVocabulary.mayHold(text, OVER) || ChordProVocabulary.mayHold(text, HIDDEN)).song

    /**
     * [parseAsWritten]'s song, its sections as the file writes each once
     * ([com.pandulapeter.campfire.chordpro.syntax.SectionGroup]), the pieces of one being its blocks in the song's top-level
     * [ChordProSong.blocks], and the song's own style lines: what a text edit of a section's `{x_campfire_over}` or of a
     * style line finds it by. Without [recordsGroups] no section is recorded and none is sung over: a group a section
     * holds until the parse ends, and a song of hundreds of thousands of them runs Android's heap out where only its
     * blocks fit, so only a text that names the directive or hides a grid (which binds sections by its label) pays for them. [scanned] are
     * the lines of [text] where they are read already.
     */
    internal fun readAsWritten(
        text: String,
        recordsGroups: Boolean = true,
        scanned: Sequence<ChordProLineScanner.ScannedLine> = ChordProLineScanner.read(text),
    ): SongReading {
        val metadata = MetadataBuilder()
        val blocks = mutableListOf<ChordProBlock>()
        val section = SectionBuilder(blocks, recordsGroups = recordsGroups)
        val transposition = Transposition()
        val timing = TimingChanges()
        val images = ImageBlocks()
        // A grid is hidden by a line anywhere inside it, so which grids are must be known before their first line is read.
        val hiddenGrids = if (ChordProVocabulary.mayHold(text, HIDDEN)) GridSectionHiding.hiddenStartsIn(text) else emptySet()
        scanned.forEach { line ->
            if (line.isSourceComment) return@forEach
            section.line = line.index
            section.lineEnd = line.index + line.writtenLines.size
            val directive = line.directive
            if (directive == null) {
                if (line.trimmed.isNotEmpty()) transposition.startBody()
                section.addContent(line.raw, line.trimmed)
            } else {
                handleDirective(directive, metadata, blocks, section, transposition, timing, images, hiddenGrids)
            }
            if (line.trimmed.isNotEmpty()) section.noteLine()
        }
        section.close()
        transposition.finish()
        val declared = metadata.build(transpose = transposition.wholeSong)
        // Only known once the whole file has been read, since a song may name its key under its last line.
        val key = declared.key?.takeIf { it.isNotBlank() }
        // A side of a change is null only where no value of its kind had been read yet, and the song's own value, which
        // may be named further down, is the one in force from the start.
        val tempo = declared.tempo?.takeIf { ChordProTempo.parse(it) != null }
        val time = declared.time?.takeIf { ChordProTime.parse(it) != null }
        val keyedBlocks = blocks.map { block ->
            when (block) {
                is ChordProBlock.Transpose -> if (key == null) block else block.copy(key = key)
                is ChordProBlock.Timing -> block.copy(tempo = block.tempo ?: tempo, time = block.time ?: time)
                else -> block
            }
        }
        val sungBlocks = SectionGroup.applied(section.tabs.applied(keyedBlocks), section.groups)
        val recalled = ChordProChorusRecalls.withChorusesRecalled(sungBlocks)
        return SongReading(
            song = ChordProSong(metadata = declared, blocks = recalled.blocks),
            groups = section.groups,
            songStyleLines = section.songStyleLines,
            recalledFrom = recalled.recalledFrom,
        )
    }

    /**
     * The semitones a non-empty `{transpose}` value asks for, or null where it is not a number. `2s` and `-3f` ask for
     * sharps or flats as well; the reader's own spelling preference decides that here.
     */
    internal fun transposeSemitones(written: String) = written.trim()
        .removePrefix("+")
        .let { if (it.lastOrNull()?.lowercaseChar() in SPELLING_SUFFIXES) it.dropLast(1) else it }
        .trim()
        .toIntOrNull()

    /** Only scans directive lines, so that it is cheap enough for a caller that has no interest in the body. */
    public fun parseMetadata(text: String): ChordProMetadata = scan(text, shouldDetectChords = false, notation = ChordNotation.STANDARD).metadata

    /**
     * The directives of a song, whether it has any chords, whether it holds sheet music, and the pictures it names, from a
     * single walk over the text. The library scan wants them for every file it reads, and asking for them separately walks
     * each file twice. [notation] is the one [text] is written in, as for [parse].
     */
    public fun summarize(text: String, notation: ChordNotation = ChordNotation.STANDARD): ChordProSummary = scan(text, shouldDetectChords = true, notation = notation)

    /**
     * @param shouldDetectChords Whether the lines that are not directives are looked at as well. A real chord (not an
     *   `[*annotation]`, not an empty `[]`) is what counts as one, and so is a line of tablature or a row of chord names
     *   in a tab environment, since the transposition moves those too; once one has been found the rest of the body is
     *   skipped, since nothing later in the file can change the answer.
     */
    private fun scan(text: String, shouldDetectChords: Boolean, notation: ChordNotation): ChordProSummary {
        val metadata = MetadataBuilder()
        val transposition = Transposition()
        var hasChords = false
        var hasSheetMusic = false
        var isGermanNotated = notation == ChordNotation.GERMAN
        val imageSources = mutableSetOf<String>()
        val attachmentSources = mutableSetOf<String>()
        var gridMargins: GridShapes.Margins? = null
        ChordProLineScanner.read(text).forEach { line ->
            // Read as generously as ChordProImages.referencedSources reads them, which a directive line that is not an
            // image cannot be outside an environment handed to another program, so only those and `#` lines are read again.
            if (line.isSourceComment || line.isDelegated || line.directive?.name?.let(ChordProImageDirectives::isImageName) == true) {
                imageSources += ChordProImageDirectives.keptSourcesOn(line.raw)
            }
            if (line.writtenLines.size > 1) line.writtenLines.forEach { written ->
                // A directive a stray backslash above it made a part of another line still names its file.
                imageSources += ChordProImageDirectives.keptSourcesOn(written)
                ChordProAttachmentDirectives.sourceOn(written)?.let { attachmentSources += it }
            }
            // The same for attachments, whose directive the scanner has already matched on every other line.
            if (line.isSourceComment || line.isDelegated) {
                ChordProAttachmentDirectives.sourceOn(line.raw)?.let { attachmentSources += it }
            } else {
                line.directive?.let(ChordProMetaItems::attachment)?.let { attachmentSources += it.source }
            }
            if (line.isSourceComment) return@forEach
            val rawLine = line.raw
            val trimmedLine = line.trimmed
            val environment = line.environment
            val directive = line.directive
            if (directive != null) {
                if (ChordProEnvironments.startOfEnvironment(directive.name) == GRID) gridMargins = GridShapes.marginsOf(directive.value)
                if (!ChordProDirectives.hasSelectorSuffix(directive.name)) {
                    if (directive.name == TRANSPOSE) {
                        transposition.consume(directive.value)
                    } else if (ChordProHeaderLayout.startsBody(directive)) {
                        transposition.startBody()
                    }
                    metadata.consume(directive, isInBody = transposition.isInBody)
                }
                return@forEach
            }
            // Before the early return below, which skips lines once the chords are found: the body has begun either way.
            if (trimmedLine.isNotEmpty()) transposition.startBody()
            // A block with no X: line renders nothing, and a transposition has nothing in it to move.
            if (environment == ABC && AbcLines.field(rawLine)?.letter == ABC_TUNE_START) hasSheetMusic = true
            val isLookingForChords = shouldDetectChords && !hasChords
            val isLookingForNotation = !isGermanNotated && mayHoldGermanName(rawLine, environment)
            if (!isLookingForChords && !isLookingForNotation) return@forEach
            val names = writtenChordNames(rawLine, trimmedLine, environment, gridMargins)
            if (isLookingForChords) {
                // A tab is chords to the transposition as long as it has a staff to move or chord names over it.
                hasChords = names.isNotEmpty() || (environment == TAB && ChordProTokens.isStaffLine(rawLine))
            }
            if (isLookingForNotation) {
                isGermanNotated = names.any(ChordProNotation::isGermanName)
            }
        }
        transposition.finish()
        val declared = metadata.build(transpose = transposition.wholeSong)
        val isGerman = isGermanNotated || declared.key?.let(ChordProNotation::isGermanName) == true
        val key = declared.key?.let { written -> ChordProKeyNames.renameKey(written) { name -> ChordProNotation.read(name, isGerman) } }
        return ChordProSummary(
            metadata = declared.copy(key = key),
            hasChords = hasChords,
            hasSheetMusic = hasSheetMusic,
            imageSources = imageSources,
            attachmentSources = attachmentSources,
        )
    }

    /**
     * Whether a chord name on [rawLine] could be German-notated, judged by where [writtenChordNames] reads its names
     * from. A German name always holds an `H` or an `h`, and an English lyric line nearly always holds one outside its
     * brackets, so looking at the whole line would parse almost every line of the body for names that cannot be there.
     */
    private fun mayHoldGermanName(rawLine: String, environment: String?) = when (environment) {
        TAB, GRID -> rawLine.hasGermanLetter()
        in ChordProEnvironments.delegateEnvironments -> false
        else -> ChordProDirectives.hasBrackets(rawLine) && ChordProDirectives.brackets(rawLine).any { it.content.hasGermanLetter() }
    }

    private fun String.hasGermanLetter() = GERMAN_LETTER in this || GERMAN_LETTER.lowercaseChar() in this

    /** The names one line of the body hands to a chord rewrite, by the environment it stands in. */
    private fun writtenChordNames(rawLine: String, trimmedLine: String, environment: String?, gridMargins: GridShapes.Margins?) = when (environment) {
        TAB -> ChordProTabTransposer.chordNames(listOf(rawLine))
        GRID -> ChordProTokens.parseGridTokens(trimmedLine, gridMargins).filterIsInstance<GridToken.Chord>().flatMap { ChordProTokens.cellChords(it.name) }
        in ChordProEnvironments.delegateEnvironments -> emptyList()
        else -> parseLyrics(rawLine).chords.filter { !it.isAnnotation }.map { it.name }
    }

    private fun handleDirective(
        directive: ChordProDirectives.Directive,
        metadata: MetadataBuilder,
        blocks: MutableList<ChordProBlock>,
        section: SectionBuilder,
        transposition: Transposition,
        timing: TimingChanges,
        images: ImageBlocks,
        hiddenGrids: Set<Int>,
    ) {
        val name = directive.name
        // A definition's selector names the instrument it is for, which Campfire draws, rather than a person or a
        // device it has nothing to match against. Inside an environment handed to another program it is that
        // program's text.
        ChordProDefinitions.selectorOf(name)?.let { selector ->
            if (!section.isDelegated) directive.value?.let { ChordProDefinitions.definitionOf(it, selector) }?.let { definition ->
                metadata.addDefinition(definition, isDefine = name.substringBefore('-') == ChordProDefinitions.DEFINE)
            }
            // Never the start of the body: a `{chord}` is as often written among the directives a song opens with.
            if (!section.isDelegated) ChordProDefinitions.shownChordOf(directive)?.let { section.addBlock(ChordProBlock.ChordDiagram(it)) }
            return
        }
        if (ChordProDirectives.hasSelectorSuffix(name)) return
        if (name == TRANSPOSE) {
            // Inside a section the modulation cuts it in two, the way a comment does, and the rest is its continuation.
            transposition.consume(directive.value)?.let { semitones -> section.addBlock(ChordProBlock.Transpose(semitones)) }
            return
        }
        if (ChordProHeaderLayout.startsBody(directive)) transposition.startBody()
        ChordProEnvironments.startOfEnvironment(name)?.let { environment ->
            // Tablature and grids are how the next few lines are written, not a section of their own: they open
            // inside whatever section is running, and a song with a solo written as a line of chords over a tab is
            // one section rather than three.
            lineMode(environment)?.let { mode ->
                if (mode == LineMode.GRID) {
                    section.openLineMode(
                        mode = mode,
                        label = GridShapes.labelOf(directive.value),
                        gridMargins = GridShapes.marginsOf(directive.value),
                        isHidden = section.line in hiddenGrids,
                    )
                } else {
                    section.openLineMode(mode, ChordProEnvironments.label(directive.value), ChordProEnvironments.selectorOf(name))
                }
                return
            }
            if (environment.lowercase() in ChordProEnvironments.delegateEnvironments) {
                section.openDelegated(
                    environment = environment.lowercase(),
                    sectionType = sectionType(environment),
                    label = ChordProEnvironments.label(directive.value),
                    selector = ChordProEnvironments.selectorOf(name),
                    id = ChordProEnvironments.pictureId(environment, directive.value),
                )
                return
            }
            section.close()
            section.open(sectionType(environment), ChordProEnvironments.label(directive.value), isExplicit = true)
            return
        }
        ChordProEnvironments.endOfEnvironment(name)?.let { environment ->
            if (lineMode(environment) == null && !section.endsDelegatedRun(environment.lowercase())) {
                // The end line is the section's own, though once it is read no section runs to take it.
                section.noteLine()
                section.close()
            } else {
                section.closeLineMode()
            }
            return
        }
        when (name) {
            "chorus" -> {
                val recall = ChordProBlock.ChorusRecall(ChordProEnvironments.label(directive.value))
                if (section.isInLineMode) {
                    // The environment still has lines to come, so the recall interrupts it the way a comment does.
                    section.addBlock(recall)
                } else {
                    section.close()
                    blocks += recall
                }
            }

            "comment", "c" -> handleComment(directive.value.orEmpty().trim(), CommentStyle.PLAIN, blocks, section)
            "comment_italic", "ci" -> handleComment(directive.value.orEmpty().trim(), CommentStyle.ITALIC, blocks, section)
            "comment_box", "cb" -> handleComment(directive.value.orEmpty().trim(), CommentStyle.BOX, blocks, section)
            // Never a Campfire 3 heading: that dialect wrote its headings as `{comment}` only.
            "highlight" -> section.addBlock(ChordProBlock.Comment(directive.value.orEmpty().trim(), CommentStyle.PLAIN))
            "new_page", "np", "new_physical_page", "npp", "column_break", "colb" -> section.addBlock(ChordProBlock.Break)
            ChordProImageDirectives.IMAGE -> images.read(directive.value)?.let(section::addBlock)
            "new_song", "ns" -> Unit // Splitting is ChordProSplitter's job.
            // The section's, never metadata; one inside notation handed to another program is that program's text.
            OVER -> if (!section.isDelegated) section.readSungOver(SungOverDirectives.read(directive.value))
            TAB_PLAY -> section.readTabPlay(directive.value)
            // Inside a tab or a grid it is on no line of lyrics, but may be on a run starting there, the one before it left open.
            MARK -> section.pendingMarks.add(LyricMarkDirectives.read(directive.value)?.takeIf { !section.isInLineMode || it.anchor != LyricMark.Anchor.CHARACTER }, section.line, section.lineEnd)
            // The song's own only where no section holds it, which the section builder decides as the line is read.
            STYLE -> if (!section.readStyle(directive.value)) metadata.addSongStyle(directive.value)
            // Not the section's: each colour holds from here on, across sections, until another one changes it.
            CHORD_COLOUR -> section.chordColor = ChordProColors.parse(directive.value)
            TEXT_COLOUR -> section.textColor = ChordProColors.parse(directive.value)
            else -> {
                // Before the metadata reads it, since whether it is a change depends on whether it becomes the song's own.
                if (transposition.isInBody) {
                    val before = timing.inForce(metadata)
                    timing.consume(directive, metadata)?.let { change -> addTiming(change, before, blocks, section, timing) }
                }
                metadata.consume(directive, isInBody = transposition.isInBody)
            }
        }
    }

    /**
     * A change with no line of the song between it and the one before is the same place in the song: a `{tempo}`
     * directly followed by a `{time}` is one change, which keeps a viewer from starting a stretch that holds nothing,
     * and a group that brings the song back to what was in force before it is no change at all. [before] is what was
     * in force before [change].
     */
    private fun addTiming(
        change: ChordProBlock.Timing,
        before: ChordProBlock.Timing,
        blocks: MutableList<ChordProBlock>,
        section: SectionBuilder,
        timing: TimingChanges,
    ) {
        val beforeGroup = timing.beforeGroup
        when {
            blocks.lastOrNull() !is ChordProBlock.Timing || section.hasContentLine || beforeGroup == null -> {
                section.addBlock(change)
                timing.beforeGroup = before
            }
            timing.isSame(change, beforeGroup) -> {
                blocks.removeAt(blocks.lastIndex)
                timing.restore(beforeGroup)
                // The first change of the group cut the section it stood in, which is one section again without it.
                section.rejoin()
            }
            else -> blocks[blocks.lastIndex] = change
        }
    }

    private fun handleComment(
        text: String,
        style: CommentStyle,
        blocks: MutableList<ChordProBlock>,
        section: SectionBuilder,
    ) {
        // Inside a tab or a grid a comment is a note to the player: a Campfire 3 file had its headings between its
        // sections, and taking this one for a heading would end the environment that is still open around it.
        if (style == CommentStyle.PLAIN && !section.isExplicit && !section.isInLineMode) {
            legacyHeading(text)?.let { type ->
                section.close()
                section.open(type, text, isExplicit = false, headingText = text)
                return
            }
        }
        section.addBlock(ChordProBlock.Comment(text, style))
    }

    /** Whether a plain `{comment}` reading [text] is a Campfire 3 heading, which opens a section rather than cutting one. */
    internal fun isLegacyHeading(text: String) = legacyHeading(text.trim()) != null

    private fun legacyHeading(text: String): SectionType? {
        val firstWord = text.takeWhile { it.isLetter() || it == '-' }
        return if (firstWord.isEmpty()) null else legacyHeadings[firstWord.lowercase()]
    }

    internal fun sectionType(environment: String) = when (val name = environment.lowercase()) {
        VERSE -> SectionType.Verse
        CHORUS -> SectionType.Chorus
        BRIDGE -> SectionType.Bridge
        else -> SectionType.Custom(name)
    }

    /** The way an environment says its lines are written, or null for the environments that are sections. */
    private fun lineMode(environment: String) = when (environment.lowercase()) {
        TAB -> LineMode.TAB
        GRID -> LineMode.GRID
        else -> null
    }

    internal fun parseLyrics(rawLine: String): ChordProLine.Lyrics {
        val text = StringBuilder()
        val chords = mutableListOf<ChordProLine.Lyrics.Chord>()
        var consumedUntil = 0
        ChordProDirectives.brackets(rawLine).forEach { bracket ->
            text.append(rawLine, consumedUntil, bracket.range.first)
            // ChordPro formats a chord as a whole, which a chord's name cannot carry, so it keeps only the text.
            val content = ChordProMarkup.bracketText(bracket.content)
            if (content.isNotEmpty()) {
                val isAnnotation = content.startsWith(ANNOTATION_MARKER)
                chords += ChordProLine.Lyrics.Chord(
                    position = text.length,
                    name = if (isAnnotation) content.substring(1) else content,
                    isAnnotation = isAnnotation,
                )
            }
            consumedUntil = bracket.range.last + 1
        }
        text.append(rawLine, consumedUntil, rawLine.length)
        // Chords first, so that a tag written inside a chord's brackets formats neither the chord nor the lyrics.
        val stripped = ChordProMarkup.strip(text.toString())
        val strippedChords = if (stripped.text.length == text.length) chords else chords.map { it.copy(position = stripped.offsetOf(it.position)) }
        // A chord written inside a cluster (`स[G]्ते`, between a consonant and its virama) belongs to the syllable it cuts,
        // so it stands before it: drawn where it was written, the syllable would be shaped as two runs.
        val placedChords = strippedChords.map { chord ->
            val start = Graphemes.clusterStart(stripped.text, chord.position)
            if (start == chord.position) chord else chord.copy(position = start)
        }
        val marks = ChordProRowMarks.marksOf(stripped.text, placedChords.map { it.position })
        if (marks.isNullOrEmpty()) return ChordProLine.Lyrics(text = stripped.text, chords = placedChords, formatting = stripped.formatting)
        // The marks leave blanks of their own length behind, so that every chord's offset still names the column it was
        // written in, and a chord sharing its offset with a mark (`[D]x4`) stays before it: the sort is stable.
        val blank = StringBuilder(stripped.text)
        marks.forEach { range -> range.forEach { blank[it] = ' ' } }
        val markChords = marks.map { ChordProLine.Lyrics.Chord(position = it.first, name = stripped.text.substring(it), isAnnotation = true, isMark = true) }
        return ChordProLine.Lyrics(text = blank.toString(), chords = (placedChords + markChords).sortedBy { it.position })
    }

    private const val VERSE = "verse"
    private const val CHORUS = "chorus"
    private const val BRIDGE = "bridge"
    private const val GERMAN_LETTER = 'H'
    private const val ABC_TUNE_START = 'X'
    private val SPELLING_SUFFIXES = setOf('s', 'f')
}
