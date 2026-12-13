package org.schabi.newpipe.util;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.media.AudioManager;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;

import org.schabi.newpipe.NewPipeDatabase;
import org.schabi.newpipe.R;
import org.schabi.newpipe.database.playlist.PlaylistStreamEntry;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.channel.ChannelInfoItem;
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler;
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.local.playlist.LocalPlaylistManager;
import org.schabi.newpipe.player.PlayerType;
import org.schabi.newpipe.player.helper.PlayerHolder;
import org.schabi.newpipe.player.playqueue.PlaylistPlayQueue;
import org.schabi.newpipe.player.playqueue.PlayQueue;
import org.schabi.newpipe.player.playqueue.SinglePlayQueue;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;

/*
 * KeyHelper.java is part of FlipPipe, a fork of NewPipe.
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

/**
 * FlipPipe: keypad equivalents for touch-only interactions. Flip phones
 * have no long-press, so the Menu key (or *) on a focused view runs the
 * same action as long-pressing it.
 */
public final class KeyHelper {

    private static final int MENU_MOVE_UP = 1;
    private static final int MENU_MOVE_DOWN = 2;
    private static final int MENU_REMOVE = 3;

    private KeyHelper() {
    }

    /**
     * Whether a key event is the context key (Menu or *) being pressed.
     * This is the keypad equivalent of long-press and of opening an
     * item's context menu.
     *
     * @param keyCode the key code from the key listener
     * @param event   the key event from the key listener
     * @return true if Menu or * was pressed down
     */
    public static boolean isContextKey(final int keyCode, final KeyEvent event) {
        // FlipPipe: first press only - a held key auto-repeats, and the
        // context dialog must not reopen (or stack) on every repeat.
        return event.getAction() == KeyEvent.ACTION_DOWN
                && event.getRepeatCount() == 0
                && (keyCode == KeyEvent.KEYCODE_MENU
                || keyCode == KeyEvent.KEYCODE_STAR);
    }

    /**
     * Whether an activity should swallow this key event as an
     * auto-repeat of a held key. Toggle and one-shot keys (play/pause,
     * skip, repeat/shuffle/sleep cycling, Menu, #, *, Del, soft keys,
     * Back) must fire once per press, however long the key is held.
     * Keys that are meant to be held keep repeating: D-pad navigation,
     * volume, tab, and the seek (4/6) and speed-step (2/8) keys.
     * Focused text fields consume digits before the activity sees
     * them, so keypad text entry is unaffected.
     *
     * @param keyCode the key code from onKeyDown
     * @param event   the key event from onKeyDown
     * @return true if this repeat should be ignored
     */
    public static boolean isRepeatToIgnore(final int keyCode, final KeyEvent event) {
        if (event.getRepeatCount() == 0) {
            return false;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_TAB:
            case KeyEvent.KEYCODE_2:
            case KeyEvent.KEYCODE_4:
            case KeyEvent.KEYCODE_6:
            case KeyEvent.KEYCODE_8:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                return false;
            default:
                return true;
        }
    }

    /**
     * Whether a key event is the Del key being pressed, the direct
     * keypad equivalent of swipe-to-delete on a focused list item.
     *
     * @param keyCode the key code from the key listener
     * @param event   the key event from the key listener
     * @return true if Del was pressed down
     */
    public static boolean isDeleteKey(final int keyCode, final KeyEvent event) {
        // FlipPipe: first press only - holding Del must not delete the
        // next item, and the next, as focus moves up the list.
        return event.getAction() == KeyEvent.ACTION_DOWN
                && event.getRepeatCount() == 0
                && keyCode == KeyEvent.KEYCODE_DEL;
    }

