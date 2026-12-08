/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Composable
fun LiquidGlassBackground(
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val darkSurface = colors.surface.luminance() < 0.5f
    val sheen = Color.White.copy(alpha = if (darkSurface) 0.24f else 0.62f)
    val tint = colors.surfaceContainerHigh.copy(alpha = if (darkSurface) 0.32f else 0.72f)
    val edge = Color.White.copy(alpha = if (darkSurface) 0.4f else 0.82f)

    Box(
        modifier =
            modifier
                .shadow(
                    elevation = 8.dp,
                    shape = shape,
                    clip = false,
                )
                .background(
                    brush =
                        Brush.verticalGradient(
                            colorStops =
                                arrayOf(
                                    0f to sheen,
                                    0.16f to Color.White.copy(alpha = if (darkSurface) 0.11f else 0.3f),
                                    0.58f to tint,
                                    1f to
                                        colors.surfaceContainerHighest.copy(
                                            alpha = if (darkSurface) 0.44f else 0.78f,
                                        ),
                                ),
                        ),
                    shape = shape,
                )
                .border(
                    width = 0.8.dp,
                    brush =
                        Brush.linearGradient(
                            colors = listOf(edge, edge.copy(alpha = 0.1f), edge.copy(alpha = 0.3f)),
                        ),
                    shape = shape,
                ),
    )
}
