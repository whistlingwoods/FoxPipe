package org.schabi.newpipe.player.playqueue;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.StreamType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

@SuppressWarnings("checkstyle:HideUtilityClassConstructor")
public class PlayQueueTest {
    static PlayQueue makePlayQueue(final int index, final List<PlayQueueItem> streams) {
        // I tried using Mockito, but it didn't work for some reason
        return new PlayQueue(index, streams) {
            @Override
            public boolean isComplete() {
                throw new UnsupportedOperationException();
            }

            @Override
            public void fetch() {
                throw new UnsupportedOperationException();
            }
        };
    }

    static PlayQueueItem makeItemWithUrl(final String url) {
        final StreamInfoItem infoItem = new StreamInfoItem(
                0, url, "", StreamType.VIDEO_STREAM
        );
        return new PlayQueueItem(infoItem);
    }

    static PlayQueueItem makeItemWithTitle(final String url,
                                           final String title) {
        final StreamInfoItem infoItem = new StreamInfoItem(
                0, url, title, StreamType.VIDEO_STREAM
        );
        return new PlayQueueItem(infoItem);
    }

    public static class SetIndexTests {
        private static final int SIZE = 5;
        private PlayQueue nonEmptyQueue;
        private PlayQueue emptyQueue;

        @Before
        public void setup() {
            final List<PlayQueueItem> streams = new ArrayList<>(5);
            for (int i = 0; i < 5; ++i) {
                streams.add(makeItemWithUrl("URL_" + i));
            }
            nonEmptyQueue = spy(makePlayQueue(0, streams));
            emptyQueue = spy(makePlayQueue(0, new ArrayList<>()));
        }

        @Test
        public void negative() {
            nonEmptyQueue.setIndex(-5);
            assertEquals(0, nonEmptyQueue.getIndex());

            emptyQueue.setIndex(-5);
            assertEquals(0, nonEmptyQueue.getIndex());
        }

        @Test
        public void inBounds() {
            nonEmptyQueue.setIndex(2);
            assertEquals(2, nonEmptyQueue.getIndex());

            // emptyQueue not tested because 0 isn't technically inBounds
        }

        @Test
        public void outOfBoundIsComplete() {
            doReturn(true).when(nonEmptyQueue).isComplete();
            nonEmptyQueue.setIndex(7);
            assertEquals(2, nonEmptyQueue.getIndex());

            doReturn(true).when(emptyQueue).isComplete();
            emptyQueue.setIndex(2);
            assertEquals(0, emptyQueue.getIndex());
        }

        @Test
        public void outOfBoundsNotComplete() {
            doReturn(false).when(nonEmptyQueue).isComplete();
            nonEmptyQueue.setIndex(7);
            assertEquals(SIZE - 1, nonEmptyQueue.getIndex());

            doReturn(false).when(emptyQueue).isComplete();
            emptyQueue.setIndex(2);
            assertEquals(0, emptyQueue.getIndex());
        }

        @Test
        public void indexZero() {
            nonEmptyQueue.setIndex(0);
            assertEquals(0, nonEmptyQueue.getIndex());

            doReturn(true).when(emptyQueue).isComplete();
            emptyQueue.setIndex(0);
            assertEquals(0, emptyQueue.getIndex());

            doReturn(false).when(emptyQueue).isComplete();
            emptyQueue.setIndex(0);
            assertEquals(0, emptyQueue.getIndex());
        }

        @Test
        public void addToHistory() {
            nonEmptyQueue.setIndex(0);
            assertFalse(nonEmptyQueue.previous());

            nonEmptyQueue.setIndex(3);
            assertTrue(nonEmptyQueue.previous());
            assertEquals("URL_0", Objects.requireNonNull(nonEmptyQueue.getItem()).getUrl());
        }
    }

    public static class GetItemTests {
        private static List<PlayQueueItem> streams;
        private PlayQueue queue;

        @BeforeClass
        public static void init() {
            streams = new ArrayList<>(Collections.nCopies(5, makeItemWithUrl("OTHER_URL")));
            streams.set(3, makeItemWithUrl("TARGET_URL"));
        }

        @Before
        public void setup() {
            queue = makePlayQueue(0, streams);
        }

        @Test
        public void inBounds() {
            assertEquals("TARGET_URL", Objects.requireNonNull(queue.getItem(3)).getUrl());
            assertEquals("OTHER_URL", Objects.requireNonNull(queue.getItem(1)).getUrl());
        }

        @Test
        public void outOfBounds() {
            assertNull(queue.getItem(-1));
            assertNull(queue.getItem(5));
        }

        @Test
        public void itemsAreNotCloned() {
            final PlayQueueItem item = makeItemWithUrl("A url");
            final PlayQueue playQueue = makePlayQueue(0, List.of(item));

            // make sure that items are not cloned when added to the queue
            assertSame(playQueue.getItem(), item);
        }
    }

