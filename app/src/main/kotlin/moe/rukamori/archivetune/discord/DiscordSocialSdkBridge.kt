/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.discord

import android.app.Activity
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.BuildConfig

internal object DiscordSocialSdkBridge {
    private const val TAG = "FITuneDiscord"

    @Volatile private var initialized = false
    @Volatile private var engineActivityReady = false

    @Synchronized
    fun setEngineActivity(activity: Activity): Boolean {
        if (!BuildConfig.DISCORD_SOCIAL_SDK_AVAILABLE) return false

        return try {
            System.loadLibrary("fitune_discord")
            Class
                .forName("com.discord.socialsdk.DiscordSocialSdkInit")
                .getMethod("setEngineActivity", Activity::class.java)
                .invoke(null, activity)
            engineActivityReady = true
            true
        } catch (error: ReflectiveOperationException) {
            Log.e(TAG, "Failed to provide the Activity to Discord Social SDK", error)
            false
        } catch (error: LinkageError) {
            Log.e(TAG, "Failed to load Discord Social SDK", error)
            false
        }
    }

    suspend fun updatePresence(
        name: String?,
        activityType: Int,
        details: String?,
        state: String?,
        startTimeMs: Long?,
        endTimeMs: Long?,
        largeImage: String?,
        largeText: String?,
        largeUrl: String?,
        smallImage: String?,
        smallText: String?,
        smallUrl: String?,
        button1Label: String?,
        button1Url: String?,
        button2Label: String?,
        button2Url: String?,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!ensureInitialized()) {
                return@withContext Result.failure(
                    IllegalStateException("Discord Social SDK is not initialized for this application."),
                )
            }

            runCatching {
                check(
                    nativeUpdatePresence(
                        name = name,
                        activityType = activityType,
                        details = details,
                        state = state,
                        startTimeMs = startTimeMs ?: 0L,
                        endTimeMs = endTimeMs ?: 0L,
                        largeImage = largeImage,
                        largeText = largeText,
                        largeUrl = largeUrl,
                        smallImage = smallImage,
                        smallText = smallText,
                        smallUrl = smallUrl,
                        button1Label = button1Label,
                        button1Url = button1Url,
                        button2Label = button2Label,
                        button2Url = button2Url,
                    ),
                ) { "Discord Social SDK rejected the Rich Presence update." }
            }
        }

    suspend fun clearPresence(): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!initialized) return@withContext Result.success(Unit)
            runCatching {
                check(nativeClearPresence()) { "Discord Social SDK could not clear Rich Presence." }
            }
        }

    val isStarted: Boolean
        get() = initialized

    @Synchronized
    private fun ensureInitialized(): Boolean {
        if (!BuildConfig.DISCORD_SOCIAL_SDK_AVAILABLE || !engineActivityReady) return false
        if (initialized) return true

        return try {
            System.loadLibrary("fitune_discord")
            initialized = nativeInitialize(BuildConfig.DISCORD_APPLICATION_ID_LONG)
            initialized
        } catch (error: LinkageError) {
            Log.e(TAG, "Failed to initialize Discord Social SDK", error)
            false
        }
    }

    private external fun nativeInitialize(applicationId: Long): Boolean

    private external fun nativeUpdatePresence(
        name: String?,
        activityType: Int,
        details: String?,
        state: String?,
        startTimeMs: Long,
        endTimeMs: Long,
        largeImage: String?,
        largeText: String?,
        largeUrl: String?,
        smallImage: String?,
        smallText: String?,
        smallUrl: String?,
        button1Label: String?,
        button1Url: String?,
        button2Label: String?,
        button2Url: String?,
    ): Boolean

    private external fun nativeClearPresence(): Boolean
}
