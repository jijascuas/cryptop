package com.jijascuas.cryptop.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jijascuas.cryptop.ads.AdMobManager
import com.jijascuas.cryptop.data.model.BestBuyZoneResult
import com.jijascuas.cryptop.data.model.MarketAsset
import com.jijascuas.cryptop.data.model.OrderBookData
import com.jijascuas.cryptop.ui.components.CandlestickChartCanvas
import com.jijascuas.cryptop.ui.components.DominanceDonutChart
import com.jijascuas.cryptop.ui.theme.LocalCrypTopColors
import com.jijascuas.cryptop.util.Formatters
import com.jijascuas.cryptop.viewmodel.CrypTopUiState
import com.jijascuas.cryptop.viewmodel.CrypTopViewModel
import kotlin.math.max

/**
 * CoinGlass-inspired Markets + Global Dominance + Asset Detail (Order Book, Price Perf, Best Buy Zone AI Button).
 */
@Composable
fun MarketHubScreen(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    var activeSubTab by remember { mutableStateOf(0) } // 0 = Activos, 1 = Dominancia & Macro, 2 = Análisis & Libro
    var onlyFavorites by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val ext = LocalCrypTopColors.current
    val activity = LocalContext.current as? Activity

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Sub-Navigation (like CoinGlass: Activos | Dominancia | Terminal Pro)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("Activos", "Dominancia", "Terminal Pro").forEachIndexed { index, title ->
                    val selected = activeSubTab == index
                    Text(
                        text = title,
                        fontSize = if (selected) 19.sp else 15.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onBackground else ext.mutedText,
                        modifier = Modifier.clickable { activeSubTab = index }
                    )
                }
            }
            IconButton(onClick = { viewModel.refreshAll() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Actualizar", tint = ext.mutedText)
            }
        }

        when (activeSubTab) {
            0 -> AssetsListTab(
                uiState = uiState,
                onlyFavorites = onlyFavorites,
                onToggleFavFilter = { onlyFavorites = !onlyFavorites },
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                onToggleAssetFav = { viewModel.toggleFavorite(it) },
                onSelectAsset = { sym ->
                    viewModel.selectAsset(sym)
                    activeSubTab = 2
                }
            )
            1 -> MarketDominanceTab(uiState = uiState)
            2 -> AssetTerminalProTab(
                uiState = uiState,
                viewModel = viewModel,
                onRunBestBuyZone = {
                    AdMobManager.showInterstitial(activity) {
                        viewModel.runBestBuyZoneAnalysis(uiState.selectedSymbol)
                    }
                }
            )
        }
    }
}

