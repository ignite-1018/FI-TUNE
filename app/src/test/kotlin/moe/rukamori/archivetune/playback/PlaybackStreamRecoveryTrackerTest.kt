/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackStreamRecoveryTrackerTest {
    @Test
    fun anonymousFallback_isScopedToMediaAndAuthSession() {
        val tracker = PlaybackStreamRecoveryTracker()
        tracker.registerAnonymousFallback("media-1", "account-1", "MWEB")

        assertTrue(tracker.shouldUseAnonymousFallback("media-1", "account-1"))
        assertFalse(tracker.shouldUseAnonymousFallback("media-2", "account-1"))
        assertFalse(tracker.shouldUseAnonymousFallback("media-1", "account-2"))
    }

    @Test
    fun anonymousFallback_isClearedWhenTrackChanges() {
        val tracker = PlaybackStreamRecoveryTracker()
        tracker.registerAnonymousFallback("media-1", "account-1", "MWEB")

        tracker.onMediaItemChanged("media-2")

        assertFalse(tracker.shouldUseAnonymousFallback("media-1", "account-1"))
    }

    @Test
    fun anonymousFallback_survivesPlaybackRecoveryForCurrentTrack() {
        val tracker = PlaybackStreamRecoveryTracker()
        tracker.registerAnonymousFallback("media-1", "account-1", "MWEB")

        tracker.onPlaybackRecovered("media-1")

        assertTrue(tracker.shouldUseAnonymousFallback("media-1", "account-1"))
    }

    @Test
    fun fallbackClient_isReturnedForMatchingSession() {
        val tracker = PlaybackStreamRecoveryTracker()
        tracker.registerAnonymousFallback("media-1", "account-1", "ANDROID_VR")

        assertEquals("ANDROID_VR", tracker.fallbackClient("media-1", "account-1"))
        assertNull(tracker.fallbackClient("media-2", "account-1"))
        assertNull(tracker.fallbackClient("media-1", "account-2"))
    }

    @Test
    fun nextPlaybackStreamClient_prefersKnownWorkingVisionOsFallback() {
        assertEquals("VISIONOS", nextPlaybackStreamClient("MWEB"))
        assertEquals("VISIONOS", nextPlaybackStreamClient("ANDROID_VR"))
        assertEquals("VISIONOS", nextPlaybackStreamClient("YTMUSIC"))
    }

    @Test
    fun nextPlaybackStreamClient_continuesWithSupportedFallbacks() {
        assertEquals("WEB", nextPlaybackStreamClient("VISIONOS"))
        assertEquals("IOS", nextPlaybackStreamClient("WEB"))
    }

    @Test
    fun retryAttempt_isLimitedToOneUntilPlaybackRecovers() {
        val tracker = PlaybackStreamRecoveryTracker()

        assertTrue(tracker.registerRetryAttempt("media-1"))
        assertFalse(tracker.registerRetryAttempt("media-1"))
        tracker.onPlaybackRecovered("media-1")
        assertTrue(tracker.registerRetryAttempt("media-1"))
        assertTrue(tracker.registerRetryAttempt("media-2"))
    }

    @Test
    fun streamRetryAttempts_areBoundedPerTrack() {
        val tracker = PlaybackStreamRecoveryTracker()

        assertTrue(tracker.registerStreamRetryAttempt("media-1"))
        assertTrue(tracker.registerStreamRetryAttempt("media-1"))
        assertFalse(tracker.registerStreamRetryAttempt("media-1"))
        tracker.onMediaItemChanged("media-2")
        assertTrue(tracker.registerStreamRetryAttempt("media-2"))
    }

    @Test
    fun manualRetry_resetsRecoveryBudgetsForCurrentTrack() {
        val tracker = PlaybackStreamRecoveryTracker()

        assertTrue(tracker.registerRetryAttempt("media-1"))
        assertTrue(tracker.registerStreamRetryAttempt("media-1"))
        assertTrue(tracker.registerStreamRetryAttempt("media-1"))
        assertFalse(tracker.registerStreamRetryAttempt("media-1"))

        tracker.resetForManualRetry("media-1")

        assertTrue(tracker.registerRetryAttempt("media-1"))
        assertTrue(tracker.registerStreamRetryAttempt("media-1"))
    }
}
