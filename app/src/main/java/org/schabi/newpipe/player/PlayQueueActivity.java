package org.schabi.newpipe.player;

import static org.schabi.newpipe.QueueItemMenuUtil.openPopupMenu;
import static org.schabi.newpipe.player.helper.PlayerHelper.formatSpeed;

import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ServiceConnection;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.SubMenu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.exoplayer2.PlaybackParameters;

import org.schabi.newpipe.R;
import org.schabi.newpipe.databinding.ActivityPlayerQueueControlBinding;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.fragments.OnScrollBelowItemsListener;
import org.schabi.newpipe.local.dialog.PlaylistDialog;
import org.schabi.newpipe.player.event.PlayerEventListener;
import org.schabi.newpipe.player.helper.PlaybackParameterDialog;
import org.schabi.newpipe.player.helper.PlayerHelper;
import org.schabi.newpipe.player.mediaitem.MediaItemTag;
import org.schabi.newpipe.player.playqueue.PlayQueue;
import org.schabi.newpipe.player.playqueue.PlayQueueAdapter;
import org.schabi.newpipe.player.playqueue.PlayQueueItem;
import org.schabi.newpipe.player.playqueue.PlayQueueItemBuilder;
import org.schabi.newpipe.player.playqueue.PlayQueueItemHolder;
import org.schabi.newpipe.player.playqueue.PlayQueueItemTouchCallback;
import org.schabi.newpipe.util.KeyHelper;
import org.schabi.newpipe.util.Localization;
import org.schabi.newpipe.util.NavigationHelper;
import org.schabi.newpipe.util.PermissionHelper;
import org.schabi.newpipe.util.ServiceHelper;
import org.schabi.newpipe.util.ThemeHelper;
import org.schabi.newpipe.views.FocusOverlayView;

import java.util.List;
import java.util.Optional;

