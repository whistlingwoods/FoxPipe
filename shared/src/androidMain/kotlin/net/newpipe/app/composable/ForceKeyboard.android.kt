/*
* SPDX-FileCopyrightText: 2026 Kaleaon
* SPDX-License-Identifier: GPL-3.0-or-later
*/

package net.newpipe.app.composable

import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView

@Composable
actual fun ForceKeyboardEffect() {
    val view = LocalView.current
    LaunchedEffect(view) {
        // Post so the dialog window is attached and the field has taken
        // focus (and opened its input connection) before the forced show.
        view.post {
            val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE)
                as? InputMethodManager
            imm?.showSoftInput(view, InputMethodManager.SHOW_FORCED)
        }
    }
}
