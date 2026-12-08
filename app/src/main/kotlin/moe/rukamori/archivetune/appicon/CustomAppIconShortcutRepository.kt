/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.appicon

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.MainActivity
import moe.rukamori.archivetune.R
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import kotlin.math.roundToInt

@Singleton
class CustomAppIconShortcutRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        suspend fun createShortcut(imageUri: Uri) {
            val bitmap = withContext(Dispatchers.IO) { loadShortcutBitmap(imageUri) }
            val shortcut =
                ShortcutInfoCompat.Builder(
                    context,
                    "fitune-custom-${Integer.toHexString(imageUri.toString().hashCode())}",
                )
                    .setShortLabel(context.getString(R.string.app_name))
                    .setLongLabel(context.getString(R.string.app_icon_custom_shortcut_title))
                    .setIcon(IconCompat.createWithAdaptiveBitmap(bitmap))
                    .setIntent(
                        Intent(context, MainActivity::class.java).apply {
                            action = Intent.ACTION_MAIN
                            addCategory(Intent.CATEGORY_LAUNCHER)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                    ).build()

            val requested =
                withContext(Dispatchers.Main.immediate) {
                    ShortcutManagerCompat.isRequestPinShortcutSupported(context) &&
                        ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
                }
            check(requested) { "The launcher did not accept the custom shortcut request." }
        }

        private fun loadShortcutBitmap(uri: Uri): Bitmap {
            val sourceBitmap =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    decodeWithImageDecoder(uri)
                } else {
                    decodeWithBitmapFactory(uri)
                }
            return try {
                val output = Bitmap.createBitmap(ShortcutIconSize, ShortcutIconSize, Bitmap.Config.ARGB_8888)
                val scale = min(ShortcutIconSize.toFloat() / sourceBitmap.width, ShortcutIconSize.toFloat() / sourceBitmap.height)
                val width = sourceBitmap.width * scale
                val height = sourceBitmap.height * scale
                val bounds =
                    RectF(
                        (ShortcutIconSize - width) / 2f,
                        (ShortcutIconSize - height) / 2f,
                        (ShortcutIconSize + width) / 2f,
                        (ShortcutIconSize + height) / 2f,
                    )
                Canvas(output).drawBitmap(
                    sourceBitmap,
                    null,
                    bounds,
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                )
                output
            } finally {
                sourceBitmap.recycle()
            }
        }

        private fun decodeWithImageDecoder(uri: Uri): Bitmap =
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = min(1f, ShortcutIconSize.toFloat() / maxOf(info.size.width, info.size.height))
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
            }

        private fun decodeWithBitmapFactory(uri: Uri): Bitmap {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: throw IOException("Unable to open the selected image.")
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw IOException("The selected file is not a supported image.")
            }

            var sampleSize = 1
            while (
                maxOf(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > ShortcutIconSize &&
                sampleSize <= Int.MAX_VALUE / 2
            ) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            return context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            } ?: throw IOException("Unable to decode the selected image.")
        }

        private companion object {
            const val ShortcutIconSize = 512
        }
    }
