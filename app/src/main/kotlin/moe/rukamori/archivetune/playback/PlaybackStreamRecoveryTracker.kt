/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback

internal fun nextPlaybackStreamClient(failedClient: String): String =
    when (failedClient.uppercase(java.util.Locale.US)) {
        "WEB_CREATOR" -> "MWEB"
        "MWEB", "ANDROID_VR", "YTMUSIC", "WEB_REMIX" -> "VISIONOS"
        "VISIONOS" -> "WEB"
        "WEB" -> "IOS"
        else -> "ANDROID_VR"
    }

internal class PlaybackStreamRecoveryTracker {
    private var attemptedMediaId: String? = null
    private var streamRetryMediaId: String? = null
    private var streamRetryAttempts = 0
    private var anonymousFallback: AnonymousFallback? = null

    @Synchronized
    fun registerRetryAttempt(mediaId: String): Boolean {
        if (attemptedMediaId == mediaId) return false
        attemptedMediaId = mediaId
        return true
    }

    @Synchronized
    fun registerStreamRetryAttempt(mediaId: String): Boolean {
        if (streamRetryMediaId != mediaId) {
            streamRetryMediaId = mediaId
            streamRetryAttempts = 0
        }
        if (streamRetryAttempts >= MAX_STREAM_RETRY_ATTEMPTS) return false
        streamRetryAttempts += 1
        return true
    }

    @Synchronized
    fun resetForManualRetry(mediaId: String) {
        if (attemptedMediaId == mediaId) {
            attemptedMediaId = null
        }
        streamRetryMediaId = mediaId
        streamRetryAttempts = 0
    }

    @Synchronized
    fun registerAnonymousFallback(
        mediaId: String,
        authFingerprint: String,
        clientName: String,
    ) {
        anonymousFallback = AnonymousFallback(mediaId, authFingerprint, clientName)
    }

    @Synchronized
    fun shouldUseAnonymousFallback(
        mediaId: String,
        authFingerprint: String,
    ): Boolean = anonymousFallback?.matches(mediaId, authFingerprint) == true

    @Synchronized
    fun fallbackClient(
        mediaId: String,
        authFingerprint: String,
    ): String? =
        anonymousFallback
            ?.takeIf { fallback -> fallback.matches(mediaId, authFingerprint) }
            ?.clientName

    @Synchronized
    fun onPlaybackRecovered(mediaId: String?) {
        if (mediaId != null && attemptedMediaId == mediaId) {
            attemptedMediaId = null
        }
    }

    @Synchronized
    fun onMediaItemChanged(currentMediaId: String?) {
        if (attemptedMediaId != currentMediaId) {
            attemptedMediaId = null
        }
        if (streamRetryMediaId != currentMediaId) {
            streamRetryMediaId = null
            streamRetryAttempts = 0
        }
        if (anonymousFallback?.mediaId != currentMediaId) {
            anonymousFallback = null
        }
    }

    private data class AnonymousFallback(
        val mediaId: String,
        val authFingerprint: String,
        val clientName: String,
    ) {
        fun matches(
            mediaId: String,
            authFingerprint: String,
        ): Boolean = this.mediaId == mediaId && this.authFingerprint == authFingerprint
    }

    private companion object {
        const val MAX_STREAM_RETRY_ATTEMPTS = 2
    }
}
