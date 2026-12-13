/*
 * SPDX-FileCopyrightText: 2026 NewPipe e.V. <https://newpipe-ev.de>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package net.newpipe.app.composable.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import net.newpipe.app.composable.focusHighlight
import net.newpipe.app.model.Library
import net.newpipe.app.preview.LibraryPreviewProvider
import net.newpipe.app.preview.ThemePreviewProvider
import newpipe.shared.generated.resources.Res
import newpipe.shared.generated.resources.license
import newpipe.shared.generated.resources.not_available
import org.jetbrains.compose.resources.stringResource

/**
 * Composable to display library details which are being used in the app
 * @param modifier Modifier for the composable
 * @param library Library to show the details
 * @param onClick Callback when this composable is clicked
 */
@Composable
fun LibraryListItem(modifier: Modifier = Modifier, library: Library, onClick: () -> Unit = {}) {
    val description = when {
        library.developers.isNotEmpty() && library.licenses.isNotEmpty() -> {
            stringResource(
                Res.string.license,
                library.developers.first().name,
                library.licenses.first()
            )
        }

        else -> {
            stringResource(Res.string.not_available)
        }
    }

    // FlipPipe: D-pad focus must be visible; the ListItem onClick overload
    // takes no interaction source, so drive click/focus from the modifier.
    val interactionSource = remember { MutableInteractionSource() }
    val enabled = library.licenses.isNotEmpty()
    ListItem(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.38f)
            .focusHighlight(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        headlineContent = {
            Column {
                Text(
                    text = library.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@PreviewLightDark
@Composable
private fun LibraryListItemPreview(
    @PreviewParameter(LibraryPreviewProvider::class) library: Library
) {
    LibraryListItem(library = library)
}
