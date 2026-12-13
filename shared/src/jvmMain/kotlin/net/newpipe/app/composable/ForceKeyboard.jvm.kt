/*
* SPDX-FileCopyrightText: 2026 Kaleaon
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package net.newpipe.app.composable

import androidx.compose.runtime.Composable

@Composable
actual fun ForceKeyboardEffect() {
    // No hardware-keypad IME suppression to work around on this platform.
}
