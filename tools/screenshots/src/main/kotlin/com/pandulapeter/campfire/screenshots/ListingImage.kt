/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import com.pandulapeter.campfire.presentation.ui.theme.interFontFamily

/** A screen a listing image shows: its [bitmap] and the [kind] of frame it is drawn in. */
internal class FramedScreen(
    val bitmap: ImageBitmap,
    val kind: FrameKind,
) {
    val aspect get() = bitmap.width.toFloat() / bitmap.height
}

/**
 * One image of a store listing, drawn at a density of one so that a dp is a pixel of it: the app's purple running into
 * its icon's orange, [headline] in bold across the top, its lines broken as written, [chips] in a row under it, and
 * [screens], the one at the back first, in their frames in the room left below ([framePlacements]). The headline and
 * the chips are as large on every image of a row, but for a translation that would not fit, which is set smaller.
 * Where [isRightToLeft], the texts are set from the right and the screens placed from it.
 */
@Composable
internal fun ListingImage(
    headline: String,
    screens: List<FramedScreen>,
    isLight: Boolean,
    chips: List<ListingChip>,
    isRightToLeft: Boolean,
) = BoxWithConstraints(
    modifier = Modifier
        .fillMaxSize()
        .background(Brush.linearGradient(listOf(BRAND_PURPLE, BRAND_ORANGE), start = Offset.Zero, end = Offset.Infinite)),
) {
    val isWide = maxWidth > maxHeight
    val fontSize = if (isWide) minOf(maxWidth * 0.0445f, maxHeight * 0.071f) else minOf(maxWidth * 0.0924f, maxHeight * 0.05f)
    val chipTop = fontSize * if (isWide) 2.1f else 3.12f
    val deviceTop = fontSize * if (isWide) 3.2f else 4.6f
    ListingHeadline(
        modifier = Modifier.fillMaxWidth().offset(y = fontSize * 0.72f),
        headline = headline,
        fontSize = fontSize,
        availableWidth = maxWidth * TEXT_WIDTH,
        isRightToLeft = isRightToLeft,
    )
    ListingChips(
        modifier = Modifier.fillMaxWidth().offset(y = chipTop),
        chips = chips,
        fontSize = fontSize * 0.45f,
        availableWidth = maxWidth * TEXT_WIDTH,
        // The chips take the other theme than the screens', so that they stand apart from the app's own controls.
        isLight = !isLight,
        isRightToLeft = isRightToLeft,
    )
    framePlacements(
        screens = screens.map { FrameShape(kind = it.kind, aspect = it.aspect) },
        width = maxWidth,
        height = maxHeight,
        top = deviceTop,
        isRightToLeft = isRightToLeft,
    ).forEachIndexed { index, placement ->
        val screen = screens[index]
        DeviceFrame(
            modifier = Modifier.offset(x = placement.x, y = placement.y).wrapContentWidth(Alignment.Start, unbounded = true),
            kind = screen.kind,
            screen = screen.bitmap,
            screenWidth = placement.width / frameWidthPerScreenWidth(kind = screen.kind, aspect = screen.aspect),
            isLight = isLight,
            shadow = minOf(maxWidth, maxHeight) * 0.04f,
        )
    }
}

@Composable
private fun ListingHeadline(
    modifier: Modifier,
    headline: String,
    fontSize: Dp,
    availableWidth: Dp,
    isRightToLeft: Boolean,
) {
    val density = LocalDensity.current
    val style = TextStyle(
        color = Color.White,
        fontFamily = interFontFamily(),
        fontWeight = FontWeight.Bold,
        fontSize = with(density) { fontSize.toSp() },
        letterSpacing = (-0.045).em,
        lineHeight = 1.02.em,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        textAlign = TextAlign.Center,
        textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr,
    )
    val width = with(density) { rememberTextMeasurer().measure(headline, style, softWrap = false).size.width.toDp() }
    BasicText(
        modifier = modifier,
        text = headline,
        style = style.copy(fontSize = style.fontSize * fittingScale(width = width, available = availableWidth, text = headline)),
        softWrap = false,
    )
}

/**
 * How much smaller [text], [width] wide, has to be set to fit [available]: 1 where it already fits. One that comes out
 * much smaller than the other images' is warned of, which only shorter words fix.
 */
internal fun fittingScale(width: Dp, available: Dp, text: String): Float {
    val scale = if (width > available) available / width else 1f
    if (scale < SMALLEST_SCALE) println("warning: \"${text.replace('\n', ' ')}\" is set at ${(scale * 100).toInt()}% of its size")
    return scale
}

/** How much of the image's width its texts may take. */
private const val TEXT_WIDTH = 0.94f
private const val SMALLEST_SCALE = 0.8f

/** The app's purple and its icon's orange, which every image of the stores, the README, and the website runs between. */
internal val BRAND_PURPLE = Color(0xFF5A49CA)

internal val BRAND_ORANGE = Color(0xFFF57C00)
