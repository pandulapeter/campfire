/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CornerSize
import com.pandulapeter.campfire.presentation.ui.songView.model.FoldToggle
import com.pandulapeter.campfire.presentation.ui.songView.model.FoldedRuns
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionPart
import com.pandulapeter.campfire.presentation.ui.songView.model.sectionChunkStarts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_section_collapse_starting
import com.pandulapeter.campfire.presentation.resources.song_details_section_expand_starting
import com.pandulapeter.campfire.presentation.resources.song_details_sheet_music_chords
import com.pandulapeter.campfire.presentation.resources.song_details_sheet_music_words
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.UNNAMED_SECTION_HEADER
import com.pandulapeter.campfire.presentation.ui.songLayout.environmentLabel
import com.pandulapeter.campfire.presentation.ui.songLayout.labelOf
import com.pandulapeter.campfire.presentation.ui.songLayout.monospaceText
import com.pandulapeter.campfire.presentation.ui.notation.NotationPartPicker
import com.pandulapeter.campfire.presentation.ui.notation.SongNotations
import com.pandulapeter.campfire.presentation.ui.notation.describedAs
import com.pandulapeter.campfire.presentation.ui.drawing.runMarks
import com.pandulapeter.campfire.presentation.ui.theme.LocalMonospaceFontFamily
import com.pandulapeter.campfire.presentation.ui.components.controls.HEADER_VERTICAL_PADDING

/**
 * The optional header of a section followed by its lines, with the chords drawn above the lyrics.
 *
 * The header is the same raised pill the song lists use for their section headers, so that the sections are told
 * apart at a glance, and it scrolls with its section like everything else on the screen. A chorus already stands out
 * through its card, where another raised surface would only add noise, so there ([isOnCard]) the header is the card's
 * own title row instead. The pill hangs into the section's left padding, so that its text starts on the same keyline
 * as the lyrics below it.
 *
 * **Every section with a header folds from it** ([foldedRuns]), so that a song can be read as the handful of parts that
 * are still to be learned: the pill is the toggle, its chevron after the name, and on a card the whole title row is,
 * its chevron at the far end the way an expandable card carries it — so that a folded chorus is a slim card of its
 * own that still stands out, and pressing anywhere along its top answers, as [FoldGestures] has it (a tap on it never
 * stepping the song on song details). A section with no header
 * has nothing to fold it from, except one that is nothing but tablature or a grid, which gets a toggle named after that.
 *
 * Inside a section every run of tablature and every run of a chord grid folds on its own as well, since a solo written
 * out fret by fret or bar by bar is as tall as several verses and is of no use to somebody who only sings the song. It
 * is folded from a toggle of its own, named by the environment's label or the way a section of nothing else would be
 * ([defaultLabels]), which is what stays behind of it once it is folded. Lyrics only mode drops both altogether (see
 * [prepareForDisplay]), so there is nothing of that kind to fold there.
 *
 * On a card the paddings are laid out here rather than by the caller, so that the title row's press reaches the edges
 * of the card. The card itself is drawn by `SongSectionsLayout` behind what this draws, since it has to be drawn once
 * for every piece a section may be cut into.
 *
 * What this draws is one chunk of the section ([sectionChunkStarts]): the items from [items] (a line, a comment standing
 * between two lines, or a whole run of tablature or grid lines, counted in the section's order), headed by the header
 * where it is the first one, and on a card ending in its bottom padding where it is the last one.
 */