    public static class RemoveAllExceptCurrentTests {
        @Test
        public void keepsOnlyCurrent() {
            final List<PlayQueueItem> streams = new ArrayList<>(5);
            for (int i = 0; i < 5; ++i) {
                streams.add(makeItemWithUrl("URL_" + i));
            }
            final PlayQueue queue = makePlayQueue(2, streams);
            queue.removeAllExceptCurrent();
            assertEquals(1, queue.size());
            assertEquals(0, queue.getIndex());
            assertEquals("URL_2",
                    Objects.requireNonNull(queue.getItem()).getUrl());
            assertFalse(queue.previous());
        }

        @Test
        public void singleItemIsUntouched() {
            final PlayQueue queue = makePlayQueue(0,
                    List.of(makeItemWithUrl("URL_0")));
            queue.removeAllExceptCurrent();
            assertEquals(1, queue.size());
            assertEquals(0, queue.getIndex());
        }
    }

    public static class RemoveDuplicatesTests {
        @Test
        public void keepsFirstCopyOfEach() {
            final PlayQueue queue = makePlayQueue(0, List.of(
                    makeItemWithUrl("URL_0"),
                    makeItemWithUrl("URL_1"),
                    makeItemWithUrl("URL_0"),
                    makeItemWithUrl("URL_2"),
                    makeItemWithUrl("URL_1")));
            assertEquals(2, queue.removeDuplicates());
            assertEquals(3, queue.size());
            assertEquals(0, queue.getIndex());
            assertEquals("URL_0",
                    Objects.requireNonNull(queue.getItem(0)).getUrl());
            assertEquals("URL_1",
                    Objects.requireNonNull(queue.getItem(1)).getUrl());
            assertEquals("URL_2",
                    Objects.requireNonNull(queue.getItem(2)).getUrl());
        }

        @Test
        public void keepsPlayingCopyOverEarlierCopy() {
            final PlayQueueItem playing = makeItemWithUrl("URL_0");
            final PlayQueue queue = makePlayQueue(2, List.of(
                    makeItemWithUrl("URL_0"),
                    makeItemWithUrl("URL_1"),
                    playing,
                    makeItemWithUrl("URL_0")));
            assertEquals(2, queue.removeDuplicates());
            assertEquals(2, queue.size());
            assertEquals(1, queue.getIndex());
            assertSame(playing, queue.getItem());
            assertEquals("URL_1",
                    Objects.requireNonNull(queue.getItem(0)).getUrl());
        }

        @Test
        public void noDuplicatesRemovesNothing() {
            final PlayQueue queue = makePlayQueue(1, List.of(
                    makeItemWithUrl("URL_0"),
                    makeItemWithUrl("URL_1")));
            assertEquals(0, queue.removeDuplicates());
            assertEquals(2, queue.size());
            assertEquals(1, queue.getIndex());
        }
    }

    public static class RemovePlayedTests {
        @Test
        public void keepsCurrentAndUpcoming() {
            final List<PlayQueueItem> streams = new ArrayList<>(5);
            for (int i = 0; i < 5; ++i) {
                streams.add(makeItemWithUrl("URL_" + i));
            }
            final PlayQueue queue = makePlayQueue(2, streams);
            assertEquals(2, queue.removePlayed());
            assertEquals(3, queue.size());
            assertEquals(0, queue.getIndex());
            assertEquals("URL_2",
                    Objects.requireNonNull(queue.getItem()).getUrl());
            assertEquals("URL_4",
                    Objects.requireNonNull(queue.getItem(2)).getUrl());
            assertFalse(queue.previous());
        }

        @Test
        public void atStartRemovesNothing() {
            final PlayQueue queue = makePlayQueue(0, List.of(
                    makeItemWithUrl("URL_0"),
                    makeItemWithUrl("URL_1")));
            assertEquals(0, queue.removePlayed());
            assertEquals(2, queue.size());
            assertEquals(0, queue.getIndex());
        }
    }

    public static class ReverseUpcomingTests {
        @Test
        public void reversesOnlyUpcoming() {
            final List<PlayQueueItem> streams = new ArrayList<>(5);
            for (int i = 0; i < 5; ++i) {
                streams.add(makeItemWithUrl("URL_" + i));
            }
            final PlayQueue queue = makePlayQueue(1, streams);
            assertEquals(3, queue.reverseUpcoming());
            assertEquals(1, queue.getIndex());
            assertEquals("URL_0",
                    Objects.requireNonNull(queue.getItem(0)).getUrl());
            assertEquals("URL_1",
                    Objects.requireNonNull(queue.getItem(1)).getUrl());
            assertEquals("URL_4",
                    Objects.requireNonNull(queue.getItem(2)).getUrl());
            assertEquals("URL_3",
                    Objects.requireNonNull(queue.getItem(3)).getUrl());
            assertEquals("URL_2",
                    Objects.requireNonNull(queue.getItem(4)).getUrl());
        }

