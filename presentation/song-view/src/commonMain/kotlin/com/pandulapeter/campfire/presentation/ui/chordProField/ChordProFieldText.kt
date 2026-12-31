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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState
import com.pandulapeter.campfire.presentation.ui.theme.LocalMonospaceFontFamily

/**
 * The letters of a ChordPro field and what is drawn with them, the one way [ChordProTextField] and [ChordProLinesField]
 * lay them out: the monospaced text in the song's direction ([isRightToLeft]), laid out by the field with next to no
 * styles ([FieldFontStyles]) and drawn over it a line at a time with its [highlighting] ([highlightedLines]), what the
 * user types paired and formatted ([FieldInput]), and inside the margins the reason of a problem a mouse rests on or the
 * caret is in, and what a backing plays ([heard]). The scrolling around it is the caller's ([modifier]), which
 * [scrollState] and [horizontalScrollState] name so that a drag of either hides the caret's tooltip, and the lines the
 * vertical one shows are the ones drawn.
 */
@Composable
internal fun ChordProFieldText(
    modifier: Modifier,
    textFieldState: TextFieldState,
    text: State<String>,
    isRightToLeft: Boolean,
    isCompactTyping: Boolean,
    scrollState: ScrollState,
    horizontalScrollState: ScrollState,
    highlighting: FieldHighlighting,
    heard: () -> HeardHighlights?,
    textLayout: TextLayoutHolder,
    leftMargin: Dp,
    rightMargin: Dp,
    bottomMargin: Dp,
) {
    val caret = remember(textFieldState, text, scrollState, horizontalScrollState) {
        FieldCaret(textFieldState = textFieldState, text = text, scrollState = scrollState, horizontalScrollState = horizontalScrollState)
    }
    val textStyle = fieldTextStyle(isCompactTyping = isCompactTyping, isRightToLeft = isRightToLeft)
    val fontStyles = remember(highlighting) { FieldFontStyles(tokenCache = highlighting.tokenCache, styles = highlighting.styles) }
    val overlayState = LocalOverlayState.current
    ProvideFieldEnvironment(isRightToLeft = isRightToLeft) {
        BasicTextField(
            // Android's own menu is emptied rather than asked for through the toolbar above.
            modifier = modifier.filterTextContextMenuComponents { !overlayState.isAnyMenuOpen },
            state = textFieldState,
            interactionSource = caret.interactionSource,
            // Laid out to place the caret and the selection, but never seen: the letters are drawn by highlightedLines.
            textStyle = textStyle.copy(color = Color.Transparent),
            // Autocorrect and automatic capitalization fight with a format whose words are "[Am]" and "{start_of_verse}".
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            lineLimits = TextFieldLineLimits.MultiLine(),
            inputTransformation = FieldInput,
            outputTransformation = fontStyles,
            onTextLayout = { getResult -> textLayout.getResult = getResult },
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            // The margins are part of the field rather than of the scrolling around it, so that the field starts at the
            // edge of what it is scrolled in: the focus brings a field wider than the pane into view by its start edge,
            // which would scroll a margin outside it out of sight on every tap that places the caret.
            decorator = { innerTextField ->
                FieldMargins(
                    left = leftMargin,
                    right = rightMargin,
                    bottom = bottomMargin,
                    problems = { highlighting.problems()?.problemsIn(textFieldState.text).orEmpty() },
                    heard = heard,
                    letters = Modifier.highlightedLines(
                        highlighting = highlighting,
                        style = textStyle,
                        scrollState = scrollState,
                        composing = { textFieldState.composition },
                        layout = { textLayout.getResult() },
                    ),
                    textLayout = textLayout,
                    caret = caret,
                    innerTextField = innerTextField,
                )
            },
        )
    }
}

/** The height of a line typed into in a short window, see [fieldTextStyle]. */
val COMPACT_TYPING_LINE_HEIGHT = 18.sp

/** What the user puts into the field: a typed bracket paired, a pasted chord sheet formatted. */
private val FieldInput = BracketPairing.then(PastedTextFormatting)

/**
 * The field's letters: the theme's body text in the monospaced font, the song's direction for every line. The landscape
 * keyboard leaves the smallest phone about 150 dp, much of it taken by the 48 dp title row and the field's padding, so
 * [isCompactTyping] tightens the leading, which fits three lines in what is left without making the letters any smaller.
 * Every line is in the song's direction, a directive or a chord-only line too, as the reader lays them out: a Hebrew
 * lyric between two chords then reads in its order, with each `[Am]` and `{...}` a left-to-right run inside it. A
 * directive line cannot be kept left to right on its own: a paragraph style per line, the one way an output
 * transformation could, lays every such line out as a paragraph of its own, which shows an empty line after each of them.
 */
@Composable
private fun fieldTextStyle(isCompactTyping: Boolean, isRightToLeft: Boolean): TextStyle {
    val bodyLarge = MaterialTheme.typography.bodyLarge
    return bodyLarge.copy(
        lineHeight = if (isCompactTyping) COMPACT_TYPING_LINE_HEIGHT else bodyLarge.lineHeight,
        fontFamily = LocalMonospaceFontFamily.current,
        color = MaterialTheme.colorScheme.onSurface,
        textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr,
    )
}

/** What [FieldMargins] follows the caret by, for the reason of the problem it is moved into ([FollowCaretProblem]). */
private class FieldCaret(
    val textFieldState: TextFieldState,
    val text: State<String>,
    val scrollState: ScrollState,
    val horizontalScrollState: ScrollState,
) {
    val interactionSource = MutableInteractionSource()
}

/**
 * The field's margins around its text, with the reason of the problem a mouse rests on or the caret is in in a tooltip
 * over it, what a backing plays drawn behind it, and its [letters] drawn over it: all inside the margins, where the
 * coordinates are the text layout's.
 */
@Composable
private fun FieldMargins(
    left: Dp,
    right: Dp,
    bottom: Dp,
    problems: () -> List<FieldProblem>,
    heard: () -> HeardHighlights?,
    letters: Modifier,
    textLayout: TextLayoutHolder,
    caret: FieldCaret,
    innerTextField: @Composable () -> Unit,
) {
    val problemHover = remember { ProblemHover() }
    FollowCaretProblem(
        hover = problemHover,
        textFieldState = caret.textFieldState,
        text = caret.text,
        fieldInteractions = caret.interactionSource,
        scrollState = caret.scrollState,
        horizontalScrollState = caret.horizontalScrollState,
        problems = problems,
        layout = { textLayout.getResult() },
    )
    NameHoveredProblem(hover = problemHover, problems = problems, layout = { textLayout.getResult() })
    Box(
        modifier = Modifier
            .absolutePadding(left = left, right = right, bottom = bottom)
            .problemHover(problemHover)
            .heardHighlights(heard = heard, layout = { textLayout.getResult() })
            .then(letters),
        propagateMinConstraints = true,
    ) {
        innerTextField()
        ProblemTooltip(problemHover)
    }
}

/**
 * Lays the field out in the song's own direction, with a menu that stays closed once the typing closed it and is put
 * away while a menu of the app is open, which the platform would draw it over (the editor's toolbar's, over the field).
 */
@Composable
private fun ProvideFieldEnvironment(
    isRightToLeft: Boolean,
    content: @Composable () -> Unit,
) = CompositionLocalProvider(
    LocalLayoutDirection provides if (isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
    LocalTextToolbar provides rememberCoveredTextToolbar(rememberSteadyTextToolbar()),
    content = content,
)
