/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The letters the field draws a line at a time stand where its own plain layout has them, which is where the caret, the
 * selection, and every mark read from that layout fall: where every letter of a line laid out alone with its highlighting
 * starts, in either direction, moved where the field draws the line, against where it starts in the field's layout of the
 * whole text, in the bundled monospaced font and the field's text style. Where a line's last letter ends is the field's
 * own: Skia gives the break after a right-to-left line a letter's width there, which the line alone has nothing for.
 */
internal class DrawnLettersTest {

    init {
        registerComposeUiRuntime()
    }

    private val density = Density(density = 2.625f, fontScale = 1.3f)
    private val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), density, LayoutDirection.Ltr)

    @Test
    fun `the letters of a left to right song are drawn where the field lays them out`() = assertDrawnWhereLaidOut(
        text = listOf(
            "{title: Drawn Letters}",
            "{start_of_verse: Verse 1}",
            "[Am]There is a [C]house in [D]New Or[F]leans  ",
            "They [*riff]call the [C]Rising [E7]Sun -> != == //",
            "\tA tab and trailing spaces\t   ",
            "[Ля]Ой ты, [Ми7]степь широкая, [Ré]Café du [Fa♯m]Monde",
            "Emoji 🔥 after a [G]chord and combining e\u0301 marks",
            "{comment: Soft 🎸 and 中文 in a comment}",
            "{x_campfire_style: Riff}",
            "[中]歌词在这里 [G]and on",
            "{end_of_verse}",
            "",
        ).joinToString("\r\n"),
        isRightToLeft = false,
    )

    @Test
    fun `the letters of a right to left song are drawn where the field lays them out`() = assertDrawnWhereLaidOut(
        text = listOf(
            "{title: שיר בדיקה}",
            "{start_of_verse: בית}",
            "[Am]הנה מה [C]טוב ומה [G]נעים  ",
            "[לה]שבת אחים [מי7]גם יחד",
            "{comment: חזרה פעמיים}",
            "[*ריף]עוד [Am]יבוא שלום עלינו",
            "Mixed [Am]English עם עברית [E7]and back",
            "{end_of_verse}",
        ).joinToString("\n"),
        isRightToLeft = true,
    )

    private fun assertDrawnWhereLaidOut(text: String, isRightToLeft: Boolean) {
        val style = Typography().bodyLarge.copy(
            fontFamily = monospaceFontFamily,
            textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr,
        )
        val layoutDirection = if (isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr
        val tokens = ChordProHighlighter.highlight(text, null).tokens
        // The field's own layout: only the kept weights and slants (FieldFontStyles), in a pane wider than the text.
        val fieldLayout = measurer.measure(
            text = AnnotatedString(text, keptFontStyles(text, tokens, STYLES)),
            style = style,
            constraints = Constraints(minWidth = 4_000),
            layoutDirection = layoutDirection,
        )
        val lineLayouts = LineLayouts(measurer)
        lineLayouts.startDrawing(style = style, density = density, layoutDirection = layoutDirection)
        val search = SearchHighlights(matchStarts = listOf(text.indexOf("[C]"), text.lastIndexOf("[G]")), length = 4, currentIndex = 1)
        val problems = listOf(FieldProblem(range = text.indexOf("{start") until text.indexOf("{start") + 9, reason = REASON))
        val misplaced = mutableListOf<String>()
        (0 until fieldLayout.lineCount).forEach { line ->
            val drawn = lineLayouts.drawnLine(fieldLayout, line) { start, end ->
                lineSpans(
                    start = start,
                    end = end,
                    textLength = text.length,
                    tokens = tokens,
                    problems = problems,
                    search = search,
                    composing = TextRange(start, minOf(start + 3, end)),
                    styles = STYLES,
                )
            }
            val start = fieldLayout.getLineStart(line)
            val lineText = drawn.layout.layoutInput.text.text
            lineText.indices.forEach { offset ->
                listOf(true, false).forEach { isPrimary ->
                    val laidOut = fieldLayout.getHorizontalPosition(start + offset, usePrimaryDirection = isPrimary)
                    val drawnAt = drawn.topLeft.x + drawn.layout.getHorizontalPosition(offset, usePrimaryDirection = isPrimary)
                    if (abs(laidOut - drawnAt) >= TOLERANCE) {
                        misplaced += "Letter $offset of \"$lineText\" is drawn at $drawnAt, laid out at $laidOut."
                    }
                }
            }
            assertTrue(abs(fieldLayout.getLineBaseline(line) - drawn.topLeft.y - drawn.layout.firstBaseline) < TOLERANCE)
        }
        lineLayouts.finishDrawing()
        assertTrue(misplaced.isEmpty(), misplaced.joinToString("\n"))
    }
}

private val monospaceFontFamily = FontFamily(
    listOf("jetbrains_mono_regular" to FontWeight.Normal, "jetbrains_mono_bold" to FontWeight.Bold).map { (name, weight) ->
        Font(
            identity = name,
            data = File(System.getProperty("campfire.presentationResources"), "commonMain/composeResources/font/$name.ttf").readBytes(),
            weight = weight,
        )
    },
)

private val STYLES = ChordProFieldStyles.of(
    primaryColor = Color.Blue,
    chordColor = Color.Red,
    secondaryColor = Color.Gray,
    outlineColor = Color.LightGray,
    errorColor = Color.Magenta,
    searchMatchColor = Color.Yellow,
    currentSearchMatchColor = Color.Green,
    onCurrentSearchMatchColor = Color.White,
)

private val REASON = FieldProblem.Reason.Notation("Bad")

/** Within a pixel's fraction: the line alone is placed at a fractional offset the field's layout rounds no differently. */
private const val TOLERANCE = 0.01f
