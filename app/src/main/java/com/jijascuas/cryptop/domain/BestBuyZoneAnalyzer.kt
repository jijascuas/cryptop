package com.jijascuas.cryptop.domain

import com.jijascuas.cryptop.data.model.BestBuyZoneResult
import com.jijascuas.cryptop.data.model.Kline
import com.jijascuas.cryptop.data.model.OrderBookData
import com.jijascuas.cryptop.data.model.TimeframeSignal
import com.jijascuas.cryptop.util.Formatters
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Multi-Timeframe & Multi-Factor AI Best Buy Zone Engine.
 * Combines 15m, 1h, 4h, 1d, 1w technicals (RSI, EMA 9/21/50, MACD, Bollinger, ATR, Swing Supports, Fibonacci)
 * with live Order Book liquidity walls, Funding Rate, Open Interest and Whale L/S Ratio.
 */
object BestBuyZoneAnalyzer {

    fun calculateRsi(prices: List<Double>, period: Int = 14): Double {
        if (prices.size <= period) return 50.0
        var gains = 0.0
        var losses = 0.0
        for (i in 1..period) {
            val diff = prices[i] - prices[i - 1]
            if (diff > 0) gains += diff else losses -= diff
        }
        var avgGain = gains / period
        var avgLoss = losses / period
        for (i in (period + 1) until prices.size) {
            val diff = prices[i] - prices[i - 1]
            avgGain = (avgGain * (period - 1) + if (diff > 0) diff else 0.0) / period
            avgLoss = (avgLoss * (period - 1) + if (diff < 0) -diff else 0.0) / period
        }
        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    fun calculateEma(prices: List<Double>, period: Int): Double {
        if (prices.isEmpty()) return 0.0
        if (prices.size < period) return prices.average()
        val k = 2.0 / (period + 1.0)
        var ema = prices.take(period).average()
        for (i in period until prices.size) {
            ema = prices[i] * k + ema * (1.0 - k)
        }
        return ema
    }

    fun calculateAtr(klines: List<Kline>, period: Int = 14): Double {
        if (klines.size < 2) return 0.0
        val trs = mutableListOf<Double>()
        for (i in 1 until klines.size) {
            val h = klines[i].high
            val l = klines[i].low
            val pc = klines[i - 1].close
            trs.add(max(h - l, max(abs(h - pc), abs(l - pc))))
        }
        return trs.takeLast(period).average()
    }

    fun calculateBollingerLower(prices: List<Double>, period: Int = 20): Double {
        if (prices.size < period) return prices.lastOrNull() ?: 0.0
        val slice = prices.takeLast(period)
        val mean = slice.average()
        val variance = slice.map { (it - mean).pow(2) }.average()
        return mean - 2.0 * sqrt(variance)
    }

    fun calculateBollingerUpper(prices: List<Double>, period: Int = 20): Double {
        if (prices.size < period) return prices.lastOrNull() ?: 0.0
        val slice = prices.takeLast(period)
        val mean = slice.average()
        val variance = slice.map { (it - mean).pow(2) }.average()
        return mean + 2.0 * sqrt(variance)
    }

    fun analyzeSell(
        symbol: String,
        klinesByTimeframe: Map<String, List<Kline>>,
        orderBook: OrderBookData?,
        whaleLongShortRatio: Double,
        fundingRate: Double
    ): BestBuyZoneResult {
        val orderedTfs = listOf("15m", "1h", "4h", "1d", "1w")
        val tfSignals = mutableListOf<TimeframeSignal>()
        val confluences = mutableListOf<String>()
        val resistanceCandidates = mutableListOf<Double>()

        val fallbackPrice = klinesByTimeframe.values.firstOrNull()?.lastOrNull()?.close ?: 1.0
        var currentPrice = fallbackPrice
        var bearishScore = 50.0
        var weightedAtr = currentPrice * 0.025

        for (tf in orderedTfs) {
            val klines = klinesByTimeframe[tf].orEmpty()
            if (klines.size < 15) continue
            val closes = klines.map { it.close }
            currentPrice = closes.last()
            val rsi = calculateRsi(closes, 14)
            val ema9 = calculateEma(closes, 9)
            val ema21 = calculateEma(closes, 21)
            val ema50 = calculateEma(closes, min(50, closes.size))
            val bbUpper = calculateBollingerUpper(closes, 20)
            val recentLow = klines.takeLast(min(30, klines.size)).minOf { it.low }
            val recentHigh = klines.takeLast(min(30, klines.size)).maxOf { it.high }
            val fib618 = recentLow + (recentHigh - recentLow) * 0.618

            if (tf == "4h" || tf == "1d") {
                val atr = calculateAtr(klines, 14)
                if (atr > 0) weightedAtr = atr
            }

            listOf(bbUpper, ema50, recentHigh, fib618).forEach { level ->
                if (level in (currentPrice * 0.995)..(currentPrice * 1.20)) {
                    resistanceCandidates.add(level)
                }
            }

            var tfScore = 50
            if (rsi > 68) tfScore += 22
            else if (rsi > 55) tfScore += 10
            else if (rsi < 30) tfScore -= 18
            else if (rsi < 40) tfScore -= 6

            if (ema9 < ema21) tfScore += 10 else tfScore -= 8
            if (currentPrice < ema50) tfScore += 6 else tfScore -= 5
            if (currentPrice >= bbUpper * 0.985) tfScore += 12

            val clamped = tfScore.coerceIn(15, 95)
            val trend = when {
                clamped >= 60 -> "BAJISTA"
                clamped <= 42 -> "ALCISTA"
                else -> "NEUTRAL"
            }

            val weight = when (tf) {
                "1w" -> 1.4
                "1d" -> 1.5
                "4h" -> 1.3
                "1h" -> 1.0
                else -> 0.8
            }
            bearishScore += ((clamped - 50) * 0.22 * weight)

            tfSignals.add(
                TimeframeSignal(
                    timeframe = tf.uppercase(),
                    rsi = rsi,
                    trend = trend,
                    supportLevel = recentLow,
                    resistanceLevel = max(bbUpper, recentHigh * 0.99),
                    score = clamped
                )
            )
        }

        if (orderBook != null) {
            val sellPressure = 100f - orderBook.buyPressurePct
            if (sellPressure >= 55f) {
                bearishScore += 8.0
                confluences.add("Libro de órdenes con presión vendedora (${String.format("%.1f", sellPressure)}% Asks)")
            } else if (sellPressure <= 45f) {
                bearishScore -= 6.0
                confluences.add("Libro de órdenes con soporte comprador (${String.format("%.1f", orderBook.buyPressurePct)}% Bids)")
            }
            orderBook.largestAskWall?.let { wall ->
                if (wall.price in currentPrice..(currentPrice * 1.15)) {
                    resistanceCandidates.add(wall.price)
                    confluences.add("Muro institucional de venta en ${Formatters.formatPrice(wall.price)} (${Formatters.formatCompactUsd(wall.totalUsd)})")
                }
            }
        }

        if (whaleLongShortRatio <= 0.95) {
            bearishScore += 9.0
            confluences.add("Ballenas reduciendo largos / cobertura corta (Ratio ${String.format("%.2f", whaleLongShortRatio)})")
        } else if (whaleLongShortRatio >= 1.5) {
            bearishScore -= 6.0
            confluences.add("Ballenas aún en largo (${String.format("%.2f", whaleLongShortRatio)}) — vigilar ruptura")
        }

        if (fundingRate > 0.0004) {
            bearishScore += 7.0
            confluences.add("Funding elevado (${String.format("%.4f", fundingRate * 100)}%) — riesgo de liquidación de largos")
        }

        val sortedRes = resistanceCandidates.sorted()
        val idealSell = if (sortedRes.isNotEmpty()) {
            val idx = (sortedRes.size * 0.55).toInt().coerceIn(0, sortedRes.lastIndex)
            sortedRes[idx].coerceIn(currentPrice * 1.005, currentPrice * 1.12)
        } else {
            currentPrice + weightedAtr * 0.85
        }

        val zoneSpread = max(weightedAtr * 0.45, currentPrice * 0.008)
        val sellLow = (idealSell - zoneSpread * 0.65).coerceAtLeast(currentPrice * 0.998)
        val sellHigh = (idealSell + zoneSpread).coerceAtMost(currentPrice * 1.16)
        val stopLoss = (sellHigh + max(weightedAtr * 1.1, currentPrice * 0.018))
        val risk = max(stopLoss - idealSell, currentPrice * 0.01)
        val tp1 = (idealSell - risk * 2.0).coerceAtLeast(currentPrice * 0.5)
        val tp2 = (idealSell - risk * 3.5).coerceAtLeast(currentPrice * 0.35)
        val rr = (idealSell - tp1) / risk

        val bearishProb = bearishScore.toInt().coerceIn(18, 89)
        val distancePct = ((sellLow - currentPrice) / currentPrice) * 100.0

        val verdict = when {
            bearishProb >= 66 && distancePct <= 1.5 -> "VENTA FUERTE"
            bearishProb >= 55 -> "ZONA DE DISTRIBUCIÓN"
            bearishProb >= 44 -> "ESPERAR REBOTE"
            else -> "TENDENCIA ALCISTA"
        }

        val confidence = (52 + abs(bearishProb - 50) + tfSignals.size * 3).coerceIn(58, 94)

        val overboughtTfs = tfSignals.filter { it.rsi > 62 }.map { it.timeframe }
        if (overboughtTfs.isNotEmpty()) {
            confluences.add(0, "RSI en sobrecompra / resistencia en: ${overboughtTfs.joinToString(", ")}")
        }

        val summary = buildString {
            append("Tras analizar ${tfSignals.size} temporalidades (15m a 1W), muros de venta del libro, funding y ballenas para ${symbol.removeSuffix("USDT")}, ")
            append("la mejor zona de venta se sitúa entre ${Formatters.formatPrice(sellLow)} y ${Formatters.formatPrice(sellHigh)} ")
            append("(venta óptima en ${Formatters.formatPrice(idealSell)}). ")
            append("Stop Loss técnico sobre resistencia en ${Formatters.formatPrice(stopLoss)} con objetivo en ${Formatters.formatPrice(tp1)} (R/R 1:${String.format("%.1f", rr)}).")
        }

        return BestBuyZoneResult(
            symbol = symbol,
            isSellZone = true,
            currentPrice = currentPrice,
            optimalBuyLow = sellLow,
            optimalBuyHigh = sellHigh,
            idealEntry = idealSell,
            stopLoss = stopLoss,
            takeProfit1 = tp1,
            takeProfit2 = tp2,
            riskRewardRatio = rr,
            verdict = verdict,
            confidencePct = confidence,
            bullishProbability = bearishProb,
            distanceToZonePct = distancePct,
            timeframeSignals = tfSignals,
            confluences = confluences.take(6),
            summary = summary,
            analyzedAtMillis = System.currentTimeMillis()
        )
    }

    fun analyze(
        symbol: String,
        klinesByTimeframe: Map<String, List<Kline>>,
        orderBook: OrderBookData?,
        whaleLongShortRatio: Double,
        fundingRate: Double
    ): BestBuyZoneResult {
        val orderedTfs = listOf("15m", "1h", "4h", "1d", "1w")
        val tfSignals = mutableListOf<TimeframeSignal>()
        val confluences = mutableListOf<String>()
        val supportCandidates = mutableListOf<Double>()

        val fallbackPrice = klinesByTimeframe.values.firstOrNull()?.lastOrNull()?.close ?: 1.0
        var currentPrice = fallbackPrice
        var totalScore = 50.0
        var weightedAtr = currentPrice * 0.025

        for (tf in orderedTfs) {
            val klines = klinesByTimeframe[tf].orEmpty()
            if (klines.size < 15) continue
            val closes = klines.map { it.close }
            currentPrice = closes.last()
            val rsi = calculateRsi(closes, 14)
            val ema9 = calculateEma(closes, 9)
            val ema21 = calculateEma(closes, 21)
            val ema50 = calculateEma(closes, min(50, closes.size))
            val bbLower = calculateBollingerLower(closes, 20)
            val recentLow = klines.takeLast(min(30, klines.size)).minOf { it.low }
            val recentHigh = klines.takeLast(min(30, klines.size)).maxOf { it.high }
            val fib618 = recentHigh - (recentHigh - recentLow) * 0.618

            if (tf == "4h" || tf == "1d") {
                val atr = calculateAtr(klines, 14)
                if (atr > 0) weightedAtr = atr
            }

            // Collect support candidates below or near current price
            listOf(bbLower, ema50, recentLow, fib618).forEach { level ->
                if (level in (currentPrice * 0.80)..(currentPrice * 1.005)) {
                    supportCandidates.add(level)
                }
            }

            var tfScore = 50
            if (rsi < 32) tfScore += 22
            else if (rsi < 45) tfScore += 10
            else if (rsi > 70) tfScore -= 18
            else if (rsi > 60) tfScore -= 6

            if (ema9 > ema21) tfScore += 10 else tfScore -= 8
            if (currentPrice > ema50) tfScore += 6 else tfScore -= 5
            if (currentPrice <= bbLower * 1.015) tfScore += 12

            val clamped = tfScore.coerceIn(15, 95)
            val trend = when {
                clamped >= 60 -> "ALCISTA"
                clamped <= 42 -> "BAJISTA"
                else -> "NEUTRAL"
            }

            val weight = when (tf) {
                "1w" -> 1.4
                "1d" -> 1.5
                "4h" -> 1.3
                "1h" -> 1.0
                else -> 0.8
            }
            totalScore += ((clamped - 50) * 0.22 * weight)

            tfSignals.add(
                TimeframeSignal(
                    timeframe = tf.uppercase(),
                    rsi = rsi,
                    trend = trend,
                    supportLevel = min(bbLower, recentLow * 1.01),
                    resistanceLevel = recentHigh,
                    score = clamped
                )
            )
        }

        // Factor: Order Book Liquidity Wall
        if (orderBook != null) {
            if (orderBook.buyPressurePct >= 55f) {
                totalScore += 8.0
                confluences.add("Libro de órdenes con presión compradora (${String.format("%.1f", orderBook.buyPressurePct)}% Bids)")
            } else if (orderBook.buyPressurePct <= 45f) {
                totalScore -= 6.0
                confluences.add("Libro de órdenes con presión vendedora (${String.format("%.1f", 100f - orderBook.buyPressurePct)}% Asks)")
            }
            orderBook.largestBidWall?.let { wall ->
                if (wall.price in (currentPrice * 0.85)..currentPrice) {
                    supportCandidates.add(wall.price)
                    confluences.add("Muro institucional de compra detectado en ${Formatters.formatPrice(wall.price)} (${Formatters.formatCompactUsd(wall.totalUsd)})")
                }
            }
        }

        // Factor: Whale Long/Short Ratio
        if (whaleLongShortRatio >= 1.35) {
            totalScore += 9.0
            confluences.add("Ballenas posicionadas en Largo (Ratio L/S ${String.format("%.2f", whaleLongShortRatio)})")
        } else if (whaleLongShortRatio <= 0.85) {
            totalScore -= 8.0
            confluences.add("Ballenas en cobertura Corta (Ratio L/S ${String.format("%.2f", whaleLongShortRatio)})")
        } else {
            confluences.add("Ratio Ballenas equilibrado (${String.format("%.2f", whaleLongShortRatio)})")
        }

        // Factor: Funding Rate
        if (fundingRate < 0.0) {
            totalScore += 6.0
            confluences.add("Funding negativo (${String.format("%.4f", fundingRate * 100)}%) — potencial Short Squeeze")
        } else if (fundingRate > 0.0005) {
            totalScore -= 5.0
            confluences.add("Funding elevado (${String.format("%.4f", fundingRate * 100)}%) — riesgo de barrido de largos")
        } else {
            confluences.add("Tasa de financiación saludable (${String.format("%.4f", fundingRate * 100)}%)")
        }

        // Compute optimal buy zone using confluence cluster of supports
        val sortedSupports = supportCandidates.sorted()
        val idealEntry = if (sortedSupports.isNotEmpty()) {
            // Take the 35th-percentile support cluster for high-probability fill + safety
            val idx = (sortedSupports.size * 0.45).toInt().coerceIn(0, sortedSupports.lastIndex)
            sortedSupports[idx].coerceIn(currentPrice * 0.90, currentPrice * 0.995)
        } else {
            currentPrice - weightedAtr * 0.85
        }

        val zoneSpread = max(weightedAtr * 0.45, currentPrice * 0.008)
        val optimalBuyLow = (idealEntry - zoneSpread).coerceAtLeast(currentPrice * 0.84)
        val optimalBuyHigh = (idealEntry + zoneSpread * 0.65).coerceAtMost(currentPrice * 1.002)
        val stopLoss = (optimalBuyLow - max(weightedAtr * 1.1, currentPrice * 0.018)).coerceAtLeast(currentPrice * 0.78)
        val risk = max(idealEntry - stopLoss, currentPrice * 0.01)
        val tp1 = idealEntry + risk * 2.0
        val tp2 = idealEntry + risk * 3.5
        val rr = (tp1 - idealEntry) / risk

        val bullishProb = totalScore.toInt().coerceIn(18, 89)
        val distancePct = ((currentPrice - optimalBuyHigh) / currentPrice) * 100.0

        val verdict = when {
            bullishProb >= 66 && distancePct <= 1.5 -> "COMPRA FUERTE"
            bullishProb >= 55 -> "ZONA DE ACUMULACIÓN"
            bullishProb >= 44 -> "ESPERAR RETROCESO"
            else -> "PRECAUCIÓN"
        }

        val confidence = (52 + abs(bullishProb - 50) + tfSignals.size * 3).coerceIn(58, 94)

        val oversoldTfs = tfSignals.filter { it.rsi < 40 }.map { it.timeframe }
        if (oversoldTfs.isNotEmpty()) {
            confluences.add(0, "RSI en zona de valor/sobreventa en: ${oversoldTfs.joinToString(", ")}")
        }
        val bullishTfs = tfSignals.filter { it.trend == "ALCISTA" }.map { it.timeframe }
        if (bullishTfs.isNotEmpty()) {
            confluences.add("Estructura alcista confirmada en: ${bullishTfs.joinToString(", ")}")
        }

        val summary = buildString {
            append("Tras analizar ${tfSignals.size} temporalidades (15m a 1W), libro de órdenes, funding y cuentas ballena para ${symbol.removeSuffix("USDT")}, ")
            append("la mejor zona de compra se ubica entre ${Formatters.formatPrice(optimalBuyLow)} y ${Formatters.formatPrice(optimalBuyHigh)} ")
            append("(entrada óptima en ${Formatters.formatPrice(idealEntry)}). ")
            append("Stop Loss técnico sugerido en ${Formatters.formatPrice(stopLoss)} con objetivo primario en ${Formatters.formatPrice(tp1)} (R/R 1:${String.format("%.1f", rr)}).")
        }

        return BestBuyZoneResult(
            symbol = symbol,
            currentPrice = currentPrice,
            optimalBuyLow = optimalBuyLow,
            optimalBuyHigh = optimalBuyHigh,
            idealEntry = idealEntry,
            stopLoss = stopLoss,
            takeProfit1 = tp1,
            takeProfit2 = tp2,
            riskRewardRatio = rr,
            verdict = verdict,
            confidencePct = confidence,
            bullishProbability = bullishProb,
            distanceToZonePct = distancePct,
            timeframeSignals = tfSignals,
            confluences = confluences.take(6),
            summary = summary,
            analyzedAtMillis = System.currentTimeMillis()
        )
    }
}
