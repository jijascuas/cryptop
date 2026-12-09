package com.jijascuas.cryptop.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jijascuas.cryptop.data.model.DominanceSlice
import com.jijascuas.cryptop.data.model.Kline
import com.jijascuas.cryptop.data.model.LiquidationHistoryPoint
import com.jijascuas.cryptop.data.model.WhalePoint
import com.jijascuas.cryptop.ui.theme.LocalCrypTopColors
import kotlin.math.max

/**
 * Interactive-style Candlestick Chart with optional Best Buy Zone band overlay.
 */
@Composable
fun CandlestickChartCanvas(
    klines: List<Kline>,
    buyZoneLow: Double? = null,
    buyZoneHigh: Double? = null,
    isSellZone: Boolean = false,
    height: Dp = 210.dp,
    modifier: Modifier = Modifier
) {
    val ext = LocalCrypTopColors.current
    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        if (klines.size < 2) return@Canvas
        val minLow = klines.minOf { it.low }
        val maxHigh = klines.maxOf { it.high }
        val range = max(maxHigh - minLow, 0.0001)

        // Subtle horizontal grid lines
        for (i in 0..3) {
            val y = size.height * (i / 3f)
            drawLine(
                color = ext.chartGrid,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
        }

        fun yForPrice(price: Double): Float {
            val norm = ((price - minLow) / range).toFloat().coerceIn(0f, 1f)
            return size.height * (1f - norm)
        }

        // Optional Best Buy / Sell Zone shaded band
        if (buyZoneLow != null && buyZoneHigh != null) {
            val zoneColor = if (isSellZone) ext.bear else ext.bull
            val yTop = yForPrice(buyZoneHigh)
            val yBottom = yForPrice(buyZoneLow)
            drawRect(
                color = zoneColor.copy(alpha = 0.16f),
                topLeft = Offset(0f, yTop),
                size = Size(size.width, max(yBottom - yTop, 6f))
            )
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            drawLine(zoneColor, Offset(0f, yTop), Offset(size.width, yTop), strokeWidth = 2f, pathEffect = dash)
            drawLine(zoneColor, Offset(0f, yBottom), Offset(size.width, yBottom), strokeWidth = 2f, pathEffect = dash)
        }

        val stepX = size.width / klines.size.toFloat()
        val candleWidth = (stepX * 0.64f).coerceIn(2f, 16f)

        klines.forEachIndexed { idx, k ->
            val cx = idx * stepX + stepX / 2f
            val isBull = k.close >= k.open
            val color = if (isBull) ext.bull else ext.bear
            val yHigh = yForPrice(k.high)
            val yLow = yForPrice(k.low)
            val yOpen = yForPrice(k.open)
            val yClose = yForPrice(k.close)

            drawLine(color = color, start = Offset(cx, yHigh), end = Offset(cx, yLow), strokeWidth = 2f)
            val top = minOf(yOpen, yClose)
            val bodyH = max(kotlin.math.abs(yClose - yOpen), 2.5f)
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - candleWidth / 2f, top),
                size = Size(candleWidth, bodyH),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}

/**
 * Donut Chart for Crypto Market Dominance (BTC, ETH, USDT, SOL, BNB, Otros).
 */
@Composable
fun DominanceDonutChart(
    slices: List<DominanceSlice>,
    sizeDp: Dp = 170.dp,
    modifier: Modifier = Modifier
) {
    val bgRing = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier = modifier.height(sizeDp).fillMaxWidth()) {
        val diameter = minOf(size.width, size.height) * 0.88f
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val strokeWidth = diameter * 0.19f
        val arcSize = Size(diameter, diameter)

        drawArc(
            color = bgRing,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth)
        )

        var startAngle = -90f
        slices.forEach { slice ->
            val sweep = (slice.percentage.toFloat() / 100f) * 360f
            if (sweep > 0.5f) {
                drawArc(
                    color = Color(slice.colorHex),
                    startAngle = startAngle,
                    sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
            }
            startAngle += sweep
        }
    }
}

/**
 * CoinGlass-style Liquidation History Chart:
 * Green bars upward (Long Liquidations), Red bars downward (Short Liquidations), overlaid with BTC Price Line.
 */
