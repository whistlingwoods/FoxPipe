/*
 * SPDX-FileCopyrightText: 2026 NewPipe e.V. <https://newpipe-ev.de>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package net.newpipe.app

import android.app.Activity
import android.view.KeyEvent

/**
 * FlipPipe: lets the app module route keypad transport keys (1/3/4/5/6)
 * from Compose screens to the running player. The player lives in the
 * app module, which this shared module cannot see, so the app registers
 * [handler] at startup; until then transport keys do nothing here.
 */
object TransportKeyHook {
    var handler: ((Activity, Int, KeyEvent) -> Boolean)? = null
}
