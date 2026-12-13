/*
 * SPDX-FileCopyrightText: 2017-2024 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.fragments.list.kiosk;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;

import com.evernote.android.state.State;

import org.schabi.newpipe.R;
import org.schabi.newpipe.error.ErrorInfo;
import org.schabi.newpipe.error.UserAction;
import org.schabi.newpipe.extractor.ListExtractor;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.kiosk.KioskInfo;
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandlerFactory;
import org.schabi.newpipe.extractor.localization.ContentCountry;
import org.schabi.newpipe.extractor.services.media_ccc.extractors.MediaCCCLiveStreamKiosk;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.fragments.list.BaseListInfoFragment;
import org.schabi.newpipe.player.playqueue.SinglePlayQueue;
import org.schabi.newpipe.util.ExtractorHelper;
import org.schabi.newpipe.util.KeyHelper;
import org.schabi.newpipe.util.KioskTranslator;
import org.schabi.newpipe.util.Localization;
import org.schabi.newpipe.util.NavigationHelper;

import java.util.List;
import java.util.stream.Collectors;

import io.reactivex.rxjava3.core.Single;

public class KioskFragment extends BaseListInfoFragment<StreamInfoItem, KioskInfo> {
    // FlipPipe: menu id for playing the whole kiosk list; no other
    // menu items are added here, and activity items use R.id values.
    private static final int MENU_PLAY_ALL_BACKGROUND = 1000;
    private static final int MENU_ENQUEUE_ALL = 1001;
    private static final int MENU_SHUFFLE_ALL = 1002;
    private static final int MENU_ENQUEUE_NEXT_ALL = 1003;

    @State
    String kioskId = "";
    String kioskTranslatedName;
    @State
    ContentCountry contentCountry;

    /*//////////////////////////////////////////////////////////////////////////
    // Views
    //////////////////////////////////////////////////////////////////////////*/

    public static KioskFragment getInstance(final int serviceId) throws ExtractionException {
        return getInstance(serviceId, NewPipe.getService(serviceId)
                .getKioskList().getDefaultKioskId());
    }

    public static KioskFragment getInstance(final int serviceId, final String kioskId)
            throws ExtractionException {
        final KioskFragment instance = new KioskFragment();
        final StreamingService service = NewPipe.getService(serviceId);
        final ListLinkHandlerFactory kioskLinkHandlerFactory = service.getKioskList()
                .getListLinkHandlerFactoryByType(kioskId);
        instance.setInitialData(serviceId,
                kioskLinkHandlerFactory.fromId(kioskId).getUrl(), kioskId);
        instance.kioskId = kioskId;
        return instance;
    }

    public KioskFragment() {
        super(UserAction.REQUESTED_KIOSK);
    }

    /*//////////////////////////////////////////////////////////////////////////
    // LifeCycle
    //////////////////////////////////////////////////////////////////////////*/

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        kioskTranslatedName = KioskTranslator.getTranslatedKioskName(kioskId, activity);
        name = kioskTranslatedName;
        contentCountry = Localization.getPreferredContentCountry(requireContext());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!Localization.getPreferredContentCountry(requireContext()).equals(contentCountry)) {
            reloadContent();
        }
        if (useAsFrontPage && activity != null) {
            try {
                setTitle(kioskTranslatedName);
            } catch (final Exception e) {
                showSnackBarError(new ErrorInfo(e, UserAction.UI_ERROR, "Setting kiosk title"));
            }
        }
    }

    @Override
    public View onCreateView(@NonNull final LayoutInflater inflater,
                             @Nullable final ViewGroup container,
                             @Nullable final Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_kiosk, container, false);
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Menu
    //////////////////////////////////////////////////////////////////////////*/

    @Override
    public void onCreateOptionsMenu(@NonNull final Menu menu,
                                    @NonNull final MenuInflater inflater) {
        super.onCreateOptionsMenu(menu, inflater);
        final ActionBar supportActionBar = activity.getSupportActionBar();
        if (supportActionBar != null && useAsFrontPage) {
            supportActionBar.setDisplayHomeAsUpEnabled(false);
        }

        // FlipPipe: play the whole kiosk list as a background queue,
        // like Play All on a playlist; trending could only be opened
        // one stream at a time before.
        menu.add(0, MENU_PLAY_ALL_BACKGROUND, 0,
                        R.string.kiosk_play_all_background)
                .setIcon(R.drawable.ic_playlist_play)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        // FlipPipe: or append the whole list to the current queue
        // instead of replacing it.
        menu.add(0, MENU_ENQUEUE_ALL, 1,
                        R.string.kiosk_enqueue_all)
                .setIcon(R.drawable.ic_playlist_add)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        // FlipPipe: or insert the whole list right after the
        // current track.
        menu.add(0, MENU_ENQUEUE_NEXT_ALL, 2,
                        R.string.kiosk_enqueue_next)
                .setIcon(R.drawable.ic_playlist_add)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        // FlipPipe: or shuffle-play the whole list, like 9 on a play
        // button.
        menu.add(0, MENU_SHUFFLE_ALL, 3,
                        R.string.kiosk_shuffle_background)
                .setIcon(R.drawable.ic_shuffle)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull final MenuItem item) {
        if (item.getItemId() == MENU_PLAY_ALL_BACKGROUND
                || item.getItemId() == MENU_ENQUEUE_ALL
                || item.getItemId() == MENU_ENQUEUE_NEXT_ALL
                || item.getItemId() == MENU_SHUFFLE_ALL) {
            final List<StreamInfoItem> streams = infoListAdapter.getItemsList().stream()
                    .filter(StreamInfoItem.class::isInstance)
                    .map(StreamInfoItem.class::cast)
                    .collect(Collectors.toList());
            if (!streams.isEmpty()) {
                if (item.getItemId() == MENU_ENQUEUE_ALL) {
                    NavigationHelper.enqueueOnPlayer(requireContext(),
                            new SinglePlayQueue(streams, 0));
                } else if (item.getItemId() == MENU_ENQUEUE_NEXT_ALL) {
                    NavigationHelper.enqueueNextOnPlayer(requireContext(),
                            new SinglePlayQueue(streams, 0));
                } else if (item.getItemId() == MENU_SHUFFLE_ALL) {
                    KeyHelper.shufflePlayInBackground(requireContext(),
                            new SinglePlayQueue(streams, 0));
                } else {
                    NavigationHelper.playOnBackgroundPlayer(requireContext(),
                            new SinglePlayQueue(streams, 0), false);
                }
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Load and handle
    //////////////////////////////////////////////////////////////////////////*/

    @Override
    public Single<KioskInfo> loadResult(final boolean forceReload) {
        contentCountry = Localization.getPreferredContentCountry(requireContext());
        return ExtractorHelper.getKioskInfo(serviceId, url, forceReload);
    }

    @Override
    public Single<ListExtractor.InfoItemsPage<StreamInfoItem>> loadMoreItemsLogic() {
        return ExtractorHelper.getMoreKioskItems(serviceId, url, currentNextPage);
    }

    /*//////////////////////////////////////////////////////////////////////////
    // Contract
    //////////////////////////////////////////////////////////////////////////*/

    @Override
    public void handleResult(@NonNull final KioskInfo result) {
        super.handleResult(result);

        name = kioskTranslatedName;
        setTitle(kioskTranslatedName);
    }

    @Override
    public void showEmptyState() {
        // show "no live streams" for live stream kiosk
        super.showEmptyState();
        if (MediaCCCLiveStreamKiosk.KIOSK_ID.equals(currentInfo.getId())
                && ServiceList.MediaCCC.getServiceId() == currentInfo.getServiceId()) {
            setEmptyStateMessage(R.string.no_live_streams);
        }
    }
}
