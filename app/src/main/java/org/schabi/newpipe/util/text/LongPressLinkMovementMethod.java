package org.schabi.newpipe.util.text;

import static org.schabi.newpipe.util.text.TouchUtils.getOffsetForHorizontalLine;

import android.os.Handler;
import android.os.Looper;
import android.text.Selection;
import android.text.Spannable;
import android.text.method.LinkMovementMethod;
import android.text.method.MovementMethod;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.schabi.newpipe.util.KeyHelper;
import org.schabi.newpipe.util.external_communication.ShareUtils;

// Class adapted from https://stackoverflow.com/a/31786969

public class LongPressLinkMovementMethod extends LinkMovementMethod {

    private static final int LONG_PRESS_TIME = ViewConfiguration.getLongPressTimeout();

    private static LongPressLinkMovementMethod instance;

    private Handler longClickHandler;
    private boolean isLongPressed = false;

    @Override
    public boolean onTouchEvent(@NonNull final TextView widget,
                                @NonNull final Spannable buffer,
                                @NonNull final MotionEvent event) {
        final int action = event.getAction();

        if (action == MotionEvent.ACTION_CANCEL && longClickHandler != null) {
            longClickHandler.removeCallbacksAndMessages(null);
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_DOWN) {
            final int offset = getOffsetForHorizontalLine(widget, event);
            final LongPressClickableSpan[] link = buffer.getSpans(offset, offset,
                    LongPressClickableSpan.class);

            if (link.length != 0) {
                if (action == MotionEvent.ACTION_UP) {
                    if (longClickHandler != null) {
                        longClickHandler.removeCallbacksAndMessages(null);
                    }
                    if (!isLongPressed) {
                        link[0].onClick(widget);
                    }
                    isLongPressed = false;
                } else {
                    Selection.setSelection(buffer, buffer.getSpanStart(link[0]),
                            buffer.getSpanEnd(link[0]));
                    if (longClickHandler != null) {
                        longClickHandler.postDelayed(() -> {
                            link[0].onLongClick(widget);
                            isLongPressed = true;
                        }, LONG_PRESS_TIME);
                    }
                }
                return true;
            }
        }

        return super.onTouchEvent(widget, buffer, event);
    }

    /**
     * FlipPipe: Menu/* is the keypad equivalent of long-pressing a link.
     * With a link, hashtag or timestamp selected it runs that span's
     * long-press action (copy to clipboard). With no span selected it
     * selects the next span after the cursor, wrapping to the first, so
     * links are reachable without stepping through the text character by
     * character; a second press then copies and Center opens the span.
     * With no spans at all it copies the whole text instead.
     *
     * @param widget  the text view holding the buffer
     * @param buffer  the spannable text
     * @param keyCode the key code pressed
     * @param event   the key event
     * @return true if the context key was handled
     */
    @Override
    public boolean onKeyDown(@NonNull final TextView widget,
                             @NonNull final Spannable buffer,
                             final int keyCode,
                             @NonNull final KeyEvent event) {
        if (!KeyHelper.isContextKey(keyCode, event)) {
            return super.onKeyDown(widget, buffer, keyCode, event);
        }
        final LongPressClickableSpan[] spans = buffer.getSpans(0, buffer.length(),
                LongPressClickableSpan.class);
        if (spans.length == 0) {
            // FlipPipe: no links to copy, so Menu/* copies the whole text.
            // Selecting part of it needs touch drag handles the keypad
            // does not have, and falling through would open the drawer.
            if (buffer.length() == 0) {
                return false;
            }
            ShareUtils.copyToClipboard(widget.getContext(), buffer.toString());
            return true;
        }
        final int selectionStart = Selection.getSelectionStart(buffer);
        final int selectionEnd = Selection.getSelectionEnd(buffer);
        if (selectionStart >= 0 && selectionEnd >= 0) {
            final int low = Math.min(selectionStart, selectionEnd);
            final int high = Math.max(selectionStart, selectionEnd);
            final LongPressClickableSpan[] selected = buffer.getSpans(low, high,
                    LongPressClickableSpan.class);
            if (selected.length != 0) {
                Selection.setSelection(buffer, buffer.getSpanStart(selected[0]),
                        buffer.getSpanEnd(selected[0]));
                selected[0].onLongClick(widget);
                return true;
            }
        }
        LongPressClickableSpan next = null;
        for (final LongPressClickableSpan span : spans) {
            final int start = buffer.getSpanStart(span);
            if (start > selectionStart
                    && (next == null || start < buffer.getSpanStart(next))) {
                next = span;
            }
        }
        if (next == null) {
            next = spans[0];
            for (final LongPressClickableSpan span : spans) {
                if (buffer.getSpanStart(span) < buffer.getSpanStart(next)) {
                    next = span;
                }
            }
        }
        Selection.setSelection(buffer, buffer.getSpanStart(next), buffer.getSpanEnd(next));
        return true;
    }

    public static MovementMethod getInstance() {
        if (instance == null) {
            instance = new LongPressLinkMovementMethod();
            instance.longClickHandler = new Handler(Looper.myLooper());
        }

        return instance;
    }
}
