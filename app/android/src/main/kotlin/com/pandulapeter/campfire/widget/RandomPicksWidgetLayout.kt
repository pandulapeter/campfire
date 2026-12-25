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
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.lazy.items
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.pandulapeter.campfire.R
import com.pandulapeter.campfire.presentation.ui.widget.RandomPicksContent
import com.pandulapeter.campfire.presentation.ui.widget.RandomPicksFilter
import com.pandulapeter.campfire.presentation.ui.widget.WidgetSnapshot
import com.pandulapeter.campfire.presentation.ui.widget.randomPicksContent

/**
 * The random picks widget: a header with the snapshot's Random picks and the
 * button that draws again where that can change the picks, then the [count] songs drawn by [seed] from those [filter]
 * leaves, scrolling ([WidgetSongList]), or the snapshot's sentence where there is nothing to draw from. Too short for the
 * header, it shows the first song alone, with the button beside it. Anywhere but a song opens the app.
 */
@Composable
internal fun RandomPicksWidgetLayout(
    snapshot: WidgetSnapshot?,
    seed: Long,
    count: Int,
    filter: RandomPicksFilter,
) {
    val height = LocalSize.current.height.value
    val content = snapshot?.randomPicksContent(count = count, seed = seed, filter = filter)
    val shuffleDescription = snapshot?.strings?.drawNewPicks.takeIf { (content as? RandomPicksContent.Picks)?.canDrawAgain == true }
    val isMirrored = snapshot.isMirrored()
    if (RandomPicksWidgetMetrics.isCompact(height)) {
        CompactLayout(snapshot = snapshot, content = content, shuffleDescription = shuffleDescription, isMirrored = isMirrored)
    } else {
        FullLayout(snapshot = snapshot, content = content, shuffleDescription = shuffleDescription, isMirrored = isMirrored)
    }
}

/** The header over the songs, or over the sentence where there are none. */
@Composable
private fun FullLayout(
    snapshot: WidgetSnapshot?,
    content: RandomPicksContent?,
    shuffleDescription: String?,
    isMirrored: Boolean,
) = Column(
    modifier = GlanceModifier
        .widgetBackground(bottomPadding = if (content is RandomPicksContent.Picks) 0 else WIDGET_PADDING)
        .clickable(openLinkAction(snapshot?.homeLink)),
) {
    Header(
        title = snapshot?.strings?.randomPicks ?: LocalContext.current.getString(R.string.widget_random_picks_name),
        shuffleDescription = shuffleDescription,
        isMirrored = isMirrored,
    )
    if (content is RandomPicksContent.Picks) {
        val covers = rememberWidgetCovers(content.songs.mapNotNullTo(mutableSetOf()) { it.cover })
        WidgetSongList {
            items(content.songs) { song ->
                WidgetSongRow(title = song.title, artist = song.artist, cover = song.cover?.let(covers::get), number = null, link = song.link, isMirrored = isMirrored)
            }
        }
    } else {
        RandomPicksMessage(content)
    }
}

/**
 * The first song alone, or the sentence, centered in a widget as short as one of the launcher's cells, which is taller
 * than a row; a launcher resizing from [FullLayout] also reuses none of its header's views in another kind of container.
 */
@Composable
private fun CompactLayout(
    snapshot: WidgetSnapshot?,
    content: RandomPicksContent?,
    shuffleDescription: String?,
    isMirrored: Boolean,
) = Box(
    modifier = GlanceModifier
        .widgetBackground(topPadding = RandomPicksWidgetMetrics.COMPACT_PADDING, bottomPadding = RandomPicksWidgetMetrics.COMPACT_PADDING)
        .clickable(openLinkAction(snapshot?.homeLink)),
    contentAlignment = Alignment.Center,
) {
    val song = (content as? RandomPicksContent.Picks)?.songs?.first()
    if (song != null) {
        val covers = rememberWidgetCovers(setOfNotNull(song.cover))
        CompactPick(song = song, cover = song.cover?.let(covers::get), shuffleDescription = shuffleDescription, isMirrored = isMirrored)
    } else {
        RandomPicksMessage(content)
    }
}

/** The sentence [content] shows instead of songs, or the one that asks to open the app where there is no snapshot yet. */
@Composable
private fun RandomPicksMessage(content: RandomPicksContent?) =
    WidgetMessage(text = (content as? RandomPicksContent.Message)?.text ?: LocalContext.current.getString(R.string.widget_open_app))

/** The compact layout's one [song] with its [cover], and the button that draws again beside it where [shuffleDescription] is given. */
@Composable
private fun CompactPick(
    song: WidgetSnapshot.Song,
    cover: Bitmap?,
    shuffleDescription: String?,
    isMirrored: Boolean,
) = Row(
    modifier = GlanceModifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (isMirrored) ShuffleButton(shuffleDescription)
    WidgetSongRow(
        modifier = GlanceModifier.defaultWeight(),
        title = song.title,
        artist = song.artist,
        cover = cover,
        number = null,
        link = song.link,
        isMirrored = isMirrored,
    )
    if (!isMirrored) ShuffleButton(shuffleDescription)
}

/**
 * The widget's title, and the button that draws again where [shuffleDescription], its label, is given: after the title,
 * or before it where the widget [isMirrored].
 */
@Composable
private fun Header(
    title: String,
    shuffleDescription: String?,
    isMirrored: Boolean,
) = Row(
    modifier = GlanceModifier.fillMaxWidth().height(RandomPicksWidgetMetrics.HEADER_HEIGHT.dp).padding(horizontal = WIDGET_PADDING.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (isMirrored) ShuffleButton(shuffleDescription)
    Text(
        modifier = GlanceModifier.defaultWeight(),
        text = title,
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = textAlignOf(isMirrored)),
    )
    if (!isMirrored) ShuffleButton(shuffleDescription)
}

@Composable
private fun ShuffleButton(description: String?) {
    if (description != null) {
        CircleIconButton(
            modifier = GlanceModifier.size(RandomPicksWidgetMetrics.HEADER_HEIGHT.dp),
            imageProvider = ImageProvider(R.drawable.ic_widget_shuffle),
            contentDescription = description,
            onClick = actionRunCallback<ShuffleAction>(),
            backgroundColor = null,
            contentColor = GlanceTheme.colors.primary,
        )
    }
}
