package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.RankTier
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RankEmblem(
    rank: RankTier,
    size: Dp = 44.dp,
    showLabel: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val shield = Path().apply {
                    moveTo(w * 0.5f, h * 0.05f)
                    lineTo(w * 0.92f, h * 0.24f)
                    lineTo(w * 0.84f, h * 0.72f)
                    lineTo(w * 0.5f, h * 0.95f)
                    lineTo(w * 0.16f, h * 0.72f)
                    lineTo(w * 0.08f, h * 0.24f)
                    close()
                }
                drawPath(shield, color = rank.primaryColor.copy(alpha = 0.28f))
                drawPath(shield, color = rank.primaryColor, style = Stroke(width = w * 0.08f))

                // Inner chevron / wings for higher tiers
                if (rank.index >= 8) {
                    val wing = Path().apply {
                        moveTo(w * 0.24f, h * 0.42f)
                        lineTo(w * 0.5f, h * 0.26f)
                        lineTo(w * 0.76f, h * 0.42f)
                    }
                    drawPath(wing, color = rank.accentColor, style = Stroke(width = w * 0.07f))
                }

                // Rank stars
                val count = rank.stars.coerceAtMost(4)
                val spacing = w * 0.16f
                val startX = w * 0.5f - (count - 1) * spacing * 0.5f
                for (i in 0 until count) {
                    val cx = startX + i * spacing
                    val cy = h * 0.62f
                    val r = w * 0.065f
                    drawCircle(color = rank.accentColor, radius = r, center = Offset(cx, cy))
                }

                // Crown / Legend flare
                if (rank.index >= 12) {
                    for (k in 0 until 6) {
                        val ang = (k * 60.0) * Math.PI / 180.0
                        val px = (w * 0.5f + cos(ang) * w * 0.28f).toFloat()
                        val py = (h * 0.46f + sin(ang) * h * 0.28f).toFloat()
                        drawCircle(color = Color.White.copy(alpha = 0.75f), radius = 1.6f, center = Offset(px, py))
                    }
                }
            }
        }
        if (showLabel) {
            Column {
                Text(
                    text = rank.nameRu,
                    style = MaterialTheme.typography.labelLarge,
                    color = rank.accentColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${rank.minMmr}+ MMR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