@Composable
internal fun SongSectionContent(
    modifier: Modifier = Modifier,
    section: RenderSection.Lines,
    items: IntRange,
    isOnCard: Boolean,
    headerStyle: TextStyle,
    lyricsStyle: TextStyle,
    chordStyle: TextStyle,
    textMeasurements: SongTextMeasurements,
    notations: SongNotations,
    foldedRuns: FoldedRuns?,
    headsUnnamedSections: Boolean,
    defaultLabels: DefaultSectionLabels,
    notation: ChordNotation,
    fontScale: Float,
) = Column(
    modifier = modifier
) {
    val header = section.header
    val wholeSectionKind = section.wholeFoldableKind
    val sectionFold = section.foldKey
    fun foldToggle(key: String) = foldedRuns?.let { FoldToggle(isExpanded = it.isShownExpanded(key), onToggled = { it.toggle(key) }) }
    // A header over nothing (a recalled chorus with nothing left to show) has nothing to fold.
    val sectionToggle = if (section.parts.isNotEmpty() && (header != null || wholeSectionKind != null)) foldToggle(sectionFold) else null
    val backingPlace = section.headedBackingPlace()
    val isHeaderShown = isSectionHeaderShown(header, wholeSectionKind, hasBackingPlace = backingPlace != null, headsUnnamedSections)
    val hasBody = section.parts.isNotEmpty() && (sectionToggle == null || foldedRuns?.isCollapsed(sectionFold) != true)
    val chevronSize = FOLD_CHEVRON_SIZE * fontScale
    val isFirstChunk = items.first == 0
    val isLastChunk = items.last >= section.itemCount - 1
    // Tablature and grids are both columns of characters that have to line up with the ones above and below them, and
    // music, read from the left in a song that reads from the right too.
    val monospaceFontFamily = LocalMonospaceFontFamily.current
    val runStyles = remember(lyricsStyle, chordStyle, monospaceFontFamily) {
        RunStyles(
            text = lyricsStyle.copy(textDirection = TextDirection.Ltr),
            chord = chordStyle,
            monospaceText = lyricsStyle.copy(fontFamily = monospaceFontFamily, textDirection = TextDirection.Ltr),
            monospaceChord = chordStyle.copy(fontFamily = monospaceFontFamily),
        )
    }
    if (isFirstChunk) SectionHeading(
        section = section,
        isHeaderShown = isHeaderShown,
        backingPlace = backingPlace,
        isOnCard = isOnCard,
        hasBody = hasBody,
        toggle = sectionToggle,
        defaultLabels = defaultLabels,
        style = headerStyle,
        chevronSize = chevronSize,
        // A section that is one engraved score is headed by its picker too.
        partPicker = (section.sectionItems.firstOrNull { it is SectionItem.RunSlot } as? SectionItem.RunSlot)
            ?.takeIf { wholeSectionKind == FoldableKind.VERBATIM }
            ?.let { notations.partPickerOf(it.tune) },
    )
    // The body leaves the composition while it is folded, so that unfolding it composes it afresh to fade in.
    if (!hasBody) return@Column
    val hasTitle = isHeaderShown || sectionToggle != null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fadingIn(isFadingIn = foldedRuns?.hasBeenToggled(sectionFold) == true).foldingAway(foldedRuns, sectionFold)
            .padding(
                if (isOnCard) {
                    PaddingValues(
                        start = CARD_PADDING,
                        top = if (isFirstChunk && !hasTitle) CARD_PADDING else 0.dp,
                        end = CARD_PADDING,
                        bottom = if (isLastChunk) CARD_PADDING else 0.dp,
                    )
                } else {
                    PaddingValues(top = if (isFirstChunk && isHeaderShown) HEADER_GAP else 0.dp)
                }
            ),
    ) {
        // Tablature and grids are runs of lines inside a section rather than sections of their own, so the lines are
        // grouped: each run is folded as one and drawn as pieces the section may be cut between (see [runSlotCount]) -
        // a system of tablature with all of its strings, a line of a grid - and everything else is laid out line by
        // line around them. A comment that cut the section stands where the file has it, between the lines around it.
        // A section that is nothing but one run is folded as the section it is, so its run has no toggle of its own.
        val sectionItems = section.sectionItems
        val gridNames = section.headedGrids()?.let { gridNamesOf(it, sectionName = header?.takeIf { isHeaderShown && it != UNNAMED_SECTION_HEADER } ?: defaultLabels.grid) }
        val lastItem = minOf(items.last, sectionItems.lastIndex)
        var item = maxOf(items.first, 0)
        while (item <= lastItem) {
            when (val sectionItem = sectionItems[item]) {
                is SectionItem.Inline -> when (val part = sectionItem.part) {
                    is RenderSection.Comment -> SongComment(
                        modifier = Modifier.padding(vertical = INLINE_COMMENT_GAP),
                        comment = part,
                        notation = notation,
                        fontScale = fontScale,
                    )

                    is RenderSection.KeyChange -> SongKeyChange(
                        modifier = Modifier.padding(vertical = INLINE_COMMENT_GAP),
                        keyChange = part,
                        chordStyle = chordStyle,
                    )

                    is SectionPart.Lines -> Unit
                }

                is SectionItem.Line -> DrawnOnLine(section, item) { SectionLine(item = sectionItem, lyricsStyle = lyricsStyle, textMeasurements = textMeasurements) }

                is SectionItem.RunSlot -> {
                    // The slots of one run this chunk holds are drawn together, under the run's one toggle.
                    var lastSlotItem = item
                    while (lastSlotItem < lastItem && (sectionItems[lastSlotItem + 1] as? SectionItem.RunSlot)?.runFoldKey == sectionItem.runFoldKey) {
                        lastSlotItem++
                    }
                    SectionRun(
                        item = sectionItem,
                        shownSlots = sectionItem.slot..sectionItem.slot + lastSlotItem - item,
                        hasToggle = wholeSectionKind == null && sectionItem.isFoldable,
                        gridNames = gridNames,
                        foldedRuns = foldedRuns,
                        defaultLabels = defaultLabels,
                        headerStyle = headerStyle,
                        chevronSize = chevronSize,
                        runStyles = runStyles,
                        textMeasurements = textMeasurements,
                        notations = notations,
                        notation = notation,
                    )
                    item = lastSlotItem
                }
            }
            item++
        }
    }
}

