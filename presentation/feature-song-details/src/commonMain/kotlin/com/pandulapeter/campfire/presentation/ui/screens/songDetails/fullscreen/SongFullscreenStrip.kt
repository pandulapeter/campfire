/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_blackout
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.resources.ic_audience_screen
import com.pandulapeter.campfire.presentation.resources.ic_fullscreen_exit
import com.pandulapeter.campfire.presentation.resources.ic_visibility_off
import com.pandulapeter.campfire.presentation.resources.song_details_fullscreen_leave
import com.pandulapeter.campfire.presentation.resources.song_details_up_next
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.drawnLineHeight
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.NameBeforeNote
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.NextSong
import org.jetbrains.compose.resources.painterResource

/**
 * What is left of the app bar in the fullscreen mode, as low as one line of text: the [song] read and the way out of the
 * mode ([onLeave]). While a step past the song's end waits for the press that confirms it, the strip says which song that
 * press goes to ([nextSong]) in the setlist's pager bar's place, and goes on to it when selected ([onConfirmNextSong]).
 * [controls] are the song's own (`SongFullscreenControls`). The audience screen keeps its mark here, as nothing else on the screen would say that there is one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongFullscreenStrip(
    song: FullscreenSong,
    nextSong: NextSong?,
    audienceController: AudienceController,
    controls: @Composable RowScope.() -> Unit,
    onConfirmNextSong: () -> Unit,
    onLeave: () -> Unit,
) {
    val background by animateColorAsState(if (nextSong == null) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.secondaryContainer)
    val lineHeight = with(LocalDensity.current) { drawnLineHeight(MaterialTheme.typography.labelLarge) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .height(maxOf(MIN_HEIGHT, lineHeight + VERTICAL_PADDING * 2)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            targetState = nextSong to song,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentAlignment = Alignment.CenterStart,
        ) { (next, shownSong) ->
            if (next == null) {
                SongLine(modifier = Modifier.padding(start = HORIZONTAL_PADDING), song = shownSong)
            } else {
                StripText(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onConfirmNextSong)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .padding(start = HORIZONTAL_PADDING)
                        .wrapContentHeight(),
                    text = textResource(Res.string.song_details_up_next, next.title).let { title -> next.breaks?.let { listOf(title, it).joinIsolated(SEPARATOR) } ?: title },
                )
            }
        }
        controls()
        AudienceMark(audienceController)
        // The touch target is taller than the strip and hangs over the edges of it, so only its width is laid out.
        Box(modifier = Modifier.width(STRIP_TOUCH_TARGET), contentAlignment = Alignment.Center) {
            CampfireIconButton(
                modifier = Modifier.requiredSize(STRIP_TOUCH_TARGET),
                iconModifier = Modifier.size(STRIP_ICON_SIZE),
                icon = painterResource(Res.drawable.ic_fullscreen_exit),
                label = stringResource(Res.string.song_details_fullscreen_leave),
                shortcut = KeyShortcut.FULLSCREEN,
                onClick = onLeave,
            )
        }
    }
}

/** What the strip says of the song read: its [name], led by its place in the setlist, and how it sounds ([note]). */
internal data class FullscreenSong(val name: String, val note: String?)

/** The [FullscreenSong] of a song titled [title] at [position] in its setlist, sounding in [key] with a capo as [capo] says, with the note on that place ([placeNote]). */
internal fun fullscreenSongOf(title: String, position: String?, key: String?, capo: String?, placeNote: String? = null) = FullscreenSong(
    name = listOfNotNull(position, title, placeNote?.takeIf { it.isNotBlank() }).joinIsolated(SEPARATOR),
    note = listOfNotNull(key, capo).takeIf { it.isNotEmpty() }?.joinIsolated(SEPARATOR),
)

@Composable
private fun SongLine(modifier: Modifier = Modifier, song: FullscreenSong) = NameBeforeNote(
    modifier = modifier.fillMaxHeight().wrapContentHeight(),
    name = { StripText(modifier = Modifier.semantics { heading() }, text = song.name) },
    separator = { if (song.note != null) StripText(modifier = Modifier.clearAndSetSemantics {}, text = SEPARATOR, isQuiet = true) },
    note = { isNameLeftOut ->
        if (song.note != null) {
            val spokenSeparator = listSeparator()
            StripText(
                modifier = Modifier.semantics {
                    if (isNameLeftOut()) {
                        contentDescription = song.name + spokenSeparator + song.note
                        heading()
                    }
                },
                text = song.note,
                isQuiet = true,
            )
        }
    },
)

@Composable
private fun StripText(modifier: Modifier = Modifier, text: String, isQuiet: Boolean = false) = Text(
    modifier = modifier,
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = if (isQuiet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun AudienceMark(controller: AudienceController) {
    val target by controller.target.collectAsStateWithLifecycle()
    val isBlackedOut by controller.isBlackedOut.collectAsStateWithLifecycle()
    if (target == null) return
    Icon(
        modifier = Modifier.padding(start = 8.dp).size(STRIP_ICON_SIZE),
        painter = painterResource(if (isBlackedOut) Res.drawable.ic_visibility_off else Res.drawable.ic_audience_screen),
        contentDescription = stringResource(if (isBlackedOut) Res.string.audience_blackout else Res.string.audience_screen),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private const val SEPARATOR = " · "

private val MIN_HEIGHT = 28.dp
private val VERTICAL_PADDING = 4.dp
private val HORIZONTAL_PADDING = 16.dp
internal val STRIP_ICON_SIZE = 20.dp
internal val STRIP_TOUCH_TARGET = 48.dp
