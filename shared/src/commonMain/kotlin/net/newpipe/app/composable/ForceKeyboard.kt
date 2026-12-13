/*
* SPDX-FileCopyrightText: 2026 Kaleaon
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package net.newpipe.app.composable

import androidx.compose.runtime.Composable

/**
 * Force the soft keyboard (keypad IME) to show for the focused text field.
 *
 * FlipPipe: a flip phone keypad counts as a hardware keyboard, so Android
 * suppresses implicit IME shows and a T9 IME never activates - digit keys
 * then reach the field raw and only numbers type. Dialogs that focus a text
 * field on open call this so letters can be typed. No-op off Android.
 */
@Composable
expect fun ForceKeyboardEffect()
