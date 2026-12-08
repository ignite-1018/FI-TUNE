/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.queues

import androidx.media3.common.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.extensions.toMediaItem
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.models.SongItem
import moe.rukamori.archivetune.innertube.models.WatchEndpoint
import moe.rukamori.archivetune.models.MediaMetadata
import moe.rukamori.archivetune.innertube.pages.QueueChip
import moe.rukamori.archivetune.innertube.pages.NextResult
import moe.rukamori.archivetune.playback.withQueueEntry
import timber.log.Timber

class YouTubeQueue(
    internal var endpoint: WatchEndpoint,
    override val preloadItem: MediaMetadata? = null,
    internal val followAutomixPreview: Boolean = false,
    private val expandToFullQueueWhenAutoLoadMoreDisabled: Boolean = false,
    initialContinuation: String? = null,
) : Queue {
    internal var continuation: String? = initialContinuation
        private set
    override val isRadio: Boolean = followAutomixPreview || endpoint.playlistId?.startsWith("RD") == true
    var chips: List<QueueChip> = emptyList()
        private set
    override val queueChips: List<QueueChip> get() = chips

    override suspend fun getInitialStatus(): Queue.Status {
        val result =
            withContext(IO) {
                YouTube.next(
                    endpoint = endpoint,
                    continuation = continuation,
                    followAutomixPreview = followAutomixPreview,
                )
            }
        val nextResult =
            result.getOrElse { error ->
                if (error is CancellationException || preloadItem == null) throw error

                Timber.tag("YouTubeQueue").w(
                    error,
                    "Failed to load queue for %s; keeping the selected song in the queue",
                    endpoint.videoId,
                )
                val recommendations =
                    if (isRadio && preloadItem.title.isNotBlank()) {
                        val query = listOf(
                            preloadItem.title,
                            preloadItem.artists.joinToString(" ") { it.name },
                        ).filter(String::isNotBlank).joinToString(" ")
                        YouTube.search(
                            query = query,
                            filter = YouTube.SearchFilter.FILTER_SONG,
                            useAccountContext = true,
                        ).getOrElse { searchError ->
                            if (searchError is CancellationException) throw searchError
                            Timber.tag("YouTubeQueue").w(
                                searchError,
                                "Failed to search fallback recommendations for %s",
                                endpoint.videoId,
                            )
                            null
                        }?.items
                            ?.filterIsInstance<SongItem>()
                            ?.filter { song ->
                                song.id != preloadItem.id &&
                                    song.id.length == YOUTUBE_VIDEO_ID_LENGTH &&
                                    song.title.isNotBlank() &&
                                    song.artists.isNotEmpty()
                            }?.distinctBy(SongItem::id)
                            ?.take(20)
                            ?.map { it.toMediaItem().withQueueEntry(recommended = true) }
                            .orEmpty()
                    } else {
                        emptyList()
                    }
                return Queue.Status(
                    title = null,
                    items = listOf(preloadItem.toMediaItem().withQueueEntry(recommended = isRadio)) + recommendations,
                    mediaItemIndex = 0,
                )
            }
        endpoint = nextResult.endpoint
        continuation = nextResult.continuation
        chips = nextResult.queueChips
        return Queue.Status(
            title = nextResult.title,
            items = nextResult.items.map { it.toMediaItem().withQueueEntry(recommended = isRadio) },
            mediaItemIndex = nextResult.currentIndex ?: 0,
        )
    }

    override fun hasNextPage(): Boolean = continuation != null

    override fun shouldExpandToFullQueueWhenAutoLoadMoreDisabled(): Boolean = expandToFullQueueWhenAutoLoadMoreDisabled

    override suspend fun nextPage(): List<MediaItem> {
        val nextResult = fetchNextPage()
        acceptNextPage(nextResult)
        return nextResult.items.map { it.toMediaItem().withQueueEntry(recommended = isRadio) }
    }

    internal suspend fun fetchNextPage(): NextResult = withContext(IO) {
        YouTube.next(endpoint = endpoint, continuation = continuation, followAutomixPreview = followAutomixPreview).getOrThrow()
    }

    internal fun updateChips(values: List<QueueChip>) {
        chips = values
    }

    internal fun acceptNextPage(nextResult: NextResult) {
        endpoint = nextResult.endpoint
        continuation = nextResult.continuation
        if (nextResult.queueChips.isNotEmpty()) chips = nextResult.queueChips
    }

    companion object {
        private const val YOUTUBE_VIDEO_ID_LENGTH = 11

        fun shuffledPlaylist(
            playlistId: String,
            endpoint: WatchEndpoint,
        ): Queue {
            val normalizedId = playlistId.removePrefix("VL")
            return if (normalizedId.startsWith("RD")) {
                playlist(endpoint)
            } else {
                YouTubePlaylistShuffleQueue(normalizedId)
            }
        }

        fun playlist(
            endpoint: WatchEndpoint,
            preloadItem: MediaMetadata? = null,
        ) = YouTubeQueue(
            endpoint = endpoint,
            preloadItem = preloadItem,
            expandToFullQueueWhenAutoLoadMoreDisabled = true,
        )

        fun radio(song: MediaMetadata) =
            YouTubeQueue(
                endpoint = WatchEndpoint(videoId = song.id),
                preloadItem = song,
                followAutomixPreview = true,
            )
    }
}
