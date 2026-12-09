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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.jijascuas.cryptop.util.LocalAppStrings
import com.jijascuas.cryptop.viewmodel.CrypTopUiState
import com.jijascuas.cryptop.viewmodel.CrypTopViewModel
import kotlin.math.max

@Composable
fun MarketHubScreen(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    var activeSubTab by remember { mutableStateOf(0) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
    val activity = LocalContext.current as? Activity

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Sub-Navigation (wrap-safe across all 15 languages)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(s.tabAssets, s.tabDominance, s.tabTerminal).forEachIndexed { index, title ->
                    val selected = activeSubTab == index
                    Text(
                        text = title,
                        fontSize = if (selected) 18.sp else 14.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onBackground else ext.mutedText,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            if (activeSubTab != index) {
                                activeSubTab = index
                                AdMobManager.trackNavigationAction(activity)
                            }
                        }
                    )
                }
            }
            IconButton(onClick = { viewModel.refreshAll() }) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = ext.mutedText)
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
                onDeleteAsset = { viewModel.removeCoinFromWatchlist(it) },
                onAddCoin = { sym ->
                    viewModel.addCoinToWatchlist(sym)
                    searchQuery = ""
                },
                onSelectAsset = { sym ->
                    viewModel.selectAsset(sym)
                    activeSubTab = 2
                    AdMobManager.trackNavigationAction(activity)
                }
            )
            1 -> MarketDominanceTab(uiState = uiState)
            2 -> AssetTerminalProTab(
                uiState = uiState,
                viewModel = viewModel,
                onSelectCoin = { sym ->
                    viewModel.selectAsset(sym)
                    AdMobManager.trackNavigationAction(activity)
                },
                onRunBestBuyZone = {
                    AdMobManager.showInterstitial(activity) {
                        viewModel.runBestBuyZoneAnalysis(uiState.selectedSymbol)
                    }
                },
                onRunBestSellZone = {
                    AdMobManager.showInterstitial(activity) {
                        viewModel.runBestSellZoneAnalysis(uiState.selectedSymbol)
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
    onDeleteAsset: (String) -> Unit,
    onAddCoin: (String) -> Unit,
    onSelectAsset: (String) -> Unit
) {
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
    val currentSymbols = remember(uiState.watchlistSymbols) { uiState.watchlistSymbols.toSet() }
    val atMaxLimit = uiState.watchlistSymbols.size >= CrypTopViewModel.MAX_WATCHLIST_COINS

    val filtered = remember(uiState.assets, onlyFavorites, searchQuery) {
        uiState.assets.filter { a ->
            (!onlyFavorites || a.isFavorite) &&
                (searchQuery.isBlank() || a.baseAsset.contains(searchQuery, true) || a.name.contains(searchQuery, true))
        }
    }

    // Dynamic Binance coins matching searchQuery that are NOT yet in watchlist
    val addableMatches = remember(searchQuery, uiState.allAvailableSymbols, currentSymbols) {
        val q = searchQuery.trim().uppercase()
        if (q.isEmpty()) emptyList()
        else uiState.allAvailableSymbols
            .filter { (sym, base) -> !currentSymbols.contains(sym) && (base.contains(q) || sym.contains(q)) }
            .sortedBy { (_, base) -> if (base.startsWith(q)) 0 else 1 }
            .take(12)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Filter row + search + counter badge (e.g., 10/20)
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
                    contentDescription = null,
                    tint = if (onlyFavorites) ext.gold else ext.mutedText,
                    modifier = Modifier.padding(11.dp).size(18.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .border(1.dp, ext.subtleBorder, RoundedCornerShape(12.dp))
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = ext.mutedText,
                        modifier = Modifier.align(Alignment.CenterStart).size(18.dp)
                    )
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = s.searchPlaceholder,
                                        color = ext.mutedText,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (atMaxLimit) ext.bearBg else ext.chipBg
            ) {
                Text(
                    text = "${uiState.watchlistSymbols.size}/${CrypTopViewModel.MAX_WATCHLIST_COINS}",
                    color = if (atMaxLimit) ext.bear else ext.mutedText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                )
            }
        }

        // Column headers
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.colAssetOi, color = ext.mutedText, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(1.3f))
            Text(s.colPrice, color = ext.mutedText, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(1f))
            Text(s.col24h, color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Matching addable coins from Binance when searching
            if (addableMatches.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (atMaxLimit) s.maxCoinsReached else "${s.availableToAdd} (Binance)",
                            color = if (atMaxLimit) ext.bear else ext.bull,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        addableMatches.forEach { (sym, base) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ext.subtleBorder, RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(ext.bullBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(base.take(3), color = ext.bull, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(base, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                                            Text(sym, color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
                                        }
                                    }
                                    Button(
                                        onClick = { onAddCoin(sym) },
                                        enabled = !atMaxLimit,
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ext.bull, contentColor = Color(0xFF04140D))
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.addCoin, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(filtered, key = { it.symbol }) { asset ->
                AssetMarketRow(
                    asset = asset,
                    canDelete = uiState.watchlistSymbols.size > 1,
                    onToggleFav = { onToggleAssetFav(asset.symbol) },
                    onDelete = { onDeleteAsset(asset.symbol) },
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
    canDelete: Boolean,
    onToggleFav: () -> Unit,
    onDelete: () -> Unit,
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
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(asset.colorHex).copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = asset.baseAsset.take(3),
                    color = Color(asset.colorHex),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1.15f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        asset.baseAsset,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = if (asset.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = null,
                        tint = if (asset.isFavorite) ext.gold else ext.mutedText.copy(alpha = 0.5f),
                        modifier = Modifier.size(17.dp).clickable { onToggleFav() }
                    )
                    if (canDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = ext.bear,
                            modifier = Modifier.size(17.dp).clickable { onDelete() }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.formatCompactUsd(asset.openInterestUsd),
                        color = ext.mutedText,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${if (isOiPos) "▲" else "▼"} ${String.format("%.1f%%", kotlin.math.abs(asset.oiChange24h))}",
                        color = if (isOiPos) ext.bull else ext.bear,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Column(modifier = Modifier.weight(1.1f), horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatPrice(asset.price),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${String.format("%.3f%%", asset.fundingRate * 100)}",
                    color = ext.mutedText,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }

            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isPos) ext.bull else ext.bear)
                    .padding(vertical = 7.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = Formatters.formatPercent(asset.change24h),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun MarketDominanceTab(uiState: CrypTopUiState) {
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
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

        item {
            val isUp = gm.marketCapChange24h >= 0
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(s.globalMarketCap, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = Formatters.formatCompactUsd(gm.totalMarketCapUsd),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                            Text("${s.volume24h}: ${Formatters.formatCompactUsd(gm.totalVolume24hUsd)}", color = ext.mutedText, fontSize = 12.sp)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isUp) ext.bullBg else ext.bearBg
                        ) {
                            Text(
                                text = "${if (isUp) "▲" else "▼"} ${Formatters.formatPercent(gm.marketCapChange24h)}",
                                color = if (isUp) ext.bull else ext.bear,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = ext.subtleBorder)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(s.activeCryptos, color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
                            Text(Formatters.formatInt(gm.activeCryptos), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(s.fearGreed, color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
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

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(s.marketDominanceTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                        DominanceDonutChart(slices = gm.dominance, sizeDp = 185.dp)
                        val btcDom = gm.dominance.firstOrNull()?.percentage ?: 55.0
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("BTC Dom", color = ext.mutedText, fontSize = 11.sp)
                            Text("${String.format("%.1f", btcDom)}%", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                        }
                    }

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
    onSelectCoin: (String) -> Unit,
    onRunBestBuyZone: () -> Unit,
    onRunBestSellZone: () -> Unit
) {
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
    val asset = uiState.assets.find { it.symbol == uiState.selectedSymbol } ?: uiState.assets.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.assets, key = { it.symbol }) { item ->
                    FilterChip(
                        selected = item.symbol == uiState.selectedSymbol,
                        onClick = { onSelectCoin(item.symbol) },
                        label = { Text(item.baseAsset, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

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
                            Column(Modifier.weight(1f)) {
                                Text("${asset.name} (${asset.symbol})", color = ext.mutedText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Formatters.formatPrice(asset.price), fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isPos) ext.bullBg else ext.bearBg
                            ) {
                                Text(
                                    text = Formatters.formatPercent(asset.change24h),
                                    color = if (isPos) ext.bull else ext.bear,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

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
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        CandlestickChartCanvas(
                            klines = uiState.selectedKlines,
                            buyZoneLow = uiState.bestBuyZoneResult?.optimalBuyLow,
                            buyZoneHigh = uiState.bestBuyZoneResult?.optimalBuyHigh,
                            isSellZone = uiState.bestBuyZoneResult?.isSellZone == true,
                            height = 200.dp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onRunBestBuyZone,
                                enabled = !uiState.isAnalyzingBuyZone,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.bull, contentColor = Color(0xFF04140D))
                            ) {
                                if (uiState.isAnalyzingBuyZone) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF04140D))
                                } else {
                                    Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(s.analyzeBestBuyBtn, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Button(
                                onClick = onRunBestSellZone,
                                enabled = !uiState.isAnalyzingBuyZone,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.bear, contentColor = Color.White)
                            ) {
                                if (uiState.isAnalyzingBuyZone) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                } else {
                                    Icon(Icons.Default.TrendingDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(s.analyzeBestSellBtn, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        uiState.bestBuyZoneResult?.let { result ->
            item { BestBuyZoneResultCard(result = result) }
        }

        uiState.orderBook?.let { ob ->
            item { OrderBookCard(orderBook = ob) }
        }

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
                            Text(s.longShortRatio, color = ext.mutedText, fontSize = 12.sp)
                            Text(String.format("%.4f", ls.globalRatio), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))) {
                            Box(Modifier.weight(ls.globalLongPct.toFloat().coerceAtLeast(1f)).fillMaxHeight().background(ext.bull))
                            Box(Modifier.weight(ls.globalShortPct.toFloat().coerceAtLeast(1f)).fillMaxHeight().background(ext.bear))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${s.longPositions} ${String.format("%.2f%%", ls.globalLongPct)}", color = ext.bull, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text("${s.shortPositions} ${String.format("%.2f%%", ls.globalShortPct)}", color = ext.bear, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricMiniCard("Binance", String.format("%.3f", ls.binanceAccountRatio), Modifier.weight(1f))
                            MetricMiniCard(s.whaleAccounts, String.format("%.3f", ls.binanceTopAccountRatio), Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricMiniCard(s.whalePositions, String.format("%.3f", ls.binanceTopPositionRatio), Modifier.weight(1f))
                            MetricMiniCard("OKX", String.format("%.2f", ls.okxAccountRatio), Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${ls.symbol.removeSuffix("USDT")} · ${s.pricePerformance}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
                                            Text(period, color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = Formatters.formatPercent(pct),
                                                color = if (pct >= 0) ext.bull else ext.bear,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                maxLines = 1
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
    val s = LocalAppStrings.current
    val accent = if (result.isSellZone) ext.bear else ext.bull
    val accentBg = if (result.isSellZone) ext.bearBg else ext.bullBg
    val verdictColor = when {
        result.isSellZone && (result.verdict == "VENTA FUERTE" || result.verdict == "ZONA DE DISTRIBUCIÓN") -> ext.bear
        !result.isSellZone && (result.verdict == "COMPRA FUERTE" || result.verdict == "ZONA DE ACUMULACIÓN") -> ext.bull
        else -> ext.gold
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
                Column(Modifier.weight(1f)) {
                    Text(if (result.isSellZone) s.bestSellTitle else s.bestBuyTitle, color = ext.mutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(result.verdict, color = verdictColor, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1)
                }
                Surface(shape = RoundedCornerShape(10.dp), color = verdictColor.copy(alpha = 0.16f)) {
                    Text(
                        text = "${s.confidence} ${result.confidencePct}%",
                        color = verdictColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Surface(shape = RoundedCornerShape(12.dp), color = accentBg, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (result.isSellZone) s.optimalSellZone else s.optimalEntryZone, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${Formatters.formatPrice(result.optimalBuyLow)} — ${Formatters.formatPrice(result.optimalBuyHigh)}",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = "${s.idealEntry}: ${Formatters.formatPrice(result.idealEntry)} · R/R 1:${String.format("%.1f", result.riskRewardRatio)}",
                        color = ext.mutedText,
                        fontSize = 12.sp
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricMiniCard("Stop Loss", Formatters.formatPrice(result.stopLoss), Modifier.weight(1f), ext.bear)
                MetricMiniCard("TP1", Formatters.formatPrice(result.takeProfit1), Modifier.weight(1f), ext.bull)
                MetricMiniCard("TP2", Formatters.formatPrice(result.takeProfit2), Modifier.weight(1f), ext.bull)
            }

            Text(s.multiTfConsensus, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
                            Text(tf.timeframe, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                            Text("RSI ${tf.rsi.toInt()}", color = ext.mutedText, fontSize = 10.sp, maxLines = 1)
                            Text(tf.trend.take(4), color = tfColor, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, maxLines = 1)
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
    val s = LocalAppStrings.current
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(s.orderBookTitle, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${s.buyLabel} ${String.format("%.1f%%", orderBook.buyPressurePct)}",
                    color = if (orderBook.buyPressurePct >= 50f) ext.bull else ext.bear,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
                Box(Modifier.weight(orderBook.buyPressurePct.coerceIn(5f, 95f)).fillMaxHeight().background(ext.bull))
                Box(Modifier.weight((100f - orderBook.buyPressurePct).coerceIn(5f, 95f)).fillMaxHeight().background(ext.bear))
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(s.bidsLabel, color = ext.bull, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
                                Text(Formatters.formatCompactUsd(bid.totalUsd), fontSize = 10.sp, color = ext.mutedText, maxLines = 1)
                                Text(Formatters.formatPrice(bid.price), fontSize = 11.sp, color = ext.bull, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }

                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(s.asksLabel, color = ext.bear, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
                                Text(Formatters.formatPrice(ask.price), fontSize = 11.sp, color = ext.bear, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(Formatters.formatCompactUsd(ask.totalUsd), fontSize = 10.sp, color = ext.mutedText, maxLines = 1)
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
            Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