    /**
     * Route a keypad transport key (1/3/4/5/6) to the running player
     * from a screen that has no player sheet of its own, such as
     * Downloads or Settings, so music stays controllable while the
     * user is there. The key is re-dispatched as a media button event,
     * which the player's media session already handles. Nothing
     * happens when no player is open (another app's playback is never
     * touched) or while a text field has focus (digits are typing).
     *
     * @param activity the foreground activity
     * @param keyCode  the key code from onKeyDown
     * @param event    the key event from onKeyDown
     * @return true if the key was consumed as transport
     */
    public static boolean dispatchTransportKey(final Activity activity,
                                               final int keyCode,
                                               final KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN
                || !PlayerHolder.getInstance().isPlayerOpen()) {
            return false;
        }
        final View focused = activity.getCurrentFocus();
        // FlipPipe: Call/End are never typing keys, so the text-entry
        // guards below do not apply to them.
        final boolean callKey = keyCode == KeyEvent.KEYCODE_CALL
                || keyCode == KeyEvent.KEYCODE_ENDCALL;
        if (!callKey && focused instanceof EditText) {
            return false;
        }
        // Compose text fields are not EditText views, so also stand
        // down while any input method is accepting text (digits are
        // typing there, not transport).
        final InputMethodManager imm = (InputMethodManager)
                activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (!callKey && imm != null && imm.isAcceptingText()) {
            return false;
        }
        // FlipPipe: held 1/3/5 must not skip/toggle repeatedly; held
        // 4/6 keep seeking. Swallow the repeat so it goes no further.
        if (isRepeatToIgnore(keyCode, event)) {
            return true;
        }
        final int mediaKey;
        switch (keyCode) {
            case KeyEvent.KEYCODE_1:
                mediaKey = KeyEvent.KEYCODE_MEDIA_PREVIOUS;
                break;
            case KeyEvent.KEYCODE_3:
                mediaKey = KeyEvent.KEYCODE_MEDIA_NEXT;
                break;
            case KeyEvent.KEYCODE_4:
                mediaKey = KeyEvent.KEYCODE_MEDIA_REWIND;
                break;
            case KeyEvent.KEYCODE_5:
            // FlipPipe: green Call toggles, red End pauses, on the
            // screens that route transport through here as well.
            case KeyEvent.KEYCODE_CALL:
                mediaKey = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
                break;
            case KeyEvent.KEYCODE_ENDCALL:
                mediaKey = KeyEvent.KEYCODE_MEDIA_PAUSE;
                break;
            case KeyEvent.KEYCODE_6:
                mediaKey = KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
                break;
            default:
                return false;
        }
        final AudioManager audio = (AudioManager)
                activity.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) {
            return false;
        }
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, mediaKey));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, mediaKey));
        return true;
    }

    /**
     * Focus a text field and force the soft keyboard (keypad IME) to
     * show. A flip phone keypad counts as a hardware keyboard, so
     * Android suppresses implicit IME shows and a T9 IME never
     * activates - digit keys then reach the field raw and only
     * numbers type. Posting waits until the field is attached, which
     * also covers fields inside dialogs that are not shown yet.
     *
     * @param field the text field to focus and type into
     */
    public static void showKeyboardForced(final View field) {
        field.post(() -> {
            field.requestFocus();
            final InputMethodManager imm = (InputMethodManager)
                    field.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(field, InputMethodManager.SHOW_FORCED);
            }
        });
    }

    /**
     * Make Center (click) on a focused text field summon the keypad
     * IME, for fields that should not grab the keyboard as soon as
     * their screen or dialog opens.
     *
     * @param field the text field to wire
     */
    public static void installKeyboardOnClick(final View field) {
        field.setOnClickListener(v -> showKeyboardForced(field));
    }

    /**
     * Put D-pad focus on a snackbar's action button (Undo, Report,
     * Settings, ...) when it appears. Snackbar actions are touch-only
     * upstream and several expire within seconds, so without this a
     * flip phone user can never reach them. Call after setAction and
     * before show; Center then activates the action and the D-pad
     * moves focus back into the content.
     *
     * @param snackbar the snackbar whose action should take focus
     */
    public static void focusSnackbarAction(final Snackbar snackbar) {
        final View action = snackbar.getView()
                .findViewById(com.google.android.material.R.id.snackbar_action);
        if (action == null) {
            return;
        }
        action.setFocusable(true);
        applyFocusForeground(action);
        action.post(action::requestFocus);
    }

    /**
     * Put D-pad focus on the first item of a list when it appears.
     * Picker dialogs open with focus nowhere upstream, so the first
     * D-pad press lands wherever focus search happens to go instead
     * of on the first choice. Posts until the first holder exists,
     * since the list may only become visible with its data.
     *
     * @param recyclerView the list whose first item should take focus
     */
    public static void focusFirstItem(final RecyclerView recyclerView) {
        focusItem(recyclerView, 0);
    }

    /**
     * Put D-pad focus on a given item of a list, scrolling it into
     * view first when it has no holder yet (the play queue's current
     * track can sit far below the fold). Posts until the holder
     * exists, since the list may only become visible with its data.
     *
     * @param recyclerView the list whose item should take focus
     * @param position     the adapter position to focus
     */
    public static void focusItem(final RecyclerView recyclerView, final int position) {
        if (recyclerView == null || position < 0) {
            return;
        }
        recyclerView.post(() -> {
            final RecyclerView.ViewHolder holder =
                    recyclerView.findViewHolderForAdapterPosition(position);
            if (holder != null && holder.itemView.isFocusable()) {
                holder.itemView.requestFocus();
            } else if (holder != null && recyclerView.getAdapter() != null
                    && position + 1 < recyclerView.getAdapter().getItemCount()) {
                // A non-focusable row (e.g. the downloads section
                // header at position 0): start on the next item.
                focusItem(recyclerView, position + 1);
            } else if (recyclerView.getVisibility() == View.VISIBLE
                    && recyclerView.getAdapter() != null
                    && position < recyclerView.getAdapter().getItemCount()) {
                recyclerView.scrollToPosition(position);
                recyclerView.post(() -> {
                    final RecyclerView.ViewHolder retry =
                            recyclerView.findViewHolderForAdapterPosition(position);
                    if (retry != null && retry.itemView.isFocusable()) {
                        retry.itemView.requestFocus();
                    } else if (retry != null) {
                        focusItem(recyclerView, position + 1);
                    }
                });
            }
        });
    }

    /**
     * Put D-pad focus on the first item of a list whose results just
     * arrived, but only when nothing meaningful holds focus yet.
     * Lists opened with focus nowhere on first load, so the first
     * D-pad press landed wherever focus search happened to go instead
     * of moving through the results. A focused leaf control (toolbar
     * button, mini-player, text field) keeps focus; a focused
     * container means focus is effectively nowhere. Posted so callers
     * that add items after invoking this have finished, and rechecked
     * then in case focus moved meanwhile.
     *
     * @param activity     the hosting activity, for its current focus
     * @param recyclerView the list whose first item should take focus
     */
    public static void focusFirstItemIfUnfocused(final Activity activity,
                                                 final RecyclerView recyclerView) {
        focusItemIfUnfocused(activity, recyclerView, 0);
    }

    /**
     * Put D-pad focus on a given item of a list, but only when
     * nothing meaningful holds focus yet; see
     * {@link #focusFirstItemIfUnfocused} for the rule. The play
     * queue uses this to land on the current track when it opens
     * with focus nowhere, without stealing focus from its controls
     * on later track changes.
     *
     * @param activity     the hosting activity, for its current focus
     * @param recyclerView the list whose item should take focus
     * @param position     the adapter position to focus
     */
    public static void focusItemIfUnfocused(final Activity activity,
                                            final RecyclerView recyclerView,
                                            final int position) {
        if (activity == null || recyclerView == null) {
            return;
        }
        recyclerView.post(() -> {
            if (!recyclerView.isShown() || recyclerView.getFocusedChild() != null) {
                return;
            }
            final View focused = activity.getCurrentFocus();
            if (focused == null || focused instanceof ViewGroup) {
                focusItem(recyclerView, position);
            }
        });
    }

    /**
     * Put D-pad focus on a known item of an AlertDialog list (context
     * menus, single/multi-choice pickers) as it opens. These dialogs
     * open with focus nowhere upstream, so the first D-pad press
     * landed wherever focus search happened to go instead of on a
     * choice, and Center could activate nothing - or the wrong
     * button. Call with the dialog returned by show().
     *
     * @param dialog   the shown dialog whose list should take focus
     * @param position the item to select, clamped to the list
     */
    public static void focusDialogList(final AlertDialog dialog, final int position) {
        final ListView listView = dialog.getListView();
        if (listView == null) {
            return;
        }
        listView.post(() -> {
            final int count = listView.getCount();
            if (count > 0) {
                listView.setSelection(Math.max(0, Math.min(position, count - 1)));
            }
            listView.requestFocus();
        });
    }

    /**
     * Put D-pad focus on the safe button of a confirmation dialog as
     * it opens. Button-only AlertDialogs open with focus nowhere
     * upstream, so the first D-pad press landed wherever focus search
     * happened to go - on a delete/unsubscribe/clear confirmation
     * that could put Center one press from the destructive action.
     * Focusing the safe (usually Cancel) button means Center backs
     * out, and reaching the destructive button takes a deliberate
     * D-pad move. Call with the dialog returned by show().
     *
     * @param dialog the shown confirmation dialog
     * @param which  the safe button, e.g.
     *               {@link DialogInterface#BUTTON_NEGATIVE}
     */
    public static void focusDialogButton(final AlertDialog dialog, final int which) {
        final Button button = dialog.getButton(which);
        if (button != null) {
            button.post(button::requestFocus);
        }
    }

    /**
     * Give a view the theme's focused_selector as its foreground, so
     * D-pad focus on it is visible. For rows built in code (or by a
     * library) where the layout cannot carry
     * {@code android:foreground="?attr/focused_selector"}.
     *
     * @param view the view whose focus should be visible
     */
    public static void applyFocusForeground(final View view) {
        applyFocusForeground(view, view.getContext());
    }

    /**
     * As {@link #applyFocusForeground(View)}, but resolving the
     * selector from another context's theme. For views inflated under
     * a library theme that does not define focused_selector (the
     * description tag chips use a Material bridge theme), where
     * resolving from the view's own context would find nothing.
     *
     * @param view    the view whose focus should be visible
     * @param context the context whose theme defines focused_selector
     */
    public static void applyFocusForeground(final View view, final Context context) {
        final TypedValue selector = new TypedValue();
        if (context.getTheme()
                .resolveAttribute(R.attr.focused_selector, selector, true)
                && selector.resourceId != 0) {
            final Drawable foreground = ContextCompat.getDrawable(
                    context, selector.resourceId);
            if (foreground != null) {
                view.setForeground(foreground.mutate());
            }
        }
    }

    /**
     * Show a Move up / Move down (and optionally Remove) popup anchored
     * at a focused list item. This is the keypad equivalent of the
     * drag-handle reordering and swipe-to-delete that several lists
     * only offer by touch. Move entries are omitted at the ends of
     * the list.
     *
     * @param anchor      the focused item view to anchor the popup at
     * @param canMoveUp   whether the item can move up
     * @param canMoveDown whether the item can move down
     * @param moveUp      run when Move up is chosen
     * @param moveDown    run when Move down is chosen
     * @param remove      run when Remove is chosen, or null for no entry
     */
    public static void showReorderPopup(final View anchor,
                                        final boolean canMoveUp,
                                        final boolean canMoveDown,
                                        final Runnable moveUp,
                                        final Runnable moveDown,
                                        final Runnable remove) {
        final PopupMenu popupMenu = new PopupMenu(anchor.getContext(), anchor);
        if (canMoveUp) {
            popupMenu.getMenu().add(0, MENU_MOVE_UP, 0, R.string.move_up);
        }
        if (canMoveDown) {
            popupMenu.getMenu().add(0, MENU_MOVE_DOWN, 1, R.string.move_down);
        }
        if (remove != null) {
            popupMenu.getMenu().add(0, MENU_REMOVE, 2, R.string.remove);
        }
        popupMenu.setOnMenuItemClickListener(menuItem -> {
            switch (menuItem.getItemId()) {
                case MENU_MOVE_UP:
                    moveUp.run();
                    return true;
                case MENU_MOVE_DOWN:
                    moveDown.run();
                    return true;
                case MENU_REMOVE:
                    remove.run();
                    return true;
                default:
                    return false;
            }
        });
        popupMenu.show();
    }

    /**
     * FlipPipe: soft keys build the music queue from a focused stream
     * item - left enqueues it, right enqueues it next - without opening
     * the context dialog for every track. While the popup player is up
     * the soft keys keep their popup position/size job, so they fall
     * through then, as they do for non-playable stream types.
     *
     * @param context the context to enqueue from
     * @param item    the focused stream, or null if none is bound
     * @param left    {@code true} for the left soft key, {@code false}
     *                for the right soft key
     * @return {@code true} if the stream was enqueued; {@code false}
     *         lets the key fall through to the activity
     */
    public static boolean enqueueOnSoftKey(final Context context,
                                           final StreamInfoItem item,
                                           final boolean left) {
        if (item == null
                || PlayerHolder.getInstance().getType() == PlayerType.POPUP) {
            return false;
        }
        switch (item.getStreamType()) {
            case AUDIO_STREAM:
            case VIDEO_STREAM:
            case LIVE_STREAM:
            case AUDIO_LIVE_STREAM:
            case POST_LIVE_STREAM:
            case POST_LIVE_AUDIO_STREAM:
                break;
            case NONE:
            default:
                return false;
        }
        if (left) {
            NavigationHelper.enqueueOnPlayer(context, new SinglePlayQueue(item));
        } else {
            NavigationHelper.enqueueNextOnPlayer(context, new SinglePlayQueue(item));
        }
        return true;
    }

    /**
     * FlipPipe: soft keys on a focused playlist item enqueue the whole
     * playlist - left appends it, right inserts it after the current
     * stream - without opening the playlist first. The playlist has to
     * be fetched before enqueueing: the player only appends the streams
     * already in the queue it receives, so an unfetched playlist queue
     * would enqueue nothing. While the popup player is up the soft keys
     * keep their popup position/size job, so they fall through then.
     *
     * @param context the context to enqueue from
     * @param item    the focused playlist, or null if none is bound
     * @param left    {@code true} for the left soft key, {@code false}
     *                for the right soft key
     * @return {@code true} if the playlist fetch was started;
     *         {@code false} lets the key fall through to the activity
     */
    public static boolean enqueuePlaylistOnSoftKey(final Context context,
                                                   final PlaylistInfoItem item,
                                                   final boolean left) {
        if (item == null) {
            return false;
        }
        return enqueuePlaylistOnSoftKey(context, item.getServiceId(), item.getUrl(), left);
    }

    /**
     * FlipPipe: same whole-playlist soft-key enqueue for a playlist
     * known only by service and URL, e.g. a bookmarked remote playlist
     * in the library.
     *
     * @param context   the context to enqueue from
     * @param serviceId the playlist's service id
     * @param url       the playlist's URL, or null if none is bound
     * @param left      {@code true} for the left soft key, {@code false}
     *                  for the right soft key
     * @return {@code true} if the playlist fetch was started;
     *         {@code false} lets the key fall through to the activity
     */
    public static boolean enqueuePlaylistOnSoftKey(final Context context,
                                                   final int serviceId,
                                                   final String url,
                                                   final boolean left) {
        if (url == null
                || PlayerHolder.getInstance().getType() == PlayerType.POPUP) {
            return false;
        }
        final Context appContext = context.getApplicationContext();
        Toast.makeText(appContext, R.string.enqueuing_playlist, Toast.LENGTH_SHORT).show();
        ExtractorHelper.getPlaylistInfo(serviceId, url, false)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(info -> {
                    final PlaylistPlayQueue queue = new PlaylistPlayQueue(info);
                    if (queue.getStreams().isEmpty()) {
                        Toast.makeText(appContext, R.string.playlist_enqueue_failed,
                                Toast.LENGTH_SHORT).show();
                    } else if (left) {
                        NavigationHelper.enqueueOnPlayer(appContext, queue);
                    } else {
                        NavigationHelper.enqueueNextOnPlayer(appContext, queue);
                    }
                }, throwable -> Toast.makeText(appContext,
                        R.string.playlist_enqueue_failed, Toast.LENGTH_SHORT).show());
        return true;
    }

    /**
     * FlipPipe: soft keys on a focused local playlist in the library
     * enqueue the whole playlist - left appends it, right inserts it
     * after the current stream - without opening the playlist first.
     * Streams are read from the database in playlist order, the same
     * order the playlist screen's play-all queue uses. While the popup
     * player is up the soft keys keep their popup position/size job,
     * so they fall through then.
     *
     * @param context    the context to enqueue from
     * @param playlistId the local playlist's id, or negative if none
     *                   is bound
     * @param left       {@code true} for the left soft key,
     *                   {@code false} for the right soft key
     * @return {@code true} if the playlist load was started;
     *         {@code false} lets the key fall through to the activity
     */
    public static boolean enqueueLocalPlaylistOnSoftKey(final Context context,
                                                        final long playlistId,
                                                        final boolean left) {
        if (playlistId < 0
                || PlayerHolder.getInstance().getType() == PlayerType.POPUP) {
            return false;
        }
        final Context appContext = context.getApplicationContext();
        Toast.makeText(appContext, R.string.enqueuing_playlist, Toast.LENGTH_SHORT).show();
        new LocalPlaylistManager(NewPipeDatabase.getInstance(appContext))
                .getPlaylistStreams(playlistId)
                .firstOrError()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(entries -> {
                    final List<StreamInfoItem> streams = new ArrayList<>(entries.size());
                    for (final PlaylistStreamEntry entry : entries) {
                        streams.add(entry.toStreamInfoItem());
                    }
                    if (streams.isEmpty()) {
                        Toast.makeText(appContext, R.string.playlist_enqueue_failed,
                                Toast.LENGTH_SHORT).show();
                    } else if (left) {
                        NavigationHelper.enqueueOnPlayer(appContext,
                                new SinglePlayQueue(streams, 0));
                    } else {
                        NavigationHelper.enqueueNextOnPlayer(appContext,
                                new SinglePlayQueue(streams, 0));
                    }
                }, throwable -> Toast.makeText(appContext,
                        R.string.playlist_enqueue_failed, Toast.LENGTH_SHORT).show());
        return true;
    }

    /**
     * FlipPipe: soft keys on a focused channel item enqueue the
     * channel's latest streams - left appends them, right inserts them
     * after the current stream - without opening the channel first.
     * The channel's streams tab (tracks preferred over videos, shorts
     * last) is fetched and its first page of streams is enqueued.
     * While the popup player is up the soft keys keep their popup
     * position/size job, so they fall through then.
     *
     * @param context the context to enqueue from
     * @param item    the focused channel, or null if none is bound
     * @param left    {@code true} for the left soft key, {@code false}
     *                for the right soft key
     * @return {@code true} if the channel fetch was started;
     *         {@code false} lets the key fall through to the activity
     */
    public static boolean enqueueChannelOnSoftKey(final Context context,
                                                  final ChannelInfoItem item,
                                                  final boolean left) {
        if (item == null
                || PlayerHolder.getInstance().getType() == PlayerType.POPUP) {
            return false;
        }
        final Context appContext = context.getApplicationContext();
        Toast.makeText(appContext, R.string.enqueuing_channel, Toast.LENGTH_SHORT).show();
        ExtractorHelper.getChannelInfo(item.getServiceId(), item.getUrl(), false)
                .flatMap(info -> {
                    final ListLinkHandler tab = pickChannelStreamsTab(info.getTabs());
                    if (tab == null) {
                        return Single.error(new IllegalStateException("no streams tab"));
                    }
                    return ExtractorHelper.getChannelTab(item.getServiceId(), tab, false);
                })
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(tabInfo -> {
                    final List<StreamInfoItem> streams = new ArrayList<>();
                    for (final InfoItem related : tabInfo.getRelatedItems()) {
                        if (related instanceof StreamInfoItem) {
                            streams.add((StreamInfoItem) related);
                        }
                    }
                    if (streams.isEmpty()) {
                        Toast.makeText(appContext, R.string.channel_enqueue_failed,
                                Toast.LENGTH_SHORT).show();
                    } else if (left) {
                        NavigationHelper.enqueueOnPlayer(appContext,
                                new SinglePlayQueue(streams, 0));
                    } else {
                        NavigationHelper.enqueueNextOnPlayer(appContext,
                                new SinglePlayQueue(streams, 0));
                    }
                }, throwable -> Toast.makeText(appContext,
                        R.string.channel_enqueue_failed, Toast.LENGTH_SHORT).show());
        return true;
    }

    /**
     * FlipPipe: play a channel's latest streams as a background queue,
     * like Play All on a playlist. The channel's streams tab (tracks
     * preferred over videos, shorts last) is fetched and its first
     * page of streams starts playing in list order.
     *
     * @param context   the context to play from
     * @param serviceId the channel's service id
     * @param url       the channel url
     */
    public static void playChannelInBackground(final Context context,
                                               final int serviceId,
                                               final String url) {
        fetchChannelStreams(context, serviceId, url, false, false, false);
    }

    /**
     * FlipPipe: shuffle-play a whole list in the background, starting
     * at a random track. The shuffle mode preference is set so the
     * player shows shuffle on and 9 there unshuffles back to list
     * order. Shared by the play buttons' 9 key and the Shuffle menu
     * items on whole-list screens.
     *
     * @param context the context to play from
     * @param queue   the whole-list queue to shuffle-play
     */
    public static void shufflePlayInBackground(final Context context,
                                               final PlayQueue queue) {
        if (queue.size() > 1) {
            queue.setIndex(new Random().nextInt(queue.size()));
        }
        queue.shuffle();
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putBoolean(context.getString(R.string.shuffle_mode_key), true)
                .apply();
        NavigationHelper.playOnBackgroundPlayer(context, queue, false);
    }

    /**
     * FlipPipe: shuffle-play a channel's latest streams in the
     * background. Same fetch as {@link #playChannelInBackground}.
     *
     * @param context   the context to play from
     * @param serviceId the channel's service id
     * @param url       the channel url
     */
    public static void shuffleChannelInBackground(final Context context,
                                                  final int serviceId,
                                                  final String url) {
        fetchChannelStreams(context, serviceId, url, false, false, true);
    }

    /**
     * FlipPipe: append a channel's latest streams to the current
     * queue instead of replacing it. Same fetch as
     * {@link #playChannelInBackground}.
     *
     * @param context   the context to enqueue from
     * @param serviceId the channel's service id
     * @param url       the channel url
     */
    public static void enqueueChannel(final Context context,
                                      final int serviceId,
                                      final String url) {
        fetchChannelStreams(context, serviceId, url, true, false, false);
    }

    /**
     * FlipPipe: insert a channel's latest streams right after the
     * currently playing track instead of appending them. Same fetch
     * as {@link #playChannelInBackground}.
     *
     * @param context   the context to enqueue from
     * @param serviceId the channel's service id
     * @param url       the channel url
     */
    public static void enqueueChannelNext(final Context context,
                                          final int serviceId,
                                          final String url) {
        fetchChannelStreams(context, serviceId, url, false, true, false);
    }

    private static void fetchChannelStreams(final Context context,
                                            final int serviceId,
                                            final String url,
                                            final boolean enqueue,
                                            final boolean enqueueNext,
                                            final boolean shuffle) {
        final Context appContext = context.getApplicationContext();
        Toast.makeText(appContext, R.string.loading_channel, Toast.LENGTH_SHORT).show();
        ExtractorHelper.getChannelInfo(serviceId, url, false)
                .flatMap(info -> {
                    final ListLinkHandler tab = pickChannelStreamsTab(info.getTabs());
                    if (tab == null) {
                        return Single.error(new IllegalStateException("no streams tab"));
                    }
                    return ExtractorHelper.getChannelTab(serviceId, tab, false);
                })
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(tabInfo -> {
                    final List<StreamInfoItem> streams = new ArrayList<>();
                    for (final InfoItem related : tabInfo.getRelatedItems()) {
                        if (related instanceof StreamInfoItem) {
                            streams.add((StreamInfoItem) related);
                        }
                    }
                    if (streams.isEmpty()) {
                        Toast.makeText(appContext, R.string.channel_play_failed,
                                Toast.LENGTH_SHORT).show();
                    } else if (enqueue) {
                        NavigationHelper.enqueueOnPlayer(appContext,
                                new SinglePlayQueue(streams, 0));
                    } else if (enqueueNext) {
                        NavigationHelper.enqueueNextOnPlayer(appContext,
                                new SinglePlayQueue(streams, 0));
                    } else if (shuffle) {
                        shufflePlayInBackground(appContext,
                                new SinglePlayQueue(streams, 0));
                    } else {
                        NavigationHelper.playOnBackgroundPlayer(appContext,
                                new SinglePlayQueue(streams, 0), false);
                    }
                }, throwable -> Toast.makeText(appContext,
                        R.string.channel_play_failed, Toast.LENGTH_SHORT).show());
    }

    private static ListLinkHandler pickChannelStreamsTab(final List<ListLinkHandler> tabs) {
        final String[] preferred = {ChannelTabs.TRACKS, ChannelTabs.VIDEOS,
                ChannelTabs.PODCASTS, ChannelTabs.COURSES, ChannelTabs.LIKES,
                ChannelTabs.LIVESTREAMS, ChannelTabs.SHORTS};
        for (final String wanted : preferred) {
            for (final ListLinkHandler tab : tabs) {
                if (tab.getContentFilters().contains(wanted)) {
                    return tab;
                }
            }
        }
        return null;
    }

    /**
     * Make Menu/* on each given view perform its long-click action.
     * Views without a long-click action let the key fall through, since
     * {@link View#performLongClick()} returns false for them.
     *
     * @param views the views whose long-press action gets a key equivalent
     */
    public static void installLongClickKey(final View... views) {
        for (final View view : views) {
            view.setOnKeyListener((v, keyCode, event) -> {
                if (isContextKey(keyCode, event)) {
                    return v.performLongClick();
                }
                return false;
            });
        }
    }

    /**
     * FlipPipe: D-pad left/right on a focused spinner steps its
     * selection directly, clamped at both ends, instead of only
     * opening the dropdown on Center and hunting through it. The
     * selection listener fires exactly as for a dropdown pick, so
     * dependent UI (file name, sizes, track visibility) follows.
     * Center still opens the dropdown for jumping further.
     *
     * @param spinners the spinners to make left/right-steppable
     */
    public static void installSpinnerKeys(final Spinner... spinners) {
        for (final Spinner spinner : spinners) {
            spinner.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() != KeyEvent.ACTION_DOWN
                        || (keyCode != KeyEvent.KEYCODE_DPAD_LEFT
                        && keyCode != KeyEvent.KEYCODE_DPAD_RIGHT)) {
                    return false;
                }
                final int count = spinner.getCount();
                if (count <= 1) {
                    return true;
                }
                final int current = spinner.getSelectedItemPosition();
                final int next = keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                        ? Math.max(0, current - 1)
                        : Math.min(count - 1, current + 1);
                if (next != current) {
                    spinner.setSelection(next);
                }
                return true;
            });
        }
    }

    /**
     * FlipPipe: Menu/* long-press plus soft-key stream enqueue on one
     * focused stream row, for surfaces (the subscription feed) whose
     * Groupie item has no key hook of its own. A single key listener
     * carries both, since installing the long-press key alone would
     * replace any soft-key handling and vice versa. While the popup
     * player is up the soft keys fall through to it, as elsewhere.
     *
     * @param view the focused stream row
     * @param item the stream bound to the row
     */
    public static void installStreamKeys(final View view,
                                         final StreamInfoItem item) {
        view.setOnKeyListener((v, keyCode, event) -> {
            if (isContextKey(keyCode, event)) {
                return v.performLongClick();
            }
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && event.getRepeatCount() == 0
                    && keyCode == KeyEvent.KEYCODE_SOFT_LEFT) {
                return enqueueOnSoftKey(v.getContext(), item, true);
            }
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && event.getRepeatCount() == 0
                    && keyCode == KeyEvent.KEYCODE_SOFT_RIGHT) {
                return enqueueOnSoftKey(v.getContext(), item, false);
            }
            return false;
        });
    }

    /**
     * FlipPipe: Menu/* long-press plus soft-key channel enqueue on one
     * focused channel row, for surfaces (subscriptions) whose holder
     * has no soft-key hook of its own. A single key listener carries
     * both, since installing the long-press key alone would replace
     * any soft-key handling and vice versa. While the popup player is
     * up the soft keys fall through to it, as elsewhere.
     *
     * @param view     the focused channel row
     * @param item     the channel bound to the row
     * @param onDelete run on Del, returning whether it was handled,
     *                 or null when the surface offers no delete action
     */
    public static void installChannelKeys(final View view,
                                          final ChannelInfoItem item,
                                          final BooleanSupplier onDelete) {
        view.setOnKeyListener((v, keyCode, event) -> {
            if (isContextKey(keyCode, event)) {
                return v.performLongClick();
            }
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && event.getRepeatCount() == 0
                    && keyCode == KeyEvent.KEYCODE_SOFT_LEFT) {
                return enqueueChannelOnSoftKey(v.getContext(), item, true);
            }
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && event.getRepeatCount() == 0
                    && keyCode == KeyEvent.KEYCODE_SOFT_RIGHT) {
                return enqueueChannelOnSoftKey(v.getContext(), item, false);
            }
            if (isDeleteKey(keyCode, event) && onDelete != null) {
                return onDelete.getAsBoolean();
            }
            return false;
        });
    }
}