@Composable
private fun AssetsListTab(
    uiState: CrypTopUiState,
    onlyFavorites: Boolean,
    onToggleFavFilter: () -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onToggleAssetFav: (String) -> Unit,
    onSelectAsset: (String) -> Unit
) {
    val ext = LocalCrypTopColors.current
    val filtered = remember(uiState.assets, onlyFavorites, searchQuery) {
        uiState.assets.filter { a ->
            (!onlyFavorites || a.isFavorite) &&
                (searchQuery.isBlank() || a.baseAsset.contains(searchQuery, true) || a.name.contains(searchQuery, true))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Filter row + search
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (onlyFavorites) ext.gold.copy(alpha = 0.18f) else ext.chipBg,
                modifier = Modifier
                    .clickable { onToggleFavFilter() }
                    .border(1.dp, if (onlyFavorites) ext.gold else ext.subtleBorder, RoundedCornerShape(10.dp))
            ) {
                Icon(
                    imageVector = if (onlyFavorites) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favoritos",
                    tint = if (onlyFavorites) ext.gold else ext.mutedText,
                    modifier = Modifier.padding(10.dp).size(18.dp)
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Buscar BTC, ETH, SOL...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp),
                textStyle = LocalTextStyle.current.copy(fontSize = 13.sp)
            )
        }

        // Column headers (matching CoinGlass screenshot: OI / OI 24h% | Precio | 24h%)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Activo · OI / 24h%", color = ext.mutedText, fontSize = 11.sp, modifier = Modifier.weight(1.3f))
            Text("Precio", color = ext.mutedText, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text("24h%", color = ext.mutedText, fontSize = 11.sp)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.symbol }) { asset ->
                AssetMarketRow(
                    asset = asset,
                    onToggleFav = { onToggleAssetFav(asset.symbol) },
                    onClick = { onSelectAsset(asset.symbol) }
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AssetMarketRow(
    asset: MarketAsset,
    onToggleFav: () -> Unit,
    onClick: () -> Unit
) {
    val ext = LocalCrypTopColors.current
    val isPos = asset.change24h >= 0
    val isOiPos = asset.oiChange24h >= 0

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.subtleBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Coin badge
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(asset.colorHex).copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = asset.baseAsset.take(3),
                    color = Color(asset.colorHex),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1.25f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(asset.baseAsset, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (asset.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = null,
                        tint = if (asset.isFavorite) ext.gold else ext.mutedText.copy(alpha = 0.5f),
                        modifier = Modifier.size(15.dp).clickable { onToggleFav() }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.formatCompactUsd(asset.openInterestUsd),
                        color = ext.mutedText,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${if (isOiPos) "▲" else "▼"} ${String.format("%.1f%%", kotlin.math.abs(asset.oiChange24h))}",
                        color = if (isOiPos) ext.bull else ext.bear,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatPrice(asset.price),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = "Fund ${String.format("%.3f%%", asset.fundingRate * 100)}",
                    color = ext.mutedText,
                    fontSize = 10.sp
                )
            }

            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isPos) ext.bull else ext.bear)
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = Formatters.formatPercent(asset.change24h),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun MarketDominanceTab(uiState: CrypTopUiState) {
    val ext = LocalCrypTopColors.current
    val gm = uiState.globalMarket

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (gm == null) {
            item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@LazyColumn
        }

        // Global Market Cap & 24h Change Card
        item {
            val isUp = gm.marketCapChange24h >= 0
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Capitalización Global Cripto", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = Formatters.formatCompactUsd(gm.totalMarketCapUsd),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text("Volumen 24h: ${Formatters.formatCompactUsd(gm.totalVolume24hUsd)}", color = ext.mutedText, fontSize = 12.sp)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isUp) ext.bullBg else ext.bearBg
                        ) {
                            Text(
                                text = "${if (isUp) "▲" else "▼"} ${Formatters.formatPercent(gm.marketCapChange24h)} (24h)",
                                color = if (isUp) ext.bull else ext.bear,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = ext.subtleBorder)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Criptomonedas activas", color = ext.mutedText, fontSize = 11.sp)
                            Text(Formatters.formatInt(gm.activeCryptos), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Índice Miedo y Codicia", color = ext.mutedText, fontSize = 11.sp)
                            val fgColor = when {
                                gm.fearGreedValue >= 60 -> ext.bull
                                gm.fearGreedValue <= 40 -> ext.bear
                                else -> ext.gold
                            }
                            Text("${gm.fearGreedValue}/100 · ${gm.fearGreedLabel}", color = fgColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        // Dominance Donut Chart & Breakdown
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Dominancia de Mercado Cripto", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                        DominanceDonutChart(slices = gm.dominance, sizeDp = 185.dp)
                        val btcDom = gm.dominance.firstOrNull()?.percentage ?: 55.0
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("BTC Dom", color = ext.mutedText, fontSize = 11.sp)
                            Text("${String.format("%.1f", btcDom)}%", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                        }
                    }

                    // Horizontal dominance bars
                    gm.dominance.forEach { slice ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(slice.colorHex)))
                                    Spacer(Modifier.width(8.dp))
                                    Text("${slice.symbol} (${slice.name})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                                Text("${String.format("%.2f", slice.percentage)}%", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            LinearProgressIndicator(
                                progress = { (slice.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = Color(slice.colorHex),
                                trackColor = ext.chipBg
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetTerminalProTab(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel,
    onRunBestBuyZone: () -> Unit
) {
    val ext = LocalCrypTopColors.current
    val asset = uiState.assets.find { it.symbol == uiState.selectedSymbol } ?: uiState.assets.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick Coin Selector Pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.assets) { item ->
                    val selected = item.symbol == uiState.selectedSymbol
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectAsset(item.symbol) },
                        label = { Text(item.baseAsset, fontWeight = FontWeight.Bold) }
                    )
                }
            }
        }

        // Price Header + Best Buy Zone CTA Button
        if (asset != null) {
            item {
                val isPos = asset.change24h >= 0
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("${asset.name} (${asset.symbol})", color = ext.mutedText, fontSize = 12.sp)
                                Text(Formatters.formatPrice(asset.price), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isPos) ext.bullBg else ext.bearBg
                            ) {
                                Text(
                                    text = Formatters.formatPercent(asset.change24h),
                                    color = if (isPos) ext.bull else ext.bear,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Timeframe selector
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("15m", "1h", "4h", "1d", "1w").forEach { tf ->
                                val active = uiState.selectedTimeframe == tf
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary else ext.chipBg,
                                    modifier = Modifier.clickable { viewModel.selectTimeframe(tf) }
                                ) {
                                    Text(
                                        text = tf.uppercase(),
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Candlestick Chart (with Best Buy Zone overlay if analyzed)
                        CandlestickChartCanvas(
                            klines = uiState.selectedKlines,
                            buyZoneLow = uiState.bestBuyZoneResult?.optimalBuyLow,
                            buyZoneHigh = uiState.bestBuyZoneResult?.optimalBuyHigh,
                            height = 200.dp
                        )

                        // ONE-TAP BEST BUY ZONE MULTI-TIMEFRAME AI BUTTON
                        Button(
                            onClick = onRunBestBuyZone,
                            enabled = !uiState.isAnalyzingBuyZone,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.bull, contentColor = Color(0xFF04140D))
                        ) {
                            if (uiState.isAnalyzingBuyZone) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFF04140D))
                                Spacer(Modifier.width(10.dp))
                                Text("Analizando 15m · 1H · 4H · 1D · 1W + Libro...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Analizar Mejor Zona de Compra (IA Multi-TF)", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }

        // Best Buy Zone Analysis Result Card
        uiState.bestBuyZoneResult?.let { result ->
            item {
                BestBuyZoneResultCard(result = result)
            }
        }

        // Order Book Depth Card
        uiState.orderBook?.let { ob ->
            item {
                OrderBookCard(orderBook = ob)
            }
        }

        // Long/Short Ratio & Price Performance Grid (matching CoinGlass screenshot 8)
        uiState.longShortMetrics?.let { ls ->
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("${ls.symbol.removeSuffix("USDT")} Long / Short", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ratio Long/Short", color = ext.mutedText, fontSize = 12.sp)
                            Text(String.format("%.4f", ls.globalRatio), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        // Split bar
                        Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))) {
                            Box(Modifier.weight(ls.globalLongPct.toFloat().coerceAtLeast(1f)).fillMaxHeight().background(ext.bull))
                            Box(Modifier.weight(ls.globalShortPct.toFloat().coerceAtLeast(1f)).fillMaxHeight().background(ext.bear))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Posiciones largas ${String.format("%.2f%%", ls.globalLongPct)}", color = ext.bull, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text("Posiciones cortas ${String.format("%.2f%%", ls.globalShortPct)}", color = ext.bear, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricMiniCard("Binance Cuentas", String.format("%.3f", ls.binanceAccountRatio), Modifier.weight(1f))
                            MetricMiniCard("Ballenas Cuentas", String.format("%.3f", ls.binanceTopAccountRatio), Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricMiniCard("Ballenas Posiciones", String.format("%.3f", ls.binanceTopPositionRatio), Modifier.weight(1f))
                            MetricMiniCard("OKX Cuentas", String.format("%.2f", ls.okxAccountRatio), Modifier.weight(1f))
                        }
                    }
                }
            }

            // Price Performance Grid
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${ls.symbol.removeSuffix("USDT")} Rendimiento del precio", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        ls.performanceMap.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { (period, pct) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ext.cardElevated,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(period, color = ext.mutedText, fontSize = 11.sp)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = Formatters.formatPercent(pct),
                                                color = if (pct >= 0) ext.bull else ext.bear,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BestBuyZoneResultCard(result: BestBuyZoneResult) {
    val ext = LocalCrypTopColors.current
    val verdictColor = when (result.verdict) {
        "COMPRA FUERTE", "ZONA DE ACUMULACIÓN" -> ext.bull
        "ESPERAR RETROCESO" -> ext.gold
        else -> ext.bear
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, verdictColor.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("MEJOR ZONA DE COMPRA · IA", color = ext.mutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(result.verdict, color = verdictColor, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                }
                Surface(shape = RoundedCornerShape(10.dp), color = verdictColor.copy(alpha = 0.16f)) {
                    Text(
                        text = "Confianza ${result.confidencePct}%",
                        color = verdictColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Highlighted Optimal Buy Range Box
            Surface(shape = RoundedCornerShape(12.dp), color = ext.bullBg, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Zona Óptima de Entrada", color = ext.bull, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${Formatters.formatPrice(result.optimalBuyLow)}  —  ${Formatters.formatPrice(result.optimalBuyHigh)}",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp
                    )
                    Text(
                        text = "Entrada ideal: ${Formatters.formatPrice(result.idealEntry)}  ·  R/R 1:${String.format("%.1f", result.riskRewardRatio)}",
                        color = ext.mutedText,
                        fontSize = 12.sp
                    )
                }
            }

            // SL / TP1 / TP2 Grid
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricMiniCard("Stop Loss", Formatters.formatPrice(result.stopLoss), Modifier.weight(1f), ext.bear)
                MetricMiniCard("Objetivo TP1", Formatters.formatPrice(result.takeProfit1), Modifier.weight(1f), ext.bull)
                MetricMiniCard("Objetivo TP2", Formatters.formatPrice(result.takeProfit2), Modifier.weight(1f), ext.bull)
            }

            // Multi-timeframe consensus pills
            Text("Consenso Multi-Temporalidad", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                result.timeframeSignals.forEach { tf ->
                    val tfColor = when (tf.trend) {
                        "ALCISTA" -> ext.bull
                        "BAJISTA" -> ext.bear
                        else -> ext.gold
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ext.cardElevated,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tf.timeframe, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text("RSI ${tf.rsi.toInt()}", color = ext.mutedText, fontSize = 10.sp)
                            Text(tf.trend.take(4), color = tfColor, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                        }
                    }
                }
            }

            Text(result.summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                result.confluences.forEach { c ->
                    Text("• $c", fontSize = 11.sp, color = ext.mutedText)
                }
            }
        }
    }
}

@Composable
private fun OrderBookCard(orderBook: OrderBookData) {
    val ext = LocalCrypTopColors.current
    val maxTotal = max(
        orderBook.bids.maxOfOrNull { it.totalUsd } ?: 1.0,
        orderBook.asks.maxOfOrNull { it.totalUsd } ?: 1.0
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Libro de Órdenes (Profundidad)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    "Compra ${String.format("%.1f%%", orderBook.buyPressurePct)}",
                    color = if (orderBook.buyPressurePct >= 50f) ext.bull else ext.bear,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            // Buy / Sell pressure ratio bar
            Row(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
                Box(Modifier.weight(orderBook.buyPressurePct.coerceIn(5f, 95f)).fillMaxHeight().background(ext.bull))
                Box(Modifier.weight((100f - orderBook.buyPressurePct).coerceIn(5f, 95f)).fillMaxHeight().background(ext.bear))
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Bids
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Compras (Bids)", color = ext.bull, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    orderBook.bids.take(7).forEach { bid ->
                        val frac = (bid.totalUsd / maxTotal).toFloat().coerceIn(0.08f, 1f)
                        Box(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier
                                    .fillMaxWidth(frac)
                                    .height(20.dp)
                                    .align(Alignment.CenterEnd)
                                    .background(ext.bullBg, RoundedCornerShape(3.dp))
                            )
                            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(Formatters.formatCompactUsd(bid.totalUsd), fontSize = 10.sp, color = ext.mutedText)
                                Text(Formatters.formatPrice(bid.price), fontSize = 11.sp, color = ext.bull, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Asks
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Ventas (Asks)", color = ext.bear, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    orderBook.asks.take(7).forEach { ask ->
                        val frac = (ask.totalUsd / maxTotal).toFloat().coerceIn(0.08f, 1f)
                        Box(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier
                                    .fillMaxWidth(frac)
                                    .height(20.dp)
                                    .align(Alignment.CenterStart)
                                    .background(ext.bearBg, RoundedCornerShape(3.dp))
                            )
                            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(Formatters.formatPrice(ask.price), fontSize = 11.sp, color = ext.bear, fontWeight = FontWeight.SemiBold)
                                Text(Formatters.formatCompactUsd(ask.totalUsd), fontSize = 10.sp, color = ext.mutedText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricMiniCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val ext = LocalCrypTopColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ext.cardElevated,
        modifier = modifier
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(title, color = ext.mutedText, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        }
    }
}
