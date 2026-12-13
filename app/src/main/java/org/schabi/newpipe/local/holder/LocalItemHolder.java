package org.schabi.newpipe.local.holder;

import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;

import org.schabi.newpipe.database.LocalItem;
import org.schabi.newpipe.local.LocalItemBuilder;
import org.schabi.newpipe.local.history.HistoryRecordManager;
import org.schabi.newpipe.util.KeyHelper;

import java.time.format.DateTimeFormatter;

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

public abstract class LocalItemHolder extends RecyclerView.ViewHolder {
    protected final LocalItemBuilder itemBuilder;

    public LocalItemHolder(final LocalItemBuilder itemBuilder, final int layoutId,
                           final ViewGroup parent) {
        super(LayoutInflater.from(itemBuilder.getContext()).inflate(layoutId, parent, false));
        this.itemBuilder = itemBuilder;
        // FlipPipe: Menu/* on a focused local item runs its long-press
        // action; the soft keys are offered to the holder (local stream
        // items enqueue) and fall through unclaimed.
        itemView.setOnKeyListener((view, keyCode, event) -> {
            if (KeyHelper.isContextKey(keyCode, event)) {
                return view.performLongClick();
            }
            if (event.getAction() != KeyEvent.ACTION_DOWN) {
                return false;
            }
            // FlipPipe: swallow auto-repeats of a held soft/Del key so
            // enqueue/delete fires once per press, not per repeat.
            if (event.getRepeatCount() > 0
                    && (keyCode == KeyEvent.KEYCODE_SOFT_LEFT
                    || keyCode == KeyEvent.KEYCODE_SOFT_RIGHT
                    || keyCode == KeyEvent.KEYCODE_DEL)) {
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_SOFT_LEFT) {
                return onSoftKey(true);
            }
            if (keyCode == KeyEvent.KEYCODE_SOFT_RIGHT) {
                return onSoftKey(false);
            }
            if (keyCode == KeyEvent.KEYCODE_DEL) {
                return onDeleteKey();
            }
            return false;
        });
    }

    /**
     * FlipPipe soft-key hook for a focused local item.
     *
     * @param left {@code true} for the left soft key, {@code false} for
     *             the right soft key
     * @return {@code true} if the key was handled; {@code false} lets it
     *         fall through to the activity
     */
    protected boolean onSoftKey(final boolean left) {
        return false;
    }

    /**
     * FlipPipe Del-key hook for a focused local item.
     *
     * @return {@code true} if the key was handled; {@code false} lets it
     *         fall through to the activity
     */
    protected boolean onDeleteKey() {
        return false;
    }

    public abstract void updateFromItem(LocalItem item, HistoryRecordManager historyRecordManager,
                                        DateTimeFormatter dateTimeFormatter);

    public void updateState(final LocalItem localItem,
                            final HistoryRecordManager historyRecordManager) { }
}
