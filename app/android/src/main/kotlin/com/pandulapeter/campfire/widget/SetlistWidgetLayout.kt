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

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.lazy.items
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.TextAlign
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.pandulapeter.campfire.R
import com.pandulapeter.campfire.presentation.ui.widget.SetlistWidgetContent
import com.pandulapeter.campfire.presentation.ui.widget.WidgetSnapshot
import com.pandulapeter.campfire.presentation.ui.widget.setlistContent

/**
 * The setlist widget: the setlist's title and how far away its day is, and its songs in a list that scrolls, as the
 * random picks widget lists its picks, each opening the setlist at it; or the snapshot's sentence saying why there is no
 * setlist. The rest of the widget opens the content's link (the app, before it ever wrote a snapshot).
 */
@Composable
internal fun SetlistWidgetLayout(
    snapshot: WidgetSnapshot?,
    pinnedFileName: String?,
    todayEpochDay: Long,
) {
    val content = snapshot?.setlistContent(pinnedFileName = pinnedFileName, todayEpochDay = todayEpochDay)
    // A setlist's list runs to the widget's bottom edge, cut off by it, its own last row carrying the padding.
    val bottomPadding = if (content is SetlistWidgetContent.Shown && content.songs.isNotEmpty()) 0 else WIDGET_PADDING
    Column(modifier = GlanceModifier.widgetBackground(bottomPadding = bottomPadding).clickable(openLinkAction(content?.link))) {
        when (content) {
            is SetlistWidgetContent.Shown -> Setlist(
                content = content,
                label = snapshot.strings.nextGig.takeIf { pinnedFileName == null },
                emptyText = snapshot.strings.emptySetlist,
                showAllText = snapshot.strings.showAll,
                isMirrored = snapshot.isMirrored(),
            )
            is SetlistWidgetContent.Message -> WidgetMessage(text = content.text)
            null -> WidgetMessage(text = LocalContext.current.getString(R.string.widget_open_app))
        }
    }
}

/**
 * [content]: its header, the part that tells it from the random picks widget (its title under [label], Next gig where the
 * widget is not pinned to the setlist, then how far away its day is, the day itself adding nothing), over its songs in the
 * random picks widget's rows, each numbered by its place in the setlist, or [emptyText] where it has none. A setlist too
 * long for a widget ([MAX_LISTED_SONGS]) ends in a row that opens it, reading [showAllText].
 */
@Composable
private fun ColumnScope.Setlist(
    content: SetlistWidgetContent.Shown,
    label: String?,
    emptyText: String,
    showAllText: String,
    isMirrored: Boolean,
) {
    SetlistHeader(content = content, label = label, textAlign = textAlignOf(isMirrored))
    if (content.songs.isEmpty()) {
        if (emptyText.isNotEmpty()) WidgetMessage(text = emptyText)
    } else {
        val songs = content.listedSongs
        val covers = rememberWidgetCovers(songs.mapNotNullTo(mutableSetOf()) { it.cover })
        WidgetSongList {
            val numberDigits = songs.maxOf { it.number }.toString().length
            items(songs) { song ->
                WidgetSongRow(
                    title = song.title,
                    artist = song.artist,
                    cover = song.cover?.let(covers::get),
                    number = song.number,
                    link = song.link,
                    isMirrored = isMirrored,
                    numberDigits = numberDigits,
                )
            }
            if (content.leavesSongsOut && showAllText.isNotEmpty()) {
                item { ShowAllRow(text = showAllText.replace("%1\$d", content.songs.size.toString()), link = content.link) }
            }
        }
    }
}

/** The last row of a list that leaves songs out, opening the whole setlist ([link]), as the widget outside its songs does. */
@Composable
private fun ShowAllRow(
    text: String,
    link: String,
) = Box(
    modifier = GlanceModifier
        .fillMaxWidth()
        .height(RandomPicksWidgetMetrics.ROW_HEIGHT.dp)
        .clickable(openLinkAction(link))
        .padding(horizontal = WIDGET_PADDING.dp),
    contentAlignment = Alignment.Center,
) {
    Text(
        text = text,
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
    )
}

@Composable
private fun SetlistHeader(
    content: SetlistWidgetContent.Shown,
    label: String?,
    textAlign: TextAlign,
) = Column(modifier = GlanceModifier.fillMaxWidth().padding(horizontal = WIDGET_PADDING.dp)) {
    if (label != null) {
        Text(
            modifier = GlanceModifier.fillMaxWidth(),
            text = label,
            maxLines = 1,
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = textAlign),
        )
    }
    Text(
        modifier = GlanceModifier.fillMaxWidth(),
        text = content.title,
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = textAlign),
    )
    if (content.relativeDay.isNotBlank()) {
        Text(
            modifier = GlanceModifier.fillMaxWidth(),
            text = content.relativeDay,
            maxLines = 1,
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp, textAlign = textAlign),
        )
    }
}
