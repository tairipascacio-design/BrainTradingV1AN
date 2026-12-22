package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.network.MarketCandle
import com.example.ui.LossPoint
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.FoundryAmber
import com.example.ui.theme.MonoFont
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.SignalClose
import com.example.ui.theme.SignalHold
import com.example.ui.theme.SignalLong
import com.example.ui.theme.SignalReduce
import com.example.ui.theme.SignalShort
import com.example.ui.theme.SurfaceDeck
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VectorBlue
import kotlin.math.max
import kotlin.math.min

@Composable
fun FoundryPanel(
    modifier: Modifier = Modifier,
    containerColor: Color = SurfaceDeck,
    borderColor: Color = BorderHairline,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun SectionHeader(
    code: String,
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "MODULE $code",
                style = MaterialTheme.typography.labelSmall,
                color = NeuralCyan
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    accent: Color = TextPrimary,
    subtext: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = MonoFont,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtext != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

fun actionColor(action: String): Color = when (action.uppercase()) {
    "LONG" -> SignalLong
    "SHORT" -> SignalShort
    "REDUCE" -> SignalReduce
    "CLOSE" -> SignalClose
    else -> SignalHold
}

@Composable
fun ActionBadge(action: String, modifier: Modifier = Modifier) {
    StatusPill(label = action.uppercase(), color = actionColor(action), modifier = modifier)
}

@Composable
fun EmptyFoundryState(
    icon: ImageVector,
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

/**
 * Real-time Canvas Loss Curve showing genuine Train Loss (Cyan) and Validation Loss (Amber).
 */
@Composable
fun LossCurveChart(
    points: List<LossPoint>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("TRAIN LOSS", style = MaterialTheme.typography.labelSmall, color = NeuralCyan)
            Text("VAL LOSS", style = MaterialTheme.typography.labelSmall, color = FoundryAmber)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SurfaceElevated)
        ) {
            val w = size.width
            val h = size.height
            val pad = 16f

            // Subtle grid lines
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            for (i in 1..3) {
                val y = pad + (h - 2 * pad) * (i / 4f)
                drawLine(BorderHairline, Offset(pad, y), Offset(w - pad, y), 1f, pathEffect = dash)
            }

            if (points.size < 2) return@Canvas
            val minLoss = points.minOf { min(it.trainLoss, it.valLoss) } * 0.92f
            val maxLoss = max(minLoss + 0.1f, points.maxOf { max(it.trainLoss, it.valLoss) } * 1.05f)
            val range = (maxLoss - minLoss).coerceAtLeast(0.01f)

            val trainPath = Path()
            val valPath = Path()
            points.forEachIndexed { idx, p ->
                val x = pad + (w - 2 * pad) * (idx.toFloat() / (points.size - 1))
                val yTr = pad + (h - 2 * pad) * (1f - (p.trainLoss - minLoss) / range)
                val yVa = pad + (h - 2 * pad) * (1f - (p.valLoss - minLoss) / range)
                if (idx == 0) {
                    trainPath.moveTo(x, yTr)
                    valPath.moveTo(x, yVa)
                } else {
                    trainPath.lineTo(x, yTr)
                    valPath.lineTo(x, yVa)
                }
            }
            drawPath(valPath, color = FoundryAmber, style = Stroke(width = 3f, cap = StrokeCap.Round))
            drawPath(trainPath, color = NeuralCyan, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        }
    }
}

/**
 * Live OHLC Candlestick chart rendered from real public exchange klines.
 */
@Composable
fun SparklineCandlesChart(
    candles: List<MarketCandle>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceElevated)
    ) {
        if (candles.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val pad = 16f
        val view = candles.takeLast(48)
        val minP = view.minOf { it.low }
        val maxP = view.maxOf { it.high }
        val span = (maxP - minP).coerceAtLeast(1e-6)
        val step = (w - 2 * pad) / view.size.coerceAtLeast(1)
        val bodyW = (step * 0.58f).coerceAtLeast(2.5f)

        val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
        for (i in 1..3) {
            val y = pad + (h - 2 * pad) * (i / 4f)
            drawLine(BorderHairline, Offset(pad, y), Offset(w - pad, y), 1f, pathEffect = dash)
        }

        view.forEachIndexed { idx, c ->
            val cx = pad + idx * step + step / 2f
            val yHigh = pad + (h - 2 * pad) * (1f - ((c.high - minP) / span).toFloat())
            val yLow = pad + (h - 2 * pad) * (1f - ((c.low - minP) / span).toFloat())
            val yOpen = pad + (h - 2 * pad) * (1f - ((c.open - minP) / span).toFloat())
            val yClose = pad + (h - 2 * pad) * (1f - ((c.close - minP) / span).toFloat())
            val bullish = c.close >= c.open
            val col = if (bullish) SignalLong else SignalShort

            drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 1.6f)
            val top = min(yOpen, yClose)
            val barH = kotlin.math.abs(yClose - yOpen).coerceAtLeast(2f)
            drawRect(col, topLeft = Offset(cx - bodyW / 2f, top), size = Size(bodyW, barH))
        }
    }
}

