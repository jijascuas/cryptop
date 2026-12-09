package com.jijascuas.cryptop.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jijascuas.cryptop.data.model.*
import com.jijascuas.cryptop.data.repository.CryptoRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class CrypTopUiState(
    val isDarkTheme: Boolean = true,
    val languageCode: String = "es",
    val isLoading: Boolean = true,
    val watchlistSymbols: List<String> = emptyList(),
    val allAvailableSymbols: List<Pair<String, String>> = emptyList(),
    val assets: List<MarketAsset> = emptyList(),
    val selectedSymbol: String = "BTCUSDT",
    val selectedTimeframe: String = "4h",
    val selectedKlines: List<Kline> = emptyList(),
    val orderBook: OrderBookData? = null,
    val longShortMetrics: LongShortMetrics? = null,
    val globalMarket: GlobalMarketData? = null,
    val liquidationFilter: String = "Total",
    val liquidations: LiquidationDashboardData? = null,
    val openInterest: OpenInterestSnapshot? = null,
    val whaleData: WhaleTrackerData? = null,
    val newsFeed: NewsFeedData? = null,
    val isTranslatingNews: Boolean = false,
    val selectedNewsCategory: String = "Todas",
    val bestBuyZoneResult: BestBuyZoneResult? = null,
    val isAnalyzingBuyZone: Boolean = false,
    // Futures Paper Trading Simulator
    val simBalanceUsdt: Double = 10_000.0,
    val openPositions: List<SimulatedPosition> = emptyList(),
    val closedTrades: List<ClosedTrade> = emptyList(),
    val simToastMessage: String? = null
)

class CrypTopViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val MAX_WATCHLIST_COINS = 20
    }

    private val repo = CryptoRepository()
    private val prefs = application.getSharedPreferences("cryptop_prefs_v1", Context.MODE_PRIVATE)
    private val gson = Gson()

    private var favorites: MutableSet<String> = loadFavorites()
    private var rawNewsFeed: NewsFeedData? = null
    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<CrypTopUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
        loadAllBinanceSymbols()
        startLiveTickerLoop()
    }

    private fun loadInitialState(): CrypTopUiState {
        val isDark = prefs.getBoolean("dark_theme", true)
        val langCode = prefs.getString("language_code", "es") ?: "es"
        val simBal = prefs.getFloat("sim_balance", 10_000f).toDouble()
        val savedWatchlist: List<String> = try {
            val raw = prefs.getString("watchlist_symbols", null)
            if (raw != null) {
                val parsed: List<String> = gson.fromJson(raw, object : TypeToken<List<String>>() {}.type)
                if (parsed.isNotEmpty()) parsed.take(MAX_WATCHLIST_COINS) else CryptoRepository.DEFAULT_COINS.map { it.first }
            } else {
                CryptoRepository.DEFAULT_COINS.map { it.first }
            }
        } catch (_: Exception) {
            CryptoRepository.DEFAULT_COINS.map { it.first }
        }

        val openPos: List<SimulatedPosition> = try {
            val raw = prefs.getString("sim_open_positions", null)
            if (raw != null) gson.fromJson(raw, object : TypeToken<List<SimulatedPosition>>() {}.type) else emptyList()
        } catch (_: Exception) { emptyList() }
        val closed: List<ClosedTrade> = try {
            val raw = prefs.getString("sim_closed_trades", null)
            if (raw != null) gson.fromJson(raw, object : TypeToken<List<ClosedTrade>>() {}.type) else emptyList()
        } catch (_: Exception) { emptyList() }

        return CrypTopUiState(
            isDarkTheme = isDark,
            languageCode = langCode,
            watchlistSymbols = savedWatchlist,
            selectedSymbol = savedWatchlist.firstOrNull() ?: "BTCUSDT",
            simBalanceUsdt = simBal,
            openPositions = openPos,
            closedTrades = closed
        )
    }

    private fun loadFavorites(): MutableSet<String> {
        val saved = prefs.getStringSet("favorites", null)
        return saved?.toMutableSet() ?: mutableSetOf("BTCUSDT", "ETHUSDT", "SOLUSDT")
    }

    private fun saveWatchlist(list: List<String>) {
        prefs.edit().putString("watchlist_symbols", gson.toJson(list)).apply()
    }

    private fun saveSimState() {
        val s = _uiState.value
        prefs.edit()
            .putFloat("sim_balance", s.simBalanceUsdt.toFloat())
            .putString("sim_open_positions", gson.toJson(s.openPositions))
            .putString("sim_closed_trades", gson.toJson(s.closedTrades.take(50)))
            .apply()
    }

    private fun loadAllBinanceSymbols() {
        viewModelScope.launch {
            val all = repo.fetchAllBinanceUsdtPairs()
            _uiState.update { it.copy(allAvailableSymbols = all) }
        }
    }

    fun toggleTheme(dark: Boolean) {
        prefs.edit().putBoolean("dark_theme", dark).apply()
        _uiState.update { it.copy(isDarkTheme = dark) }
    }

    fun setLanguage(code: String) {
        prefs.edit().putString("language_code", code).apply()
        _uiState.update { it.copy(languageCode = code) }
        val baseFeed = rawNewsFeed ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isTranslatingNews = true) }
            val translated = repo.translateNewsFeed(baseFeed, code)
            _uiState.update {
                it.copy(
                    newsFeed = translated,
                    selectedNewsCategory = translated.categories.firstOrNull() ?: it.selectedNewsCategory,
                    isTranslatingNews = false
                )
            }
        }
    }

    fun toggleFavorite(symbol: String) {
        if (favorites.contains(symbol)) favorites.remove(symbol) else favorites.add(symbol)
        prefs.edit().putStringSet("favorites", favorites).apply()
        _uiState.update { state ->
            state.copy(assets = state.assets.map { it.copy(isFavorite = favorites.contains(it.symbol)) })
        }
    }

    fun addCoinToWatchlist(symbol: String) {
        val current = _uiState.value.watchlistSymbols
        if (current.size >= MAX_WATCHLIST_COINS || current.contains(symbol)) return
        val updated = current + symbol
        saveWatchlist(updated)
        _uiState.update { it.copy(watchlistSymbols = updated) }
        viewModelScope.launch {
            val assets = repo.fetchMarketAssets(updated, favorites, _uiState.value.assets)
            _uiState.update { it.copy(assets = assets) }
        }
    }

    fun removeCoinFromWatchlist(symbol: String) {
        val current = _uiState.value.watchlistSymbols
        if (current.size <= 1) return
        val updated = current.filterNot { it == symbol }
        favorites.remove(symbol)
        prefs.edit().putStringSet("favorites", favorites).apply()
        saveWatchlist(updated)
        val newSelected = if (_uiState.value.selectedSymbol == symbol) {
            updated.firstOrNull() ?: "BTCUSDT"
        } else {
            _uiState.value.selectedSymbol
        }
        val removedBase = symbol.removeSuffix("USDT")
        val resetLiqFilter = _uiState.value.liquidationFilter.equals(removedBase, ignoreCase = true)
        val newLiqFilter = if (resetLiqFilter) "Total" else _uiState.value.liquidationFilter
        _uiState.update {
            it.copy(
                watchlistSymbols = updated,
                assets = it.assets.filterNot { a -> a.symbol == symbol },
                selectedSymbol = newSelected,
                liquidationFilter = newLiqFilter
            )
        }
        if (resetLiqFilter) {
            selectLiquidationFilter("Total")
        }
        if (newSelected != _uiState.value.selectedSymbol) {
            loadSelectedAssetDetails(newSelected, _uiState.value.selectedTimeframe)
        }
    }

    fun selectAsset(symbol: String) {
        _uiState.update { it.copy(selectedSymbol = symbol, bestBuyZoneResult = null) }
        loadSelectedAssetDetails(symbol, _uiState.value.selectedTimeframe)
    }

    fun selectTimeframe(tf: String) {
        _uiState.update { it.copy(selectedTimeframe = tf) }
        viewModelScope.launch {
            val klines = repo.fetchKlines(_uiState.value.selectedSymbol, tf, 80)
            _uiState.update { it.copy(selectedKlines = klines) }
        }
    }

    fun selectLiquidationFilter(filter: String) {
        _uiState.update { it.copy(liquidationFilter = filter) }
        viewModelScope.launch {
            val liq = repo.fetchLiquidationDashboard(filter, _uiState.value.assets)
            _uiState.update { it.copy(liquidations = liq) }
        }
    }

    fun selectNewsCategory(category: String) {
        _uiState.update { it.copy(selectedNewsCategory = category) }
    }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val assets = repo.fetchMarketAssets(_uiState.value.watchlistSymbols, favorites, _uiState.value.assets)
            _uiState.update { it.copy(assets = assets, isLoading = false) }
            evaluateSimulatorTriggers(assets)

            val sym = _uiState.value.selectedSymbol
            launch { loadSelectedAssetDetails(sym, _uiState.value.selectedTimeframe) }
            launch {
                val global = repo.fetchGlobalMarketData()
                _uiState.update { it.copy(globalMarket = global) }
            }
            launch {
                val liq = repo.fetchLiquidationDashboard(_uiState.value.liquidationFilter, assets)
                _uiState.update { it.copy(liquidations = liq) }
            }
            launch {
                val rawNews = repo.fetchNewsFeed()
                rawNewsFeed = rawNews
                val lang = _uiState.value.languageCode
                _uiState.update { it.copy(isTranslatingNews = true) }
                val translated = repo.translateNewsFeed(rawNews, lang)
                _uiState.update {
                    it.copy(
                        newsFeed = translated,
                        selectedNewsCategory = translated.categories.firstOrNull() ?: it.selectedNewsCategory,
                        isTranslatingNews = false
                    )
                }
            }
        }
    }

    private fun loadSelectedAssetDetails(symbol: String, timeframe: String) {
        viewModelScope.launch {
            val price = _uiState.value.assets.find { it.symbol == symbol }?.price ?: 65_000.0
            launch {
                val klines = repo.fetchKlines(symbol, timeframe, 80)
                _uiState.update { it.copy(selectedKlines = klines) }
            }
            launch {
                val ob = repo.fetchOrderBook(symbol, 16)
                _uiState.update { it.copy(orderBook = ob) }
            }
            launch {
                val ls = repo.fetchLongShortMetrics(symbol)
                _uiState.update { it.copy(longShortMetrics = ls) }
            }
            launch {
                val oi = repo.fetchOpenInterestSnapshot(symbol, price)
                _uiState.update { it.copy(openInterest = oi) }
            }
            launch {
                val whales = repo.fetchWhaleTrackerData(symbol, price)
                _uiState.update { it.copy(whaleData = whales) }
            }
        }
    }

    fun runBestBuyZoneAnalysis(symbol: String = _uiState.value.selectedSymbol) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzingBuyZone = true) }
            val funding = _uiState.value.assets.find { it.symbol == symbol }?.fundingRate ?: 0.0001
            val result = repo.runMultiTimeframeBestBuyAnalysis(symbol, funding)
            _uiState.update { it.copy(bestBuyZoneResult = result, isAnalyzingBuyZone = false) }
        }
    }

    fun runBestSellZoneAnalysis(symbol: String = _uiState.value.selectedSymbol) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzingBuyZone = true) }
            val funding = _uiState.value.assets.find { it.symbol == symbol }?.fundingRate ?: 0.0001
            val result = repo.runMultiTimeframeBestSellAnalysis(symbol, funding)
            _uiState.update { it.copy(bestBuyZoneResult = result, isAnalyzingBuyZone = false) }
        }
    }

    // ===== FUTURES PAPER TRADING SIMULATOR =====

    fun openSimulatedPosition(
        symbol: String,
        side: PositionSide,
        marginUsdt: Double,
        leverage: Int,
        stopLoss: Double?,
        takeProfit: Double?
    ) {
        val state = _uiState.value
        val asset = state.assets.find { it.symbol == symbol } ?: return
        if (marginUsdt <= 0.0 || marginUsdt > state.simBalanceUsdt) {
            _uiState.update { it.copy(simToastMessage = "Margen inválido / Insufficient margin") }
            return
        }
        val entryPrice = asset.price
        val sizeUsdt = marginUsdt * leverage
        val quantity = sizeUsdt / entryPrice
        val mmr = 0.005
        val liqPrice = if (side == PositionSide.LONG) {
            entryPrice * (1.0 - (1.0 / leverage) + mmr)
        } else {
            entryPrice * (1.0 + (1.0 / leverage) - mmr)
        }.coerceAtLeast(0.000001)

        val pos = SimulatedPosition(
            id = UUID.randomUUID().toString().take(8),
            symbol = symbol,
            side = side,
            entryPrice = entryPrice,
            marginUsdt = marginUsdt,
            leverage = leverage,
            sizeUsdt = sizeUsdt,
            quantity = quantity,
            liquidationPrice = liqPrice,
            stopLoss = stopLoss,
            takeProfit = takeProfit,
            openedAtMillis = System.currentTimeMillis()
        )

        _uiState.update {
            it.copy(
                simBalanceUsdt = it.simBalanceUsdt - marginUsdt,
                openPositions = listOf(pos) + it.openPositions,
                simToastMessage = "${side.name} ${leverage}x · ${symbol.removeSuffix("USDT")}"
            )
        }
        saveSimState()
    }

    fun closeSimulatedPosition(positionId: String, reason: String = "Manual") {
        val state = _uiState.value
        val pos = state.openPositions.find { it.id == positionId } ?: return
        val markPrice = state.assets.find { it.symbol == pos.symbol }?.price ?: pos.entryPrice
        val pnl = if (reason == "Liquidado") -pos.marginUsdt else pos.unrealizedPnl(markPrice)
        val roe = if (pos.marginUsdt > 0) (pnl / pos.marginUsdt) * 100.0 else 0.0
        val returned = (pos.marginUsdt + pnl).coerceAtLeast(0.0)

        val closed = ClosedTrade(
            id = pos.id,
            symbol = pos.symbol,
            side = pos.side,
            entryPrice = pos.entryPrice,
            exitPrice = markPrice,
            marginUsdt = pos.marginUsdt,
            leverage = pos.leverage,
            realizedPnl = pnl,
            roePct = roe,
            closeReason = reason,
            closedAtMillis = System.currentTimeMillis()
        )

        _uiState.update {
            it.copy(
                simBalanceUsdt = it.simBalanceUsdt + returned,
                openPositions = it.openPositions.filterNot { p -> p.id == positionId },
                closedTrades = listOf(closed) + it.closedTrades,
                simToastMessage = "$reason: ${if (pnl >= 0) "+" else ""}${String.format("%.2f", pnl)} USDT"
            )
        }
        saveSimState()
    }

    fun resetSimulator() {
        _uiState.update {
            it.copy(
                simBalanceUsdt = 10_000.0,
                openPositions = emptyList(),
                closedTrades = emptyList(),
                simToastMessage = "$10,000 USDT"
            )
        }
        saveSimState()
    }

    fun clearSimToast() {
        _uiState.update { it.copy(simToastMessage = null) }
    }

    private fun evaluateSimulatorTriggers(assets: List<MarketAsset>) {
        val priceMap = assets.associate { it.symbol to it.price }
        val toClose = mutableListOf<Pair<String, String>>()
        _uiState.value.openPositions.forEach { pos ->
            val mark = priceMap[pos.symbol] ?: return@forEach
            val hitLiq = (pos.side == PositionSide.LONG && mark <= pos.liquidationPrice) ||
                    (pos.side == PositionSide.SHORT && mark >= pos.liquidationPrice)
            if (hitLiq) {
                toClose.add(pos.id to "Liquidado")
                return@forEach
            }
            pos.stopLoss?.let { sl ->
                val hitSl = (pos.side == PositionSide.LONG && mark <= sl) ||
                        (pos.side == PositionSide.SHORT && mark >= sl)
                if (hitSl) {
                    toClose.add(pos.id to "Stop Loss")
                    return@forEach
                }
            }
            pos.takeProfit?.let { tp ->
                val hitTp = (pos.side == PositionSide.LONG && mark >= tp) ||
                        (pos.side == PositionSide.SHORT && mark <= tp)
                if (hitTp) {
                    toClose.add(pos.id to "Take Profit")
                }
            }
        }
        toClose.forEach { (id, reason) -> closeSimulatedPosition(id, reason) }
    }

    private fun startLiveTickerLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(12_000L)
                val updated = repo.fetchMarketAssets(_uiState.value.watchlistSymbols, favorites, _uiState.value.assets)
                if (updated.isNotEmpty()) {
                    _uiState.update { it.copy(assets = updated) }
                    evaluateSimulatorTriggers(updated)
                }
            }
        }
    }
}