@Composable
private fun SectionHeading(
    section: RenderSection.Lines,
    isHeaderShown: Boolean,
    backingPlace: BackingPlace?,
    isOnCard: Boolean,
    hasBody: Boolean,
    toggle: FoldToggle?,
    defaultLabels: DefaultSectionLabels,
    style: TextStyle,
    chevronSize: Dp,
    partPicker: NotationPartPicker?,
) {
    val header = section.header
    val wholeSectionKind = section.wholeFoldableKind
    // Grids headed by rows of their own (headedGrids) take the play chip over while the section is open; folded, its heading
    // keeps play alone, from its first grid, so that it is still played. Its name fills with all of its grids' bars.
    val isGridsHeaded = section.headedGrids() != null
    val controlsPlace = backingPlace.takeUnless { isGridsHeaded && hasBody }
    val wholeLabel = wholeSectionKind?.let { section.firstEnvironmentLabel ?: defaultLabels.labelOf(it, section.lines) }
    when {
        // A grid its backing plays is headed in read only mode too, its name alone, so that its play button has a place.
        header == null || !isHeaderShown -> if (wholeSectionKind != null && (toggle != null || backingPlace != null)) HeadingWithPartPicker(
            modifier = if (isOnCard) Modifier.padding(start = CARD_PADDING, top = CARD_PADDING, end = CARD_PADDING) else Modifier,
            picker = partPicker,
            style = style,
            headingOverhang = FOLD_TOGGLE_HORIZONTAL_PADDING,
            backingPlace = controlsPlace,
        ) {
            FoldToggleRow(
                kind = wholeSectionKind,
                label = wholeLabel.orEmpty(),
                toggle = toggle,
                style = style,
                chevronSize = chevronSize,
                backingPlace = backingPlace,
            )
        }

        isOnCard -> CardTitleRow(
            // The gap under the title belongs to the lines under it, so it is outside the row. A folded card is only its title.
            modifier = Modifier.padding(bottom = if (hasBody) CARD_HEADER_GAP else 0.dp),
            header = header,
            hasBody = hasBody,
            toggle = toggle,
            style = style,
            chevronSize = chevronSize,
            backingPlace = backingPlace,
            controlsPlace = controlsPlace,
        )

        else -> HeadingWithPartPicker(
            picker = partPicker,
            style = style,
            headingOverhang = HEADER_HORIZONTAL_PADDING,
            backingPlace = controlsPlace,
        ) {
            SectionHeaderPill(
                header = header,
                toggle = toggle,
                style = style,
                chevronSize = chevronSize,
                backingPlace = backingPlace,
                // A pill with no name would read as one more "Hide the section" among many, so it is named by its first line.
                chevronDescription = section.firstLyric?.takeIf { header == UNNAMED_SECTION_HEADER }?.let {
                    textResource(
                        if (toggle?.isExpanded == true) {
                            Res.string.song_details_section_collapse_starting
                        } else {
                            Res.string.song_details_section_expand_starting
                        },
                        it,
                    )
                },
            )
        }
    }
}

