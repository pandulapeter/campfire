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
import com.pandulapeter.campfire.presentation.resources.audience_stop
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.theme.AudienceFonts
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * The [AudienceScreen] in a window of its own, which whoever sets the evening up drags to the other screen and has fill
 * it: with the button, there while the pointer moves and gone once an audience reads the page, or with a double click,
 * which also takes it back ([onFillScreenChange]). The button of a filled screen ends it all ([onStop]), since that screen
 * may turn out to be the one the app is on, with nothing of the app left to end it from.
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
    onStop: () -> Unit,
) {
    var moves by remember { mutableIntStateOf(0) }
    var isButtonShown by remember { mutableStateOf(true) }
    val isFilled by rememberUpdatedState(isScreenFilled)
    val change by rememberUpdatedState(onFillScreenChange)
    LaunchedEffect(moves) {
        isButtonShown = true
        delay(BUTTON_STAY)
        isButtonShown = false
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerHoverIcon(if (isButtonShown) PointerIcon.Default else hiddenPointer)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) if (awaitPointerEvent().type == PointerEventType.Move) moves++
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { change(!isFilled) }) },
    ) {
        AudienceScreen(frame = frame)
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
            visible = isButtonShown,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            WindowButton(
                text = stringResource(if (isScreenFilled) Res.string.audience_stop else Res.string.audience_fill_screen),
                onClick = { if (isScreenFilled) onStop() else onFillScreenChange(true) },
            )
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
            .padding(horizontal = 24.dp, vertical = 12.dp),
        text = text,
        style = TextStyle(color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFamily = fontFamily),
    )
}

private val BUTTON_STAY = 4.seconds
