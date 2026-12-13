package org.schabi.newpipe;

import static org.schabi.newpipe.util.SparseItemUtil.fetchStreamInfoAndSaveToDatabase;
import static org.schabi.newpipe.util.external_communication.ShareUtils.shareText;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.PopupMenu;

import androidx.fragment.app.FragmentManager;

import org.schabi.newpipe.database.stream.model.StreamEntity;
import org.schabi.newpipe.download.DownloadDialog;
import org.schabi.newpipe.local.dialog.PlaylistDialog;
import org.schabi.newpipe.player.playqueue.PlayQueue;
import org.schabi.newpipe.player.playqueue.PlayQueueItem;
import org.schabi.newpipe.util.NavigationHelper;
import org.schabi.newpipe.util.SparseItemUtil;

import java.util.List;

public final class QueueItemMenuUtil {
    private QueueItemMenuUtil() {
    }

    public static void openPopupMenu(final PlayQueue playQueue,
                                     final PlayQueueItem item,
                                     final View view,
                                     final boolean hideDetails,
                                     final FragmentManager fragmentManager,
                                     final Context context) {
        final ContextThemeWrapper themeWrapper =
                new ContextThemeWrapper(context, R.style.DarkPopupMenu);

        final PopupMenu popupMenu = new PopupMenu(themeWrapper, view);
        popupMenu.inflate(R.menu.menu_play_queue_item);

        if (hideDetails) {
            popupMenu.getMenu().findItem(R.id.menu_item_details).setVisible(false);
        }

        // FlipPipe: queue reordering is drag-only upstream; the popup
        // (opened with Menu/* on a focused item) is the key path, so it
        // carries move up/down, hidden at the ends of the queue.
        final int queueIndex = playQueue.indexOf(item);
        popupMenu.getMenu().findItem(R.id.menu_item_move_up)
                .setVisible(queueIndex > 0);
        popupMenu.getMenu().findItem(R.id.menu_item_move_down)
                .setVisible(queueIndex >= 0 && queueIndex < playQueue.size() - 1);

        popupMenu.setOnMenuItemClickListener(menuItem -> {
            final int itemId = menuItem.getItemId();
            if (itemId == R.id.menu_item_move_up) {
                final int index = playQueue.indexOf(item);
                if (index > 0) {
                    playQueue.move(index, index - 1);
                }
                return true;
            } else if (itemId == R.id.menu_item_move_down) {
                final int index = playQueue.indexOf(item);
                if (index >= 0 && index < playQueue.size() - 1) {
                    playQueue.move(index, index + 1);
                }
                return true;
            } else if (itemId == R.id.menu_item_remove) {
                final int index = playQueue.indexOf(item);
                playQueue.remove(index);
                return true;
            } else if (itemId == R.id.menu_item_details) {
                // playQueue is null since we don't want any queue change
                NavigationHelper.openVideoDetail(context, item.getServiceId(),
                        item.getUrl(), item.getTitle(), null,
                        false);
                return true;
            } else if (itemId == R.id.menu_item_append_playlist) {
                PlaylistDialog.createCorrespondingDialog(
                        context,
                        List.of(new StreamEntity(item)),
                        dialog -> dialog.show(
                                fragmentManager,
                                "QueueItemMenuUtil@append_playlist"
                        )
                );

                return true;
            } else if (itemId == R.id.menu_item_channel_details) {
                SparseItemUtil.fetchUploaderUrlIfSparse(context, item.getServiceId(),
                        item.getUrl(), item.getUploaderUrl(),
                        // An intent must be used here.
                        // Opening with FragmentManager transactions is not working,
                        // as PlayQueueActivity doesn't use fragments.
                        uploaderUrl -> NavigationHelper.openChannelFragmentUsingIntent(
                                context, item.getServiceId(), uploaderUrl, item.getUploader()
                        ));
                return true;
            } else if (itemId == R.id.menu_item_share) {
                shareText(context, item.getTitle(), item.getUrl(),
                        item.getThumbnails());
                return true;
            } else if (itemId == R.id.menu_item_download) {
                fetchStreamInfoAndSaveToDatabase(context, item.getServiceId(), item.getUrl(),
                        info -> {
                            final DownloadDialog downloadDialog = new DownloadDialog(context,
                                    info);
                            downloadDialog.show(fragmentManager, "downloadDialog");
                        });
                return true;
            }
            return false;
        });

        popupMenu.show();
    }
}