public final class PlayQueueActivity extends AppCompatActivity
        implements PlayerEventListener, SeekBar.OnSeekBarChangeListener,
        View.OnClickListener, PlaybackParameterDialog.Callback {

    private static final String TAG = PlayQueueActivity.class.getSimpleName();

    private static final int SMOOTH_SCROLL_MAXIMUM_DISTANCE = 80;

    private static final int MENU_ID_AUDIO_TRACK = 71;

    private Player player;

    private boolean serviceBound;
    private ServiceConnection serviceConnection;

    private boolean seeking;

    /**
     * The calculated max width for {@code R.id.queue_total_duration}
     * used to set a fixed width for the TextView to prevent {@code R.id.artist_name}
     * from resetting to left when updating the duration text.
     */
    private int queueDurationWidth;

    ////////////////////////////////////////////////////////////////////////////
    // Views
    ////////////////////////////////////////////////////////////////////////////

    private ActivityPlayerQueueControlBinding queueControlBinding;

    private ItemTouchHelper itemTouchHelper;

    private Menu menu;

    ////////////////////////////////////////////////////////////////////////////
    // Activity Lifecycle
    ////////////////////////////////////////////////////////////////////////////

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // FlipPipe: volume keys always drive the music stream here.
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        ThemeHelper.setTheme(this, ServiceHelper.getSelectedServiceId(this));

        queueControlBinding = ActivityPlayerQueueControlBinding.inflate(getLayoutInflater());
        setContentView(queueControlBinding.getRoot());
        // FlipPipe: visible D-pad focus on the queue screen, as elsewhere.
        FocusOverlayView.setupFocusObserver(this);

        setSupportActionBar(queueControlBinding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.title_activity_play_queue);
        }

        serviceConnection = getServiceConnection();
        bind();
    }

    @Override
    public boolean onCreateOptionsMenu(final Menu m) {
        this.menu = m;
        getMenuInflater().inflate(R.menu.menu_play_queue, m);
        getMenuInflater().inflate(R.menu.menu_play_queue_bg, m);
        buildAudioTrackMenu();
        onMaybeMuteChanged();
        // to avoid null reference
        if (player != null) {
            onPlaybackParameterChanged(player.getPlaybackParameters());
        }
        return true;
    }

    // Allow to setup visibility of menuItems
    @Override
    public boolean onPrepareOptionsMenu(final Menu m) {
        if (player != null) {
            menu.findItem(R.id.action_switch_popup)
                    .setVisible(!player.popupPlayerSelected());
            menu.findItem(R.id.action_switch_background)
                    .setVisible(!player.audioPlayerSelected());
        }
        return super.onPrepareOptionsMenu(m);
    }

    @Override
    public boolean onOptionsItemSelected(final MenuItem item) {
        final int itemId = item.getItemId();
        if (itemId == android.R.id.home) {
            finish();
            return true;
        } else if (itemId == R.id.action_settings) {
            NavigationHelper.openSettings(this);
            return true;
        } else if (itemId == R.id.action_clear_queue) {
            openClearQueueDialog();
            return true;
        } else if (itemId == R.id.action_remove_duplicates) {
            openRemoveDuplicatesDialog();
            return true;
        } else if (itemId == R.id.action_remove_played) {
            openRemovePlayedDialog();
            return true;
        } else if (itemId == R.id.action_reverse_upcoming) {
            reverseUpcoming();
            return true;
        } else if (itemId == R.id.action_sort_upcoming) {
            openSortUpcomingDialog();
            return true;
        } else if (itemId == R.id.action_append_playlist) {
            PlaylistDialog.showForPlayQueue(player, getSupportFragmentManager());
            return true;
        } else if (itemId == R.id.action_playback_speed) {
            openPlaybackParameterDialog();
            return true;
        } else if (itemId == R.id.action_mute) {
            player.toggleMute();
            return true;
        } else if (itemId == R.id.action_system_audio) {
            startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS));
            return true;
        } else if (itemId == R.id.action_switch_main) {
            this.player.setRecovery();
            NavigationHelper.playOnMainPlayer(this, player.getPlayQueue(), true);
            return true;
        } else if (itemId == R.id.action_switch_popup) {
            if (PermissionHelper.isPopupEnabledElseAsk(this)) {
                this.player.setRecovery();
                NavigationHelper.playOnPopupPlayer(this, player.getPlayQueue(), true);
            }
            return true;
        } else if (itemId == R.id.action_switch_background) {
            this.player.setRecovery();
            NavigationHelper.playOnBackgroundPlayer(this, player.getPlayQueue(), true);
            return true;
        }

        if (item.getGroupId() == MENU_ID_AUDIO_TRACK) {
            onAudioTrackClick(item.getItemId());
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void openClearQueueDialog() {
        if (player == null || player.getPlayQueue() == null
                || player.getPlayQueue().size() <= 1) {
            return;
        }
        if (!player.getPlayQueue().isComplete()) {
            // Clearing a queue that is still fetching its playlist
            // would only clear the loaded part; the rest would be
            // appended again as it arrives.
            Toast.makeText(this, R.string.queue_still_loading,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        // FlipPipe: focus Cancel, so Center cannot clear the queue
        // by accident.
        KeyHelper.focusDialogButton(new AlertDialog.Builder(this)
                .setTitle(R.string.clear_queue_keep_current)
                .setMessage(R.string.clear_queue_keep_current_message)
                .setPositiveButton(R.string.clear,
                        (dialog, i) -> player.getPlayQueue()
                                .removeAllExceptCurrent())
                .setNegativeButton(R.string.cancel, null)
                .show(), DialogInterface.BUTTON_NEGATIVE);
    }

    private void openRemoveDuplicatesDialog() {
        if (player == null || player.getPlayQueue() == null
                || player.getPlayQueue().size() <= 1) {
            return;
        }
        if (!player.getPlayQueue().isComplete()) {
            // Deduplicating a queue that is still fetching its playlist
            // would miss the part that has not arrived yet.
            Toast.makeText(this, R.string.queue_still_loading,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        // FlipPipe: focus Cancel, so Center cannot remove tracks
        // by accident.
        KeyHelper.focusDialogButton(new AlertDialog.Builder(this)
                .setTitle(R.string.remove_duplicates)
                .setMessage(R.string.remove_duplicates_queue_message)
                .setPositiveButton(R.string.remove, (dialog, i) -> {
                    final int removed = player.getPlayQueue()
                            .removeDuplicates();
                    Toast.makeText(this, removed > 0
                                    ? getString(R.string.duplicates_removed,
                                            removed)
                                    : getString(
                                            R.string.no_duplicates_in_queue),
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show(), DialogInterface.BUTTON_NEGATIVE);
    }

    private void openRemovePlayedDialog() {
        if (player == null || player.getPlayQueue() == null
                || player.getPlayQueue().getIndex() <= 0) {
            Toast.makeText(this, R.string.no_played_in_queue,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        // No still-loading guard: fetched tracks append after the
        // current one, so trimming what is before it cannot race the
        // part of the queue that has not arrived yet.
        // FlipPipe: focus Cancel, so Center cannot remove tracks
        // by accident.
        KeyHelper.focusDialogButton(new AlertDialog.Builder(this)
                .setTitle(R.string.remove_played)
                .setMessage(R.string.remove_played_message)
                .setPositiveButton(R.string.remove, (dialog, i) -> {
                    final int removed = player.getPlayQueue()
                            .removePlayed();
                    Toast.makeText(this, removed > 0
                                    ? getString(R.string.played_removed,
                                            removed)
                                    : getString(
                                            R.string.no_played_in_queue),
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show(), DialogInterface.BUTTON_NEGATIVE);
    }

    private void reverseUpcoming() {
        if (player == null || player.getPlayQueue() == null) {
            return;
        }
        if (!player.getPlayQueue().isComplete()) {
            // Reversing a queue that is still fetching its playlist
            // would only reverse the loaded part; the rest would be
            // appended after it in the original order.
            Toast.makeText(this, R.string.queue_still_loading,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        // No confirmation: reversing again restores the order.
        final int reversed = player.getPlayQueue().reverseUpcoming();
        Toast.makeText(this, reversed > 0
                        ? getString(R.string.upcoming_reversed, reversed)
                        : getString(R.string.no_upcoming_to_reverse),
                Toast.LENGTH_SHORT).show();
    }

    private void openSortUpcomingDialog() {
        if (player == null || player.getPlayQueue() == null) {
            return;
        }
        if (!player.getPlayQueue().isComplete()) {
            // Sorting a queue that is still fetching its playlist
            // would only sort the loaded part; the rest would be
            // appended after it in the original order.
            Toast.makeText(this, R.string.queue_still_loading,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        // FlipPipe: focus Cancel, so Center cannot lose the queue
        // order by accident; unlike reversing, sorting cannot be
        // undone by doing it again.
        KeyHelper.focusDialogButton(new AlertDialog.Builder(this)
                .setTitle(R.string.sort_upcoming)
                .setMessage(R.string.sort_upcoming_message)
                .setPositiveButton(R.string.sort, (dialog, i) -> {
                    final int sorted = player.getPlayQueue()
                            .sortUpcomingByTitle();
                    Toast.makeText(this, sorted > 0
                                    ? getString(R.string.upcoming_sorted,
                                            sorted)
                                    : getString(
                                            R.string.upcoming_already_sorted),
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show(), DialogInterface.BUTTON_NEGATIVE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unbind();
    }

    ////////////////////////////////////////////////////////////////////////////
    // Service Connection
    ////////////////////////////////////////////////////////////////////////////

    private void bind() {
        // Note: this code should not really exist, and PlayerHolder should be used instead, but
        // it will be rewritten when NewPlayer will replace the current player.
        final Intent bindIntent = new Intent(this, PlayerService.class);
        bindIntent.setAction(PlayerService.BIND_PLAYER_HOLDER_ACTION);
        final boolean success = bindService(bindIntent, serviceConnection, BIND_AUTO_CREATE);
        if (!success) {
            unbindService(serviceConnection);
        }
        serviceBound = success;
    }

    private void unbind() {
        if (serviceBound) {
            unbindService(serviceConnection);
            serviceBound = false;
            if (player != null) {
                player.removeActivityListener(this);
            }

            onQueueUpdate(null);
            if (itemTouchHelper != null) {
                itemTouchHelper.attachToRecyclerView(null);
            }

            itemTouchHelper = null;
            player = null;
        }
    }

    private ServiceConnection getServiceConnection() {
        return new ServiceConnection() {
            @Override
            public void onServiceDisconnected(final ComponentName name) {
                Log.d(TAG, "Player service is disconnected");
            }

            @Override
            public void onServiceConnected(final ComponentName name, final IBinder service) {
                Log.d(TAG, "Player service is connected");

                if (service instanceof PlayerService.LocalBinder) {
                    player = ((PlayerService.LocalBinder) service).getService().getPlayer();
                }

                if (player == null || player.getPlayQueue() == null || player.exoPlayerIsNull()) {
                    unbind();
                } else {
                    onQueueUpdate(player.getPlayQueue());
                    buildComponents();
                    if (player != null) {
                        player.setActivityListener(PlayQueueActivity.this);
                    }
                }
            }
        };
    }

    ////////////////////////////////////////////////////////////////////////////
    // Component Building
    ////////////////////////////////////////////////////////////////////////////

    private void buildComponents() {
        buildQueue();
        buildMetadata();
        buildSeekBar();
        buildControls();
    }

    private void buildQueue() {
        queueControlBinding.playQueue.setLayoutManager(new LinearLayoutManager(this));
        queueControlBinding.playQueue.setClickable(true);
        queueControlBinding.playQueue.setLongClickable(true);
        queueControlBinding.playQueue.clearOnScrollListeners();
        queueControlBinding.playQueue.addOnScrollListener(getQueueScrollListener());

        itemTouchHelper = new ItemTouchHelper(getItemTouchCallback());
        itemTouchHelper.attachToRecyclerView(queueControlBinding.playQueue);
    }

    private void buildMetadata() {
        queueControlBinding.metadata.setOnClickListener(this);
        queueControlBinding.songName.setSelected(true);
        queueControlBinding.artistName.setSelected(true);
    }

    private void buildSeekBar() {
        queueControlBinding.seekBar.setOnSeekBarChangeListener(this);
        queueControlBinding.liveSync.setOnClickListener(this);
    }

    private void buildControls() {
        queueControlBinding.controlRepeat.setOnClickListener(this);
        queueControlBinding.controlBackward.setOnClickListener(this);
        queueControlBinding.controlFastRewind.setOnClickListener(this);
        queueControlBinding.controlPlayPause.setOnClickListener(this);
        queueControlBinding.controlFastForward.setOnClickListener(this);
        queueControlBinding.controlForward.setOnClickListener(this);
        queueControlBinding.controlShuffle.setOnClickListener(this);
    }

    ////////////////////////////////////////////////////////////////////////////
    // Component Helpers
    ////////////////////////////////////////////////////////////////////////////

    private OnScrollBelowItemsListener getQueueScrollListener() {
        return new OnScrollBelowItemsListener() {
            @Override
            public void onScrolledDown(final RecyclerView recyclerView) {
                if (player != null && player.getPlayQueue() != null
                        && !player.getPlayQueue().isComplete()) {
                    player.getPlayQueue().fetch();
                } else {
                    queueControlBinding.playQueue.clearOnScrollListeners();
                }
            }
        };
    }

    private ItemTouchHelper.SimpleCallback getItemTouchCallback() {
        return new PlayQueueItemTouchCallback() {
            @Override
            public void onMove(final int sourceIndex, final int targetIndex) {
                if (player != null) {
                    player.getPlayQueue().move(sourceIndex, targetIndex);
                }
            }

            @Override
            public void onSwiped(final int index) {
                if (index != -1) {
                    player.getPlayQueue().remove(index);
                }
            }
        };
    }

    private PlayQueueItemBuilder.OnSelectedListener getOnSelectedListener() {
        return new PlayQueueItemBuilder.OnSelectedListener() {
            @Override
            public void selected(final PlayQueueItem item, final View view) {
                if (player != null) {
                    player.selectQueueItem(item);
                }
            }

            @Override
            public void held(final PlayQueueItem item, final View view) {
                if (player != null && player.getPlayQueue().indexOf(item) != -1) {
                    openPopupMenu(player.getPlayQueue(), item, view, false,
                            getSupportFragmentManager(), PlayQueueActivity.this);
                }
            }

            @Override
            public void removed(final PlayQueueItem item, final View view) {
                if (player != null) {
                    final int index = player.getPlayQueue().indexOf(item);
                    if (index != -1) {
                        player.getPlayQueue().remove(index);
                    }
                }
            }

            @Override
            public void onStartDrag(final PlayQueueItemHolder viewHolder) {
                if (itemTouchHelper != null) {
                    itemTouchHelper.startDrag(viewHolder);
                }
            }
        };
    }

    private void scrollToSelected() {
        if (player == null) {
            return;
        }

        final int currentPlayingIndex = player.getPlayQueue().getIndex();
        final int currentVisibleIndex;
        if (queueControlBinding.playQueue.getLayoutManager() instanceof LinearLayoutManager) {
            final LinearLayoutManager layout =
                    (LinearLayoutManager) queueControlBinding.playQueue.getLayoutManager();
            currentVisibleIndex = layout.findFirstVisibleItemPosition();
        } else {
            currentVisibleIndex = 0;
        }

        final int distance = Math.abs(currentPlayingIndex - currentVisibleIndex);
        if (distance < SMOOTH_SCROLL_MAXIMUM_DISTANCE) {
            queueControlBinding.playQueue.smoothScrollToPosition(currentPlayingIndex);
        } else {
            queueControlBinding.playQueue.scrollToPosition(currentPlayingIndex);
        }
        // FlipPipe: the queue opened with D-pad focus nowhere, so the
        // first press landed wherever focus search went. Land on the
        // current track when nothing meaningful holds focus; a focused
        // control or queue item keeps focus on track changes.
        KeyHelper.focusItemIfUnfocused(this, queueControlBinding.playQueue,
                currentPlayingIndex);
    }

    private void updateQueueTime(final int currentProgress) {
        if (player == null || player.getPlayQueue() == null) {
            queueControlBinding.queueTotalDuration.setVisibility(View.GONE);
            return;
        }

        final PlayQueue playQueue = player.getPlayQueue();
        final List<PlayQueueItem> streams = playQueue.getStreams();
        final int currentIndex = playQueue.getIndex();

        if (streams.isEmpty() || currentIndex < 0 || currentIndex >= streams.size()) {
            queueControlBinding.queueTotalDuration.setVisibility(View.GONE);
            return;
        }

        final long before = streams.subList(0, currentIndex).stream()
                .mapToLong(PlayQueueItem::getDuration)
                .sum();

        final long total = streams.stream()
                .mapToLong(PlayQueueItem::getDuration)
                .sum();

        final long queueProgress = before + currentProgress / 1000L;
        final String totalDuration = Localization.getDurationString(total);

        // Calculate the max width for the queue time to prevent resetting the artist marquee's
        // scrolling position when the artist name is longer than the space available.
        // Without a fixed width the scrolling position is reset every second when updating
        // the text and thus the width of queueTotalDuration.

        // Use the widest digit for the progress part while preserving its duration format.
        final StringBuilder widestProgressDuration = new StringBuilder(totalDuration.length());
        for (int i = 0; i < totalDuration.length(); i++) {
            final char character = totalDuration.charAt(i);
            widestProgressDuration.append(Character.isDigit(character) ? '8' : character);
        }

        final TextView queueDuration = queueControlBinding.queueTotalDuration;
        final float progressWidth = queueDuration.getPaint()
                .measureText(widestProgressDuration.toString());
        final float totalWidth = queueDuration.getPaint().measureText(totalDuration);
        final float separatorWidth = queueDuration.getPaint().measureText(" / ");

        final int durationWidth = Math.round(progressWidth + separatorWidth + totalWidth);

        if (queueDurationWidth != durationWidth) {
            queueDuration.setWidth(durationWidth);
            queueDurationWidth = durationWidth;
        }

        queueDuration.setText(
                Localization.getDurationString(queueProgress) + " / " + totalDuration
        );
        queueDuration.setVisibility(View.VISIBLE);
    }

    ////////////////////////////////////////////////////////////////////////////
    // FlipPipe keypad transport (same map as the player sheet: 5 play/pause,
    // 4/6 seek, 1/3 previous/next; 7 repeat, 9 shuffle). This screen had no
    // key handling at all, so the now-playing controls were D-pad-focus only.
    ////////////////////////////////////////////////////////////////////////////

    @Override
    public boolean onKeyDown(final int keyCode, final KeyEvent event) {
        // FlipPipe: swallow auto-repeats of held toggle/one-shot keys
        // (5/1/3/7/9/0); seek (4/6) and speed-step (2/8) keep repeating.
        if (KeyHelper.isRepeatToIgnore(keyCode, event)) {
            return true;
        }
        if (player != null) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_5:
                case KeyEvent.KEYCODE_SPACE:
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                // FlipPipe: green Call toggles play/pause here too.
                case KeyEvent.KEYCODE_CALL:
                    player.playPause();
                    return true;
                // FlipPipe: red End pauses instead of leaving.
                case KeyEvent.KEYCODE_ENDCALL:
                    if (player.isPlaying()) {
                        player.playPause();
                    }
                    return true;
                case KeyEvent.KEYCODE_MEDIA_PLAY:
                    if (!player.isPlaying()) {
                        player.playPause();
                    }
                    return true;
                case KeyEvent.KEYCODE_MEDIA_PAUSE:
                    if (player.isPlaying()) {
                        player.playPause();
                    }
                    return true;
                case KeyEvent.KEYCODE_4:
                case KeyEvent.KEYCODE_MEDIA_REWIND:
                    player.fastRewind();
                    return true;
                case KeyEvent.KEYCODE_6:
                case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                    player.fastForward();
                    return true;
                case KeyEvent.KEYCODE_1:
                case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                    player.playPrevious();
                    return true;
                case KeyEvent.KEYCODE_3:
                case KeyEvent.KEYCODE_MEDIA_NEXT:
                    player.playNext();
                    return true;
                case KeyEvent.KEYCODE_7:
                    player.cycleNextRepeatMode();
                    return true;
                case KeyEvent.KEYCODE_9:
                    player.toggleShuffleModeEnabled();
                    return true;
                case KeyEvent.KEYCODE_2:
                    player.stepPlaybackSpeed(false);
                    return true;
                case KeyEvent.KEYCODE_8:
                    player.stepPlaybackSpeed(true);
                    return true;
                case KeyEvent.KEYCODE_0:
                    player.cycleSleepTimer();
                    return true;
                default:
                    break;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    ////////////////////////////////////////////////////////////////////////////
    // Component On-Click Listener
    ////////////////////////////////////////////////////////////////////////////

    @Override
    public void onClick(final View view) {
        if (player == null) {
            return;
        }

        if (view.getId() == queueControlBinding.controlRepeat.getId()) {
            player.cycleNextRepeatMode();
        } else if (view.getId() == queueControlBinding.controlBackward.getId()) {
            player.playPrevious();
        } else if (view.getId() == queueControlBinding.controlFastRewind.getId()) {
            player.fastRewind();
        } else if (view.getId() == queueControlBinding.controlPlayPause.getId()) {
            player.playPause();
        } else if (view.getId() == queueControlBinding.controlFastForward.getId()) {
            player.fastForward();
        } else if (view.getId() == queueControlBinding.controlForward.getId()) {
            player.playNext();
        } else if (view.getId() == queueControlBinding.controlShuffle.getId()) {
            player.toggleShuffleModeEnabled();
        } else if (view.getId() == queueControlBinding.metadata.getId()) {
            scrollToSelected();
        } else if (view.getId() == queueControlBinding.liveSync.getId()) {
            player.seekToDefault();
        }
    }

    ////////////////////////////////////////////////////////////////////////////
    // Playback Parameters
    ////////////////////////////////////////////////////////////////////////////

    private void openPlaybackParameterDialog() {
        if (player == null) {
            return;
        }
        PlaybackParameterDialog.newInstance(player.getPlaybackSpeed(), player.getPlaybackPitch(),
                player.getPlaybackSkipSilence(), this).show(getSupportFragmentManager(), TAG);
    }

    @Override
    public void onPlaybackParameterChanged(final float playbackTempo, final float playbackPitch,
                                           final boolean playbackSkipSilence) {
        if (player != null) {
            player.setPlaybackParameters(playbackTempo, playbackPitch, playbackSkipSilence);
            onPlaybackParameterChanged(player.getPlaybackParameters());
        }
    }

    ////////////////////////////////////////////////////////////////////////////
    // Seekbar Listener
    ////////////////////////////////////////////////////////////////////////////

    @Override
    public void onProgressChanged(final SeekBar seekBar, final int progress,
                                  final boolean fromUser) {
        if (fromUser) {
            final String seekTime = Localization.getDurationString(progress / 1000);
            queueControlBinding.currentTime.setText(seekTime);
            queueControlBinding.seekDisplay.setText(seekTime);
        }
    }

    @Override
    public void onStartTrackingTouch(final SeekBar seekBar) {
        seeking = true;
        queueControlBinding.seekDisplay.setVisibility(View.VISIBLE);
    }

    @Override
    public void onStopTrackingTouch(final SeekBar seekBar) {
        if (player != null) {
            player.seekTo(seekBar.getProgress());
        }
        queueControlBinding.seekDisplay.setVisibility(View.GONE);
        seeking = false;
    }

    ////////////////////////////////////////////////////////////////////////////
    // Binding Service Listener
    ////////////////////////////////////////////////////////////////////////////

    @Override
    public void onQueueUpdate(@Nullable final PlayQueue queue) {
        if (queue == null) {
            queueControlBinding.playQueue.setAdapter(null);
        } else {
            final PlayQueueAdapter adapter = new PlayQueueAdapter(this, queue);
            adapter.setSelectedListener(getOnSelectedListener());
            queueControlBinding.playQueue.setAdapter(adapter);
        }
    }

    @Override
    public void onPlaybackUpdate(final int state, final int repeatMode, final boolean shuffled,
                                 final PlaybackParameters parameters) {
        onStateChanged(state);
        onPlayModeChanged(repeatMode, shuffled);
        onPlaybackParameterChanged(parameters);
        onMaybeMuteChanged();
    }

    @Override
    public void onProgressUpdate(final int currentProgress, final int duration,
                                 final int bufferPercent) {
        // Set buffer progress
        queueControlBinding.seekBar.setSecondaryProgress((int) (queueControlBinding.seekBar.getMax()
                * ((float) bufferPercent / 100)));

        // Set Duration
        queueControlBinding.seekBar.setMax(duration);
        // FlipPipe: D-pad left/right on the focused seekbar steps by the
        // configured seek duration, like the player seekbar, instead of
        // the (max - min) / 20 default setMax would otherwise apply.
        if (player != null) {
            queueControlBinding.seekBar.setKeyProgressIncrement(
                    PlayerHelper.retrieveSeekDurationFromPreferences(player));
        }
        queueControlBinding.endTime.setText(Localization.getDurationString(duration / 1000));

        // Set current time if not seeking
        if (!seeking) {
            queueControlBinding.seekBar.setProgress(currentProgress);
            queueControlBinding.currentTime.setText(Localization
                    .getDurationString(currentProgress / 1000));
        }

        if (player != null) {
            queueControlBinding.liveSync.setClickable(!player.isLiveEdge());
        }

        // this will make sure progressCurrentTime has the same width as progressEndTime
        final ViewGroup.LayoutParams currentTimeParams =
                queueControlBinding.currentTime.getLayoutParams();
        currentTimeParams.width = queueControlBinding.endTime.getWidth();
        queueControlBinding.currentTime.setLayoutParams(currentTimeParams);
        updateQueueTime(currentProgress);
    }

    @Override
    public void onMetadataUpdate(final StreamInfo info, final PlayQueue queue) {
        if (info != null) {
            queueControlBinding.songName.setText(info.getName());
            queueControlBinding.artistName.setText(info.getUploaderName());

            queueControlBinding.endTime.setVisibility(View.GONE);
            queueControlBinding.liveSync.setVisibility(View.GONE);
            switch (info.getStreamType()) {
                case LIVE_STREAM:
                case AUDIO_LIVE_STREAM:
                    queueControlBinding.liveSync.setVisibility(View.VISIBLE);
                    break;
                default:
                    queueControlBinding.endTime.setVisibility(View.VISIBLE);
                    break;
            }

            scrollToSelected();
        }
    }

    @Override
    public void onServiceStopped() {
        unbind();
        finish();
    }

    ////////////////////////////////////////////////////////////////////////////
    // Binding Service Helper
    ////////////////////////////////////////////////////////////////////////////

    private void onStateChanged(final int state) {
        final ImageButton playPauseButton = queueControlBinding.controlPlayPause;
        switch (state) {
            case Player.STATE_PAUSED:
                playPauseButton.setImageResource(R.drawable.ic_play_arrow);
                playPauseButton.setContentDescription(getString(R.string.play));
                break;
            case Player.STATE_PLAYING:
                playPauseButton.setImageResource(R.drawable.ic_pause);
                playPauseButton.setContentDescription(getString(R.string.pause));
                break;
            case Player.STATE_COMPLETED:
                playPauseButton.setImageResource(R.drawable.ic_replay);
                playPauseButton.setContentDescription(getString(R.string.replay));
                break;
            default:
                break;
        }

        switch (state) {
            case Player.STATE_PAUSED:
            case Player.STATE_PLAYING:
            case Player.STATE_COMPLETED:
                queueControlBinding.controlPlayPause.setClickable(true);
                queueControlBinding.controlPlayPause.setVisibility(View.VISIBLE);
                queueControlBinding.controlProgressBar.setVisibility(View.GONE);
                break;
            default:
                queueControlBinding.controlPlayPause.setClickable(false);
                queueControlBinding.controlPlayPause.setVisibility(View.INVISIBLE);
                queueControlBinding.controlProgressBar.setVisibility(View.VISIBLE);
                break;
        }
    }

    private void onPlayModeChanged(final int repeatMode, final boolean shuffled) {
        switch (repeatMode) {
            case com.google.android.exoplayer2.Player.REPEAT_MODE_OFF:
                queueControlBinding.controlRepeat.setImageResource(
                        com.google.android.exoplayer2.ui.R.drawable.exo_controls_repeat_off);
                break;
            case com.google.android.exoplayer2.Player.REPEAT_MODE_ONE:
                queueControlBinding.controlRepeat.setImageResource(
                        com.google.android.exoplayer2.ui.R.drawable.exo_controls_repeat_one);
                break;
            case com.google.android.exoplayer2.Player.REPEAT_MODE_ALL:
                queueControlBinding.controlRepeat.setImageResource(
                        com.google.android.exoplayer2.ui.R.drawable.exo_controls_repeat_all);
                break;
        }

        final int shuffleAlpha = shuffled ? 255 : 77;
        queueControlBinding.controlShuffle.setImageAlpha(shuffleAlpha);
    }

    private void onPlaybackParameterChanged(@Nullable final PlaybackParameters parameters) {
        if (parameters != null && menu != null && player != null) {
            final MenuItem item = menu.findItem(R.id.action_playback_speed);
            item.setTitle(formatSpeed(parameters.speed));
        }
    }

    private void onMaybeMuteChanged() {
        if (menu != null && player != null) {
            final MenuItem item = menu.findItem(R.id.action_mute);

            //Change the mute-button item in ActionBar
            //1) Text change:
            item.setTitle(player.isMuted() ? R.string.unmute : R.string.mute);

            //2) Icon change accordingly to current App Theme
            // using rootView.getContext() because getApplicationContext() didn't work
            item.setIcon(player.isMuted() ? R.drawable.ic_volume_off : R.drawable.ic_volume_up);
        }
    }

    @Override
    public void onAudioTrackUpdate() {
        buildAudioTrackMenu();
    }

    private void buildAudioTrackMenu() {
        if (menu == null) {
            return;
        }

        final MenuItem audioTrackSelector = menu.findItem(R.id.action_audio_track);
        final List<AudioStream> availableStreams =
                Optional.ofNullable(player)
                        .map(Player::getCurrentMetadata)
                        .flatMap(MediaItemTag::getMaybeAudioTrack)
                        .map(MediaItemTag.AudioTrack::getAudioStreams)
                        .orElse(null);
        final Optional<AudioStream> selectedAudioStream = Optional.ofNullable(player)
                .flatMap(Player::getSelectedAudioStream);

        if (availableStreams == null || availableStreams.size() < 2
                || selectedAudioStream.isEmpty()) {
            audioTrackSelector.setVisible(false);
        } else {
            final SubMenu audioTrackMenu = audioTrackSelector.getSubMenu();
            audioTrackMenu.clear();

            for (int i = 0; i < availableStreams.size(); i++) {
                final AudioStream audioStream = availableStreams.get(i);
                audioTrackMenu.add(MENU_ID_AUDIO_TRACK, i, Menu.NONE,
                        Localization.audioTrackName(this, audioStream));
            }

            final AudioStream s = selectedAudioStream.get();
            final String trackName = Localization.audioTrackName(this, s);
            audioTrackSelector.setTitle(
                    getString(R.string.play_queue_audio_track, trackName));

            final String shortName = s.getAudioLocale() != null
                    ? s.getAudioLocale().getLanguage() : trackName;
            audioTrackSelector.setTitleCondensed(
                    shortName.substring(0, Math.min(shortName.length(), 2)));
            audioTrackSelector.setVisible(true);
        }
    }

    /**
     * Called when an item from the audio track selector is selected.
     *
     * @param itemId index of the selected item
     */
    private void onAudioTrackClick(final int itemId) {
        if (player.getCurrentMetadata() == null) {
            return;
        }
        player.getCurrentMetadata().getMaybeAudioTrack().ifPresent(audioTrack -> {
            final List<AudioStream> availableStreams = audioTrack.getAudioStreams();
            final int selectedStreamIndex = audioTrack.getSelectedAudioStreamIndex();
            if (selectedStreamIndex == itemId || availableStreams.size() <= itemId) {
                return;
            }

            final String newAudioTrack = availableStreams.get(itemId).getAudioTrackId();
            player.setAudioTrack(newAudioTrack);
        });
    }
}