/**
 * Real Causal Self-Attention Heatmap matrix from Transformer Head 0.
 */
@Composable
fun AttentionHeatmap(
    matrix: List<List<Float>>,
    modifier: Modifier = Modifier
) {
    val sizeN = matrix.size.coerceAtMost(12)
    if (sizeN == 0) return
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceElevated)
    ) {
        val pad = 12f
        val cellW = (size.width - 2 * pad) / sizeN
        val cellH = (size.height - 2 * pad) / sizeN
        for (r in 0 until sizeN) {
            val row = matrix[r]
            for (c in 0 until sizeN) {
                val v = row.getOrNull(c) ?: 0f
                val alpha = if (c <= r) v.coerceIn(0.06f, 1f) else 0.02f
                val color = if (c <= r) NeuralCyan.copy(alpha = alpha) else Color(0xFF101620)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(pad + c * cellW + 1f, pad + r * cellH + 1f),
                    size = Size((cellW - 2f).coerceAtLeast(1f), (cellH - 2f).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }
    }
}

/**
 * Architectural Canvas diagram showing the verified bidirectional circular learning loop:
 * CORE ↔ FOUNDRY ↔ SHADOW ↔ BOTS
 */
@Composable
fun CircularLoopDiagram(
    coreOnline: Boolean,
    hasApprovedModel: Boolean,
    gatewayRunning: Boolean,
    shadowCount: Int,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
    ) {
        val yMid = size.height / 2f
        val xs = listOf(size.width * 0.13f, size.width * 0.38f, size.width * 0.63f, size.width * 0.87f)
        val colors = listOf(
            if (coreOnline) SignalLong else FoundryAmber,
            if (hasApprovedModel) NeuralCyan else VectorBlue,
            if (shadowCount > 0) NeuralCyan else TextMuted,
            if (gatewayRunning) SignalLong else TextMuted
        )

        // Forward & feedback lines
        for (i in 0 until 3) {
            drawLine(
                color = BorderHairline,
                start = Offset(xs[i] + 22f, yMid - 8f),
                end = Offset(xs[i + 1] - 22f, yMid - 8f),
                strokeWidth = 3f
            )
            drawLine(
                color = NeuralCyan.copy(alpha = 0.55f),
                start = Offset(xs[i + 1] - 22f, yMid + 8f),
                end = Offset(xs[i] + 22f, yMid + 8f),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )
        }

        // Nodes
        xs.forEachIndexed { idx, x ->
            drawCircle(color = colors[idx].copy(alpha = 0.18f), radius = 28f, center = Offset(x, yMid))
            drawCircle(color = colors[idx], radius = 28f, center = Offset(x, yMid), style = Stroke(2.5f))
            drawCircle(color = colors[idx], radius = 6f, center = Offset(x, yMid))
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        Text("CORE", style = MaterialTheme.typography.labelSmall, color = if (coreOnline) SignalLong else FoundryAmber)
        Text("FOUNDRY", style = MaterialTheme.typography.labelSmall, color = NeuralCyan)
        Text("SHADOW", style = MaterialTheme.typography.labelSmall, color = if (shadowCount > 0) NeuralCyan else TextMuted)
        Text("BOTS API", style = MaterialTheme.typography.labelSmall, color = if (gatewayRunning) SignalLong else TextMuted)
    }
}