@Composable
fun LiquidationHistoryChart(
    points: List<LiquidationHistoryPoint>,
    height: Dp = 200.dp,
    modifier: Modifier = Modifier
) {
    val ext = LocalCrypTopColors.current
    val lineColor = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        if (points.size < 2) return@Canvas
        val midY = size.height * 0.56f
        val maxBar = max(points.maxOf { max(it.longsUsd, it.shortsUsd) }, 1.0)
        val stepX = size.width / points.size.toFloat()
        val barW = (stepX * 0.58f).coerceIn(2f, 12f)

        // Baseline
        drawLine(ext.chartGrid, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1.5f)

        // Bars
        points.forEachIndexed { i, pt ->
            val x = i * stepX + (stepX - barW) / 2f
            val longH = ((pt.longsUsd / maxBar) * (midY * 0.85f)).toFloat()
            val shortH = ((pt.shortsUsd / maxBar) * ((size.height - midY) * 0.85f)).toFloat()
            drawRoundRect(
                color = ext.bull.copy(alpha = 0.85f),
                topLeft = Offset(x, midY - longH),
                size = Size(barW, longH),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = ext.bear.copy(alpha = 0.85f),
                topLeft = Offset(x, midY),
                size = Size(barW, shortH),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }

        // Price line overlay
        val minP = points.minOf { it.price }
        val maxP = points.maxOf { it.price }
        val rangeP = max(maxP - minP, 1.0)
        val path = Path()
        points.forEachIndexed { i, pt ->
            val x = i * stepX + stepX / 2f
            val y = size.height * 0.10f + (1f - ((pt.price - minP) / rangeP).toFloat()) * (size.height * 0.78f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = lineColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
    }
}

/**
 * CoinGlass-style Open Interest Area/Bar Chart + Price Overlay.
 */
@Composable
fun OpenInterestChart(
    oiValues: List<Double>,
    prices: List<Double>,
    height: Dp = 190.dp,
    modifier: Modifier = Modifier
) {
    val ext = LocalCrypTopColors.current
    val priceLineColor = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        if (oiValues.size < 2) return@Canvas
        val maxOi = max(oiValues.maxOrNull() ?: 1.0, 1.0)
        val minOi = (oiValues.minOrNull() ?: 0.0) * 0.85
        val oiRange = max(maxOi - minOi, 1.0)
        val stepX = size.width / oiValues.size.toFloat()

        // Grid
        for (i in 0..3) {
            val y = size.height * (i / 3f)
            drawLine(ext.chartGrid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }

        // Area bars
        oiValues.forEachIndexed { idx, v ->
            val x = idx * stepX
            val h = (((v - minOi) / oiRange).toFloat().coerceIn(0.05f, 1f)) * (size.height * 0.9f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(ext.bull.copy(alpha = 0.78f), ext.bull.copy(alpha = 0.25f)),
                    startY = size.height - h,
                    endY = size.height
                ),
                topLeft = Offset(x, size.height - h),
                size = Size((stepX - 1f).coerceAtLeast(2f), h)
            )
        }

        // Price line
        if (prices.size >= 2) {
            val minP = prices.minOrNull() ?: 0.0
            val maxP = prices.maxOrNull() ?: 1.0
            val rangeP = max(maxP - minP, 1.0)
            val pStep = size.width / (prices.size - 1).toFloat()
            val path = Path()
            prices.forEachIndexed { idx, p ->
                val x = idx * pStep
                val y = size.height * 0.08f + (1f - ((p - minP) / rangeP).toFloat()) * (size.height * 0.78f)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = priceLineColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
        }
    }
}

/**
 * CoinGlass-style Whales vs Retail Dual Chart (Ratio trend + Price line).
 */
@Composable
fun WhalesVsRetailChart(
    points: List<WhalePoint>,
    showCombined: Boolean = true,
    height: Dp = 200.dp,
    modifier: Modifier = Modifier
) {
    val ext = LocalCrypTopColors.current
    val priceColor = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        if (points.size < 2) return@Canvas
        val stepX = size.width / (points.size - 1).toFloat()

        val minR = minOf(points.minOf { it.whaleAccountRatio }, points.minOf { it.allAccountRatio }, 0.8)
        val maxR = maxOf(points.maxOf { it.whaleAccountRatio }, points.maxOf { it.allAccountRatio }, 1.5)
        val rangeR = max(maxR - minR, 0.2)

        // Equilibrium 1.0 dashed line
        if (1.0 in minR..maxR) {
            val eqY = size.height * (1f - ((1.0 - minR) / rangeR).toFloat())
            drawLine(
                color = ext.mutedText.copy(alpha = 0.5f),
                start = Offset(0f, eqY),
                end = Offset(size.width, eqY),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
        }

        val whalePath = Path()
        val retailPath = Path()
        points.forEachIndexed { i, pt ->
            val x = i * stepX
            val yW = size.height * 0.1f + (1f - ((pt.whaleAccountRatio - minR) / rangeR).toFloat()) * (size.height * 0.8f)
            val yR = size.height * 0.1f + (1f - ((pt.allAccountRatio - minR) / rangeR).toFloat()) * (size.height * 0.8f)
            if (i == 0) {
                whalePath.moveTo(x, yW)
                retailPath.moveTo(x, yR)
            } else {
                whalePath.lineTo(x, yW)
                retailPath.lineTo(x, yR)
            }
        }
        drawPath(retailPath, color = ext.mutedText.copy(alpha = 0.7f), style = Stroke(width = 2.5f))
        drawPath(whalePath, color = ext.whaleTeal, style = Stroke(width = 3.5f, cap = StrokeCap.Round))

        if (showCombined) {
            val minP = points.minOf { it.price }
            val maxP = points.maxOf { it.price }
            val rangeP = max(maxP - minP, 1.0)
            val pricePath = Path()
            points.forEachIndexed { i, pt ->
                val x = i * stepX
                val yP = size.height * 0.08f + (1f - ((pt.price - minP) / rangeP).toFloat()) * (size.height * 0.82f)
                if (i == 0) pricePath.moveTo(x, yP) else pricePath.lineTo(x, yP)
            }
            drawPath(pricePath, color = priceColor.copy(alpha = 0.88f), style = Stroke(width = 2.8f, cap = StrokeCap.Round))
        }
    }
}
