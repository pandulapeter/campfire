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

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_campfire
import com.pandulapeter.campfire.presentation.ui.theme.interFontFamily
import org.jetbrains.compose.resources.painterResource

/**
 * [composition] drawn at a density of 1, so that a dp is a pixel of it: its background, then its
 * elements back to front, a screen showing the render of its slot in [screens] in a light frame where [lightSlots] has
 * its slot, and a caption its text in [texts], the image's language's. Where [isRightToLeft], that text is set from the
 * right and every element's place and tilt are mirrored, as the screens themselves are, so that each shows and hides the
 * same of itself as in the other languages.
 */
@Composable
internal fun CompositionImage(
    composition: Composition,
    screens: Map<Int, ImageBitmap>,
    lightSlots: Set<Int>,
    texts: Map<String, ListingText>,
    isRightToLeft: Boolean,
) = Box(
    modifier = Modifier
        .fillMaxSize()
        .clip(RoundedCornerShape(composition.cornerRadius.dp))
        .drawBehind { drawRect(composition.background.brush(size.width, size.height)) },
) {
    composition.elements.forEach { element ->
        val x = if (isRightToLeft) composition.widthPx - element.x - element.width else element.x
        Box(
            modifier = Modifier.offset(x.dp, element.y.dp).requiredSize(element.width.dp, element.height.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (element) {
                is Composition.Screen -> {
                    val screen = screens.getValue(element.slot)
                    val aspect = screen.width.toFloat() / screen.height
                    DeviceFrame(
                        modifier = Modifier.rotate(if (isRightToLeft) -element.rotation else element.rotation),
                        kind = element.kind,
                        screen = screen,
                        screenWidth = minOf(
                            element.width / frameWidthPerScreenWidth(kind = element.kind, aspect = aspect),
                            element.height / frameHeightPerScreenWidth(kind = element.kind, aspect = aspect),
                        ).dp,
                        isLight = element.slot in lightSlots,
                    )
                }
                is Composition.Logo -> Image(
                    painter = painterResource(Res.drawable.ic_campfire),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color.White),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                is Composition.Caption -> BasicText(
                    text = texts.getValue(element.textId).headline,
                    style = TextStyle(
                        color = Color.White,
                        fontFamily = interFontFamily(),
                        fontWeight = FontWeight.Normal,
                        fontSize = with(LocalDensity.current) { element.size.dp.toSp() },
                        letterSpacing = (-0.05).em,
                        textAlign = TextAlign.Center,
                        textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr,
                    ),
                )
            }
        }
    }
}

/** The background's brush on a canvas of [width] by [height]: a radial one reaches past the middle of its longer side. */
private fun Composition.Background.brush(width: Float, height: Float) = when (this) {
    Composition.Background.LINEAR -> Brush.linearGradient(listOf(BRAND_PURPLE, BRAND_ORANGE), start = Offset.Zero, end = Offset(width, height))
    Composition.Background.RADIAL_PURPLE -> radial(BRAND_PURPLE, BRAND_ORANGE, width, height)
}

private fun radial(middle: Color, edge: Color, width: Float, height: Float) =
    Brush.radialGradient(listOf(middle, edge), center = Offset(width / 2, height / 2), radius = maxOf(width, height) * 0.6f)
