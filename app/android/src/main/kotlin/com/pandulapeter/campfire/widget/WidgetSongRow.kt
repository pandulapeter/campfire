/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.widget

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.layout.wrapContentHeight
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.pandulapeter.campfire.R

/**
 * A song both widgets list: its [title] and [artist] (none where blank), after its [cover] where it has one, as the songs
 * list's rows have it (nothing in its place where it has none), and after its [number] in a setlist where there is one,
 * opening [link]. The row spans the widget from edge to edge, so that its touch feedback does too, and carries the
 * widget's side padding inside itself; where the widget [isMirrored], the number and the cover come after the text. The numbers'
 * column is as wide as [numberDigits] digits, the most a number of the list has, so that a list's numbers start where
 * the header's text does and its titles all start in one line.
 */
@Composable
internal fun WidgetSongRow(
    modifier: GlanceModifier = GlanceModifier.fillMaxWidth(),
    title: String,
    artist: String,
    cover: Bitmap?,
    number: Int?,
    link: String,
    isMirrored: Boolean,
    numberDigits: Int = 1,
) = Row(
    modifier = modifier
        .wrapContentHeight()
        .clickable(openLinkAction(link))
        .padding(horizontal = WIDGET_PADDING.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    // The row's least height: a larger font size grows the row, sized by the launcher's own, rather than cutting the artist off.
    Spacer(modifier = GlanceModifier.width(0.dp).height(RandomPicksWidgetMetrics.ROW_HEIGHT.dp))
    val hasArtist = artist.isNotBlank()
    if (number != null && !isMirrored) {
        SongNumber(number = number, digits = numberDigits)
        Spacer(modifier = GlanceModifier.width(NUMBER_GAP.dp))
    }
    if (cover != null && !isMirrored) {
        SongCover(cover)
        Spacer(modifier = GlanceModifier.width(COVER_GAP.dp))
    }
    Column(modifier = GlanceModifier.defaultWeight()) {
        val textAlign = textAlignOf(isMirrored)
        Text(
            modifier = GlanceModifier.fillMaxWidth(),
            text = title,
            maxLines = 1,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = TITLE_SIZE.sp, fontWeight = FontWeight.Medium, textAlign = textAlign),
        )
        if (hasArtist) {
            Text(
                modifier = GlanceModifier.fillMaxWidth(),
                text = artist,
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = ARTIST_SIZE.sp, textAlign = textAlign),
            )
        }
    }
    if (cover != null && isMirrored) {
        Spacer(modifier = GlanceModifier.width(COVER_GAP.dp))
        SongCover(cover)
    }
    if (number != null && isMirrored) {
        Spacer(modifier = GlanceModifier.width(NUMBER_GAP.dp))
        SongNumber(number = number, digits = numberDigits)
    }
}

/**
 * A setlist song's number in a column of [digits] digits, starting at the widget's padding as the header's text does,
 * centered in it both ways: on the row's height like the cover beside it, and across the column.
 */
@Composable
private fun SongNumber(
    number: Int,
    digits: Int,
) = Text(
    modifier = GlanceModifier.width(
        when (digits) {
            1 -> R.dimen.widget_number_width_one_digit
            2 -> R.dimen.widget_number_width_two_digits
            else -> R.dimen.widget_number_width_three_digits
        },
    ),
    text = number.toString(),
    maxLines = 1,
    style = TextStyle(color = GlanceTheme.colors.primary, fontSize = TITLE_SIZE.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
)

/**
 * A song's cover, cropped to a square with the songs list's rounded corners from Android 12, and square before it, as
 * the widget itself is there. The cover is decoration beside the title, which says what the row is.
 */
@Composable
private fun SongCover(cover: Bitmap) = Image(
    modifier = GlanceModifier.size(COVER_SIZE.dp).cornerRadius(COVER_CORNER_RADIUS.dp),
    provider = ImageProvider(cover),
    contentDescription = null,
    contentScale = ContentScale.Crop,
)

private const val NUMBER_GAP = 8

/** A little smaller than the songs list's two-line cover, to leave the rows packed as they are. */
private const val COVER_SIZE = 36
private const val COVER_CORNER_RADIUS = 8
private const val COVER_GAP = 12
private const val TITLE_SIZE = 14
private const val ARTIST_SIZE = 12