/**
 * The [shownSlots] of one run of tablature or grid lines, under the run's own toggle where it has one ([hasToggle], and
 * [foldedRuns] given): the toggle is drawn with the run's first slot, and a folded run draws nothing else. A grid of a
 * section whose grids are headed by rows of their own ([gridNames], by environment) is drawn under its row.
 */
@Composable
private fun SectionRun(
    item: SectionItem.RunSlot,
    shownSlots: IntRange,
    hasToggle: Boolean,
    gridNames: Map<Int, String>?,
    foldedRuns: FoldedRuns?,
    defaultLabels: DefaultSectionLabels,
    headerStyle: TextStyle,
    chevronSize: Dp,
    runStyles: RunStyles,
    textMeasurements: SongTextMeasurements,
    notations: SongNotations,
    notation: ChordNotation,
) {
    val (run, kind, _, slotCount, runFoldKey, tune) = item
    val runPlace = when (kind) {
        FoldableKind.GRID -> run.backedGridEnvironment()?.let { BackingPlace.Grids(listOf(it)) }
        FoldableKind.TAB -> run.backedTabEnvironment()?.let(BackingPlace::Tab)
        else -> null
    }?.takeIf { hasToggle }
    val runModifier = if (!hasToggle || (foldedRuns == null && runPlace == null)) {
        Modifier
    } else {
        val runLabel = run.first().environmentLabel ?: defaultLabels.labelOf(kind, run)
        if (0 in shownSlots) HeadingWithPartPicker(
            picker = notations.partPickerOf(tune),
            style = headerStyle,
            headingOverhang = FOLD_TOGGLE_HORIZONTAL_PADDING,
            backingPlace = runPlace,
        ) {
            FoldToggleRow(
                kind = kind,
                label = runLabel,
                toggle = foldedRuns?.let { FoldToggle(isExpanded = it.isShownExpanded(runFoldKey), onToggled = { it.toggle(runFoldKey) }) },
                style = headerStyle,
                chevronSize = chevronSize,
                backingPlace = runPlace,
            )
        }
        when {
            foldedRuns == null -> Modifier
            foldedRuns.isCollapsed(runFoldKey) -> return
            else -> Modifier.fadingIn(isFadingIn = foldedRuns.hasBeenToggled(runFoldKey), keepsLayer = true).foldingAway(foldedRuns, runFoldKey)
        }
    }
    val notationRun = if (kind == FoldableKind.VERBATIM) notations.of(tune) else null
    val geometry = rememberRunGeometry(item, runStyles, textMeasurements, notations, notation)
    // Music is laid out from the left whatever the song's direction: a grid's bars, a staff, a tune. Its toggle above is
    // the song's, and so is the edge it is drawn at, read here before the direction is left to right.
    val isAtEnd = LocalLayoutDirection.current == LayoutDirection.Rtl
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        when {
            // An ABC tune once it has been engraved, which until then (and where it cannot be) is the text below.
            notationRun != null -> {
                // Only the run's first piece tells a screen reader what it says, so only the chunk holding it describes it.
                val description = if (0 !in shownSlots) null else {
                    // The templates unfilled, filled by withTexts: the chord names and the words are the file's, never the formatter's.
                    val heading = run.first().environmentLabel ?: defaultLabels.labelOf(kind, run)
                    val chordsTemplate = textResource(Res.string.song_details_sheet_music_chords)
                    val wordsTemplate = textResource(Res.string.song_details_sheet_music_words)
                    remember(notationRun.reading, heading, chordsTemplate, wordsTemplate) { notationRun.reading.describedAs(heading, chordsTemplate, wordsTemplate) }
                }
                shownSlots.forEach { slot ->
                    SongNotationBlock(
                        modifier = runModifier.fillMaxWidth().runMarks(geometry, slot, isAtEnd),
                        run = notationRun,
                        description = description,
                        slot = slot,
                        isLastSlot = slot == slotCount - 1,
                        isAtEnd = isAtEnd,
                    )
                }
            }

            // Another program's notation is always preformatted text: a tied ABC line full of dashes could pass for a string
            // of a staff, and be drawn with strokes through it.
            kind == FoldableKind.TAB || kind == FoldableKind.VERBATIM -> {
                val lines = remember(run) { run.map { it.monospaceText.orEmpty() } }
                val rows = remember(lines, runStyles, textMeasurements, kind, notation) {
                    textMeasurements.tabRows(lines, runStyles, notation, isPreformatted = kind == FoldableKind.VERBATIM)
                }
                val tabLight = if (kind == FoldableKind.TAB) rememberTabRunLight(run, lines) else null
                shownSlots.forEach { slot ->
                    SongTabBlock(
                        // A tune's text tells where it was placed, which its first engraving is then made for.
                        modifier = runModifier.fillMaxWidth().runMarks(geometry, slot, isAtEnd).then(
                            if (slot == 0 && kind == FoldableKind.VERBATIM) Modifier.onSizeChanged { notations.placeText(tune, it.width) } else Modifier,
                        ),
                        lines = lines,
                        rows = rows,
                        slot = slot,
                        isLastSlot = slot == slotCount - 1,
                        isAtEnd = isAtEnd,
                        light = tabLight,
                    )
                }
            }

            else -> SongGridRun(
                modifier = runModifier.fillMaxWidth(),
                run = run,
                shownSlots = shownSlots,
                gridNames = gridNames.orEmpty(),
                geometry = geometry,
                isAtEnd = isAtEnd,
                styles = runStyles,
                textMeasurements = textMeasurements,
                headerStyle = headerStyle,
                chevronSize = chevronSize,
            )
        }
    }
}

