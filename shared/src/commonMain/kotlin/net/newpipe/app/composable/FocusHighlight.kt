/*
* SPDX-FileCopyrightText: 2026 Kaleaon
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package net.newpipe.app.composable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * FlipPipe: visible D-pad focus for Compose rows. The touch ripple never
 * shows for key focus, so a focused row gets a container background
 * instead. Pass the same [interactionSource] to the row's clickable,
 * selectable or toggleable modifier.
 */
@Composable
fun Modifier.focusHighlight(interactionSource: MutableInteractionSource): Modifier {
    val isFocused by interactionSource.collectIsFocusedAsState()
    return background(
        if (isFocused) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        }
    )
}

/**
 * FlipPipe: land D-pad focus on this row when its screen first opens, so
 * the first key press moves from a known place instead of hunting for a
 * focus target. A disabled row cannot take focus; that is not an error.
 */
@Composable
fun Modifier.requestInitialFocus(enabled: Boolean = true): Modifier {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequester, enabled) {
        if (enabled) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    return focusRequester(focusRequester)
}

/**
 * FlipPipe: [TextButton] with visible D-pad focus, for dialog and screen
 * buttons that would otherwise show nothing when key-focused.
 */
@Composable
fun FocusTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        modifier = modifier.focusHighlight(interactionSource),
        enabled = enabled,
        interactionSource = interactionSource,
        content = content
    )
}

/**
 * FlipPipe: [IconButton] with visible D-pad focus.
 */
@Composable
fun FocusIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = modifier.focusHighlight(interactionSource),
        enabled = enabled,
        interactionSource = interactionSource,
        content = content
    )
}

/**
 * FlipPipe: [FloatingActionButton] with visible D-pad focus. The button
 * container is opaque, so focus is a border around it instead of the
 * background highlight used for rows and flat buttons.
 */
@Composable
fun FocusFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier.border(
            width = if (isFocused) 3.dp else 0.dp,
            color = if (isFocused) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                Color.Transparent
            },
            shape = RoundedCornerShape(16.dp)
        ),
        interactionSource = interactionSource,
        content = content
    )
}

/**
 * FlipPipe: [DropdownMenuItem] with visible D-pad focus, for popup menus
 * opened from the Menu key where the touch ripple never shows.
 */
@Composable
fun FocusDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    DropdownMenuItem(
        text = text,
        onClick = onClick,
        modifier = modifier.focusHighlight(interactionSource),
        interactionSource = interactionSource
    )
}
