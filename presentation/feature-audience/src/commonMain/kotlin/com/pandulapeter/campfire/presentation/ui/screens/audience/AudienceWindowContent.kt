/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_fill_screen
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.theme.AudienceFonts
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * The [AudienceScreen] in a window of its own, which whoever sets the evening up drags to the other screen and has fill
 * it: with the button, there only while the pointer moves over a window that fills none, or with a double click. The button
 * never shows by itself nor over a filled screen, since an audience would be reading it: a double click takes the screen back
 * ([onFillScreenChange]), to a window that can be moved and closed, as the keys of the platform do.
 *
 * @param hiddenPointer What the pointer looks like once it rests: nothing, which each platform has its own way of drawing.
 */
@Composable
fun AudienceWindowContent(
    modifier: Modifier = Modifier,
    frame: AudienceFrame?,
    isScreenFilled: Boolean,
    hiddenPointer: PointerIcon,
    onFillScreenChange: (Boolean) -> Unit,
) {
    var moves by remember { mutableIntStateOf(0) }
    var isPointerMoving by remember { mutableStateOf(false) }
    val isFilled by rememberUpdatedState(isScreenFilled)
    val change by rememberUpdatedState(onFillScreenChange)
    LaunchedEffect(moves) {
        if (moves == 0) return@LaunchedEffect
        isPointerMoving = true
        delay(POINTER_STAY)
        isPointerMoving = false
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerHoverIcon(if (isPointerMoving) PointerIcon.Default else hiddenPointer)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) if (awaitPointerEvent().type == PointerEventType.Move) moves++
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { change(!isFilled) }) },
    ) {
        AudienceScreen(frame = frame)
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            visible = isPointerMoving && !isScreenFilled,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            WindowButton(text = stringResource(Res.string.audience_fill_screen), onClick = { onFillScreenChange(true) })
        }
    }
}

/** Drawn on the page's black in its own white, the window having no theme. */
@Composable
private fun WindowButton(text: String, onClick: () -> Unit) = AudienceFonts { fontFamily ->
    BasicText(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black)
            .border(width = 1.dp, color = Color.White, shape = CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        text = text,
        style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = fontFamily),
    )
}

private val POINTER_STAY = 2.seconds
