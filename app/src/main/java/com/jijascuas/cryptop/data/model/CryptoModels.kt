package com.jijascuas.cryptop.data.model

data class MarketAsset(
    val symbol: String,
    val baseAsset: String,
    val name: String,
    val price: Double,
    val change24h: Double,
    val high24h: Double,
    val low24h: Double,
    val volume24h: Double,
    val openInterestUsd: Double,
    val oiChange24h: Double,
    val fundingRate: Double = 0.0001,
    val colorHex: Long = 0xFFF3BA2F,
    val isFavorite: Boolean = false
)

data class Kline(
    val openTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
)

data class OrderBookEntry(
    val price: Double,
    val quantity: Double,
    val totalUsd: Double
)

data class OrderBookData(
    val symbol: String,
    val bids: List<OrderBookEntry>,
    val asks: List<OrderBookEntry>,
    val bidTotalUsd: Double,
    val askTotalUsd: Double,
    val buyPressurePct: Float,
    val largestBidWall: OrderBookEntry?,
    val largestAskWall: OrderBookEntry?
)

data class DominanceSlice(
    val symbol: String,
    val name: String,
    val percentage: Double,
    val colorHex: Long
)

data class GlobalMarketData(
    val totalMarketCapUsd: Double,
    val marketCapChange24h: Double,
    val totalVolume24hUsd: Double,
    val activeCryptos: Int,
    val dominance: List<DominanceSlice>,
    val fearGreedValue: Int,
    val fearGreedLabel: String,
    val dominanceHistoryBtc: List<Float>
)

data class LiquidationIntervalRow(
    val label: String,
    val totalUsd: Double,
    val longsUsd: Double,
    val shortsUsd: Double
)

data class HeatmapBlock(
    val label: String,
    val subLabel: String,
    val amountUsd: Double,
    val isBullishColor: Boolean,
    val weight: Float
)

data class LiquidationHistoryPoint(
    val dateLabel: String,
    val longsUsd: Double,
    val shortsUsd: Double,
    val price: Double
)

data class HistoricalLiquidationEvent(
    val rank: Int,
    val date: String,
    val description: String,
    val amountUsd: Double,
    val ratio: Float
)

data class LiquidationDashboardData(
    val assetFilter: String,
    val intervals: List<LiquidationIntervalRow>,
    val tradersLiquidated24h: Int,
    val total24hUsd: Double,
    val largestExchange: String,
    val largestPair: String,
    val largestOrderUsd: Double,
    val exchangeHeatmap: List<HeatmapBlock>,
    val assetHeatmap: List<HeatmapBlock>,
    val history90d: List<LiquidationHistoryPoint>,
    val topEvents: List<HistoricalLiquidationEvent>
)

data class OpenInterestSnapshot(
    val symbol: String,
    val totalOiUsd: Double,
    val totalOiCoins: Double,
    val oiChange24hPct: Double,
    val currentPrice: Double,
    val binanceOiCoins: Double,
    val futuresVolOiRatio: Double,
    val oiSeries: List<Pair<String, Double>>,
    val priceSeries: List<Double>,
    val volOiSeries: List<Double>
)

data class LongShortMetrics(
    val symbol: String,
    val globalLongPct: Double,
    val globalShortPct: Double,
    val globalRatio: Double,
    val binanceAccountRatio: Double,
    val binanceTopAccountRatio: Double,
    val binanceTopPositionRatio: Double,
    val okxAccountRatio: Double,
    val performanceMap: List<Pair<String, Double>>
)

data class WhalePoint(
    val label: String,
    val whaleAccountRatio: Double,
    val allAccountRatio: Double,
    val whalePositionRatio: Double,
    val price: Double
)

data class WhaleTradeAlert(
    val id: String,
    val symbol: String,
    val isBuy: Boolean,
    val price: Double,
    val quantity: Double,
    val amountUsd: Double,
    val exchange: String,
    val timeLabel: String
)

data class WhaleTrackerData(
    val symbol: String,
    val currentPrice: Double,
    val latestWhaleRatio: Double,
    val latestAllRatio: Double,
    val latestWhalePositionRatio: Double,
    val points: List<WhalePoint>,
    val liveAlerts: List<WhaleTradeAlert>
)

data class TimeframeSignal(
    val timeframe: String,
    val rsi: Double,
    val trend: String, // ALCISTA, BAJISTA, NEUTRAL
    val supportLevel: Double,
    val resistanceLevel: Double,
    val score: Int
)

data class BestBuyZoneResult(
    val symbol: String,
    val isSellZone: Boolean = false,
    val currentPrice: Double,
    val optimalBuyLow: Double,
    val optimalBuyHigh: Double,
    val idealEntry: Double,
    val stopLoss: Double,
    val takeProfit1: Double,
    val takeProfit2: Double,
    val riskRewardRatio: Double,
    val verdict: String, // "COMPRA FUERTE", "ZONA DE ACUMULACIÓN", "ESPERAR RETROCESO", "PRECAUCIÓN"
    val confidencePct: Int,
    val bullishProbability: Int,
    val distanceToZonePct: Double,
    val timeframeSignals: List<TimeframeSignal>,
    val confluences: List<String>,
    val summary: String,
    val analyzedAtMillis: Long
)

data class NewsArticle(
    val id: String = "",
    val title: String = "",
    val summary: String = "",
    val source: String = "",
    val sourceColor: String = "#6366F1",
    val category: String = "Macro & Mercado",
    val sentiment: String = "NEUTRAL",
    val impact: String = "MEDIO",
    val url: String = "",
    val imageUrl: String = "",
    val publishedAt: String = ""
)

data class NewsFeedData(
    val updatedAt: String = "",
    val dailyBrief: String = "",
    val marketMood: String = "NEUTRAL",
    val categories: List<String> = listOf("Todas", "Bitcoin", "Altcoins", "DeFi & Web3", "Regulación", "Macro & Mercado"),
    val articles: List<NewsArticle> = emptyList()
)

enum class PositionSide { LONG, SHORT }

data class SimulatedPosition(
    val id: String,
    val symbol: String,
    val side: PositionSide,
    val entryPrice: Double,
    val marginUsdt: Double,
    val leverage: Int,
    val sizeUsdt: Double,
    val quantity: Double,
    val liquidationPrice: Double,
    val stopLoss: Double?,
    val takeProfit: Double?,
    val openedAtMillis: Long
) {
    fun unrealizedPnl(markPrice: Double): Double {
        val diff = if (side == PositionSide.LONG) markPrice - entryPrice else entryPrice - markPrice
        return diff * quantity
    }

    fun roePercent(markPrice: Double): Double {
        if (marginUsdt <= 0.0) return 0.0
        return (unrealizedPnl(markPrice) / marginUsdt) * 100.0
    }
}

data class ClosedTrade(
    val id: String,
    val symbol: String,
    val side: PositionSide,
    val entryPrice: Double,
    val exitPrice: Double,
    val marginUsdt: Double,
    val leverage: Int,
    val realizedPnl: Double,
    val roePct: Double,
    val closeReason: String, // "Manual", "Take Profit", "Stop Loss", "Liquidado"
    val closedAtMillis: Long
)