/**
 * The title row of a section drawn on a card, which folds the section where it has anything to fold ([toggle]), pressed
 * as [FoldGestures] says. It is as wide as the card and pressed as a whole, with the chevron at its far end, since a
 * card has no pill to press. What it plays ([backingPlace]) has its backing's controls after its name ([controlsPlace]),
 * as they stand beside every heading; the row keeps their height with or without them, so that they
 * never make the card taller, and shows how far it has played as a header pill does ([sectionProgress]). Folded or not,
 * it is padded above and below as a header pill is, so that its name is centered in the progress and a folded chorus is as
 * tall as the folded sections around it. Its press and its progress are drawn inside the card's corners: all of them where
 * the card is only its title, with nothing under it ([hasBody]).
 */
@Composable
private fun CardTitleRow(
    modifier: Modifier = Modifier,
    header: String,
    hasBody: Boolean,
    toggle: FoldToggle?,
    style: TextStyle,
    chevronSize: Dp,
    backingPlace: BackingPlace?,
    controlsPlace: BackingPlace?,
) = FoldGestures(toggle = toggle) { gestures ->
    SectionTitle(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large.let { if (hasBody) it.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)) else it })
            .then(gestures)
            // Before the padding, so that the row fills from the card's own edge, top and start, as a pill does from its.
            .sectionProgress(backingPlace)
            // The backing's chips, which the row is as tall as, take their padding out of the row's.
            .padding(horizontal = CARD_PADDING, vertical = HEADER_VERTICAL_PADDING - BACKING_CHIP_VERTICAL_PADDING)
            .heightIn(min = backingChipHeight(style)),
        header = header,
        toggle = toggle,
        style = style,
        chevronSize = chevronSize,
        isChevronAtEnd = true,
        afterHeader = {
            GridBackingControls(place = controlsPlace, style = style)
        },
    )
}

private val INLINE_COMMENT_GAP = 12.dp
