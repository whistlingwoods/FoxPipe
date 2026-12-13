package org.schabi.newpipe.util;

import androidx.recyclerview.widget.RecyclerView;

public interface OnClickGesture<T> {
    void selected(T selectedItem);

    default void held(final T selectedItem) {
        // Optional gesture
    }

    default void drag(final T selectedItem, final RecyclerView.ViewHolder viewHolder) {
        // Optional gesture
    }

    /**
     * FlipPipe: Del key on a focused item. Surfaces that offer a
     * delete/remove action return {@code true} once handled.
     *
     * @param selectedItem the focused item
     * @return {@code true} if handled
     */
    default boolean delete(final T selectedItem) {
        return false;
    }
}
