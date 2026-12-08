/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback

import androidx.media3.common.C
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

internal class StreamLoadErrorHandlingPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long =
        if (loadErrorInfo.exception.isGoogleVideoForbiddenResponse()) {
            C.TIME_UNSET
        } else {
            super.getRetryDelayMsFor(loadErrorInfo)
        }

    private fun Throwable.isGoogleVideoForbiddenResponse(): Boolean {
        var failure: Throwable? = this
        while (failure != null) {
            val response = failure as? HttpDataSource.InvalidResponseCodeException
            val host = response?.dataSpec?.uri?.host
            if (
                response?.responseCode == 403 &&
                (host == "googlevideo.com" || host?.endsWith(".googlevideo.com") == true)
            ) {
                return true
            }
            failure = failure.cause
        }
        return false
    }
}
