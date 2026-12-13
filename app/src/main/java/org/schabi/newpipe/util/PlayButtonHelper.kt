/*
 * SPDX-FileCopyrightText: 2023-2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.util

import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.view.View.OnLongClickListener
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager
import kotlin.random.Random
import org.schabi.newpipe.R
import org.schabi.newpipe.databinding.PlaylistControlBinding
import org.schabi.newpipe.fragments.list.playlist.PlaylistControlViewHolder
import org.schabi.newpipe.player.PlayerType

/**
 * Utility class for play buttons and their respective click listeners.
 */
object PlayButtonHelper {
    /**
     * Initialize [OnClickListener][View.OnClickListener]
     * and [OnLongClickListener][OnLongClickListener] for playlist control
     * buttons defined in [R.layout.playlist_control].
     *
     * @param activity The activity to use for the [Toast][Toast].
     * @param playlistControlBinding The binding of the
     * [playlist control layout][R.layout.playlist_control].
     * @param fragment The fragment to get the play queue from.
     */
    @JvmStatic
    fun initPlaylistControlClickListener(
        activity: AppCompatActivity,
        playlistControlBinding: PlaylistControlBinding,
        fragment: PlaylistControlViewHolder
    ) {
        // click listener
        playlistControlBinding.playlistCtrlPlayAllButton.setOnClickListener {
            NavigationHelper.playOnMainPlayer(activity, fragment.getPlayQueue())
            showHoldToAppendToastIfNeeded(activity)
        }
        playlistControlBinding.playlistCtrlPlayPopupButton.setOnClickListener {
            NavigationHelper.playOnPopupPlayer(activity, fragment.getPlayQueue(), false)
            showHoldToAppendToastIfNeeded(activity)
        }
        playlistControlBinding.playlistCtrlPlayBgButton.setOnClickListener {
            NavigationHelper.playOnBackgroundPlayer(activity, fragment.getPlayQueue(), false)
            showHoldToAppendToastIfNeeded(activity)
        }

        // long click listener
        playlistControlBinding.playlistCtrlPlayAllButton.setOnLongClickListener {
            NavigationHelper.enqueueOnPlayer(activity, fragment.getPlayQueue(), PlayerType.MAIN)
            true
        }
        playlistControlBinding.playlistCtrlPlayPopupButton.setOnLongClickListener {
            NavigationHelper.enqueueOnPlayer(activity, fragment.getPlayQueue(), PlayerType.POPUP)
            true
        }
        playlistControlBinding.playlistCtrlPlayBgButton.setOnLongClickListener {
            NavigationHelper.enqueueOnPlayer(activity, fragment.getPlayQueue(), PlayerType.AUDIO)
            true
        }

        // FlipPipe: Menu/* on a focused play button appends to the queue,
        // like long-pressing it (hold-to-append has no keypad equivalent).
        // 9 shuffle-plays the whole list in the background, starting at a
        // random track: the three buttons are too narrow at 480px for a
        // fourth Shuffle button, and 9 already means shuffle while
        // playing. The shuffle mode preference is set so the player
        // shows shuffle on and 9 there unshuffles back to list order.
        val playButtons = listOf(
            playlistControlBinding.playlistCtrlPlayAllButton,
            playlistControlBinding.playlistCtrlPlayPopupButton,
            playlistControlBinding.playlistCtrlPlayBgButton
        )
        for (button in playButtons) {
            button.setOnKeyListener { view, keyCode, event ->
                val isShuffleKey = keyCode == KeyEvent.KEYCODE_9 &&
                    event.action == KeyEvent.ACTION_DOWN &&
                    event.repeatCount == 0
                when {
                    KeyHelper.isContextKey(keyCode, event) -> view.performLongClick()

                    isShuffleKey -> {
                        val queue = fragment.getPlayQueue()
                        if (queue.size() > 1) {
                            queue.setIndex(Random.nextInt(queue.size()))
                        }
                        queue.shuffle()
                        PreferenceManager.getDefaultSharedPreferences(activity)
                            .edit()
                            .putBoolean(activity.getString(R.string.shuffle_mode_key), true)
                            .apply()
                        NavigationHelper.playOnBackgroundPlayer(activity, queue, false)
                        true
                    }

                    else -> false
                }
            }
        }
    }

    /**
     * Show the "hold to append" toast if the corresponding preference is enabled.
     *
     * @param context The context to show the toast.
     */
    private fun showHoldToAppendToastIfNeeded(context: Context) {
        if (shouldShowHoldToAppendTip(context)) {
            Toast.makeText(context, R.string.hold_to_append, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Check if the "hold to append" toast should be shown.
     *
     *
     *
     * The tip is shown if the corresponding preference is enabled.
     * This is the default behaviour.
     *
     *
     * @param context The context to get the preference.
     * @return `true` if the tip should be shown, `false` otherwise.
     */
    @JvmStatic
    fun shouldShowHoldToAppendTip(context: Context): Boolean {
        return PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(context.getString(R.string.show_hold_to_append_key), false)
    }
}
