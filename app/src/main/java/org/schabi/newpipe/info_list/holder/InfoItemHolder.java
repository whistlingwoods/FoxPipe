package org.schabi.newpipe.info_list.holder;

import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.info_list.InfoItemBuilder;
import org.schabi.newpipe.local.history.HistoryRecordManager;

/*
 * Created by Christian Schabesberger on 12.02.17.
 *
 * Copyright (C) Christian Schabesberger 2016 <chris.schabesberger@mailbox.org>
 * InfoItemHolder.java is part of NewPipe.
 *
 * NewPipe is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * NewPipe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with NewPipe.  If not, see <http://www.gnu.org/licenses/>.
 */

public abstract class InfoItemHolder extends RecyclerView.ViewHolder {
    protected final InfoItemBuilder itemBuilder;

    public InfoItemHolder(final InfoItemBuilder infoItemBuilder, final int layoutId,
                          final ViewGroup parent) {
        super(LayoutInflater.from(infoItemBuilder.getContext()).inflate(layoutId, parent, false));
        this.itemBuilder = infoItemBuilder;
        // FlipPipe: flip phones have no long-press, so the Menu key (or *)
        // on a focused list item runs the same action as long-pressing it
        // (the stream/channel/playlist context dialog). If the item has no
        // long-click action, performLongClick() returns false and the key
        // falls through to the activity as before.
        itemView.setOnKeyListener((view, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) {
                return false;
            }
            // FlipPipe: swallow auto-repeats of a held context/soft key
            // so the dialog/enqueue fires once, and a repeat cannot fall
            // through to the activity (drawer toggle, popup presets).
            if (event.getRepeatCount() > 0
                    && (keyCode == KeyEvent.KEYCODE_MENU
                    || keyCode == KeyEvent.KEYCODE_STAR
                    || keyCode == KeyEvent.KEYCODE_SOFT_LEFT
                    || keyCode == KeyEvent.KEYCODE_SOFT_RIGHT)) {
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_MENU
                    || keyCode == KeyEvent.KEYCODE_STAR) {
                return view.performLongClick();
            }
            // FlipPipe: the soft keys are the flip phone's context keys;
            // holders may claim them (stream items enqueue). Unclaimed
            // soft keys fall through to the activity (popup presets).
            if (keyCode == KeyEvent.KEYCODE_SOFT_LEFT) {
                return onSoftKey(true);
            }
            if (keyCode == KeyEvent.KEYCODE_SOFT_RIGHT) {
                return onSoftKey(false);
            }
            return false;
        });
    }

    /**
     * FlipPipe soft-key hook for a focused list item.
     *
     * @param left {@code true} for the left soft key, {@code false} for
     *             the right soft key
     * @return {@code true} if the key was handled; {@code false} lets it
     *         fall through to the activity
     */
    protected boolean onSoftKey(final boolean left) {
        return false;
    }

    public abstract void updateFromItem(InfoItem infoItem,
                                        HistoryRecordManager historyRecordManager);

    public void updateState(final InfoItem infoItem,
                            final HistoryRecordManager historyRecordManager) { }
}