        @Test
        public void reversingTwiceRestoresOrder() {
            final PlayQueue queue = makePlayQueue(0, List.of(
                    makeItemWithUrl("URL_0"),
                    makeItemWithUrl("URL_1"),
                    makeItemWithUrl("URL_2")));
            assertEquals(2, queue.reverseUpcoming());
            assertEquals(2, queue.reverseUpcoming());
            assertEquals("URL_1",
                    Objects.requireNonNull(queue.getItem(1)).getUrl());
            assertEquals("URL_2",
                    Objects.requireNonNull(queue.getItem(2)).getUrl());
        }

        @Test
        public void singleUpcomingReversesNothing() {
            final PlayQueue queue = makePlayQueue(0, List.of(
                    makeItemWithUrl("URL_0"),
                    makeItemWithUrl("URL_1")));
            assertEquals(0, queue.reverseUpcoming());
            assertEquals("URL_1",
                    Objects.requireNonNull(queue.getItem(1)).getUrl());
        }
    }

    public static class SortUpcomingByTitleTests {
        @Test
        public void sortsOnlyUpcomingCaseInsensitively() {
            final PlayQueue queue = makePlayQueue(1, List.of(
                    makeItemWithTitle("URL_0", "zebra"),
                    makeItemWithTitle("URL_1", "middle"),
                    makeItemWithTitle("URL_2", "banana"),
                    makeItemWithTitle("URL_3", "Apple"),
                    makeItemWithTitle("URL_4", "cherry")));
            assertEquals(3, queue.sortUpcomingByTitle());
            assertEquals(1, queue.getIndex());
            assertEquals("URL_0",
                    Objects.requireNonNull(queue.getItem(0)).getUrl());
            assertEquals("URL_1",
                    Objects.requireNonNull(queue.getItem(1)).getUrl());
            assertEquals("URL_3",
                    Objects.requireNonNull(queue.getItem(2)).getUrl());
            assertEquals("URL_2",
                    Objects.requireNonNull(queue.getItem(3)).getUrl());
            assertEquals("URL_4",
                    Objects.requireNonNull(queue.getItem(4)).getUrl());
        }

        @Test
        public void sameTitleKeepsRelativeOrder() {
            final PlayQueue queue = makePlayQueue(0, List.of(
                    makeItemWithTitle("URL_0", "playing"),
                    makeItemWithTitle("URL_1", "same"),
                    makeItemWithTitle("URL_2", "aaa"),
                    makeItemWithTitle("URL_3", "same")));
            assertEquals(3, queue.sortUpcomingByTitle());
            assertEquals("URL_2",
                    Objects.requireNonNull(queue.getItem(1)).getUrl());
            assertEquals("URL_1",
                    Objects.requireNonNull(queue.getItem(2)).getUrl());
            assertEquals("URL_3",
                    Objects.requireNonNull(queue.getItem(3)).getUrl());
        }

        @Test
        public void alreadySortedSortsNothing() {
            final PlayQueue queue = makePlayQueue(0, List.of(
                    makeItemWithTitle("URL_0", "playing"),
                    makeItemWithTitle("URL_1", "apple"),
                    makeItemWithTitle("URL_2", "Banana")));
            assertEquals(0, queue.sortUpcomingByTitle());
            assertEquals("URL_1",
                    Objects.requireNonNull(queue.getItem(1)).getUrl());
            assertEquals("URL_2",
                    Objects.requireNonNull(queue.getItem(2)).getUrl());
        }
    }

    public static class EqualsTests {
        private final PlayQueueItem item1 = makeItemWithUrl("URL_1");
        private final PlayQueueItem item2 = makeItemWithUrl("URL_2");

        @Test
        public void sameStreams() {
            final List<PlayQueueItem> streams = Collections.nCopies(5, item1);
            final PlayQueue queue1 = makePlayQueue(0, streams);
            final PlayQueue queue2 = makePlayQueue(0, streams);
            assertTrue(queue1.equalStreams(queue2));
            assertTrue(queue1.equalStreamsAndIndex(queue2));
        }

        @Test
        public void sameStreamsDifferentIndex() {
            final List<PlayQueueItem> streams = Collections.nCopies(5, item1);
            final PlayQueue queue1 = makePlayQueue(1, streams);
            final PlayQueue queue2 = makePlayQueue(4, streams);
            assertTrue(queue1.equalStreams(queue2));
            assertFalse(queue1.equalStreamsAndIndex(queue2));
        }

        @Test
        public void sameSizeDifferentItems() {
            final List<PlayQueueItem> streams1 = Collections.nCopies(5, item1);
            final List<PlayQueueItem> streams2 = Collections.nCopies(5, item2);
            final PlayQueue queue1 = makePlayQueue(0, streams1);
            final PlayQueue queue2 = makePlayQueue(0, streams2);
            assertFalse(queue1.equalStreams(queue2));
        }

        @Test
        public void differentSizeStreams() {
            final List<PlayQueueItem> streams1 = Collections.nCopies(5, item1);
            final List<PlayQueueItem> streams2 = Collections.nCopies(6, item2);
            final PlayQueue queue1 = makePlayQueue(0, streams1);
            final PlayQueue queue2 = makePlayQueue(0, streams2);
            assertFalse(queue1.equalStreams(queue2));
        }
    }
}
