/*
 * SPDX-FileCopyrightText: 2026 NewPipe e.V. <https://newpipe-ev.de>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package net.newpipe.app.platform

import android.content.Context
import android.content.pm.ApplicationInfo
import org.koin.core.annotation.Singleton

@Singleton(binds = [BuildInfo::class])
class AndroidBuildInfo(private val context: Context) : BuildInfo {

    override val isDebug: Boolean
        get() = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) || !isReleaseApk

    // FlipPipe: upstream gated this on the NewPipe release certificate,
    // which a FlipPipe build can never carry - that hid the Updates
    // settings category. FlipPipe ships through its own GitHub releases,
    // so every FlipPipe build counts as a release build here.
    override val isReleaseApk: Boolean = true
}
