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
import com.jijascuas.cryptop.data.model.HeatmapBlock
import com.jijascuas.cryptop.ui.components.LiquidationHistoryChart
import com.jijascuas.cryptop.ui.components.OpenInterestChart
import com.jijascuas.cryptop.ui.components.WhalesVsRetailChart
import com.jijascuas.cryptop.ui.theme.LocalCrypTopColors
import com.jijascuas.cryptop.util.Formatters
import com.jijascuas.cryptop.util.LocalAppStrings
import com.jijascuas.cryptop.viewmodel.CrypTopUiState
import com.jijascuas.cryptop.viewmodel.CrypTopViewModel

@Composable
fun DerivativesHubScreen(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    var activeTab by remember { mutableStateOf(0) }
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
    val activity = LocalContext.current as? Activity

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(listOf(0 to s.tabLiquidations, 1 to s.tabOpenInterest, 2 to s.tabWhales)) { (idx, label) ->
                val selected = activeTab == idx
                Text(
                    text = label,
                    fontSize = if (selected) 18.sp else 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onBackground else ext.mutedText,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clickable {
                        if (activeTab != idx) {
                            activeTab = idx
                            AdMobManager.trackNavigationAction(activity)
                        }
                    }
                )
            }
        }

        when (activeTab) {
            0 -> LiquidationsSubTab(uiState = uiState, viewModel = viewModel)
            1 -> OpenInterestSubTab(uiState = uiState, viewModel = viewModel)
            2 -> WhaleTrackerSubTab(uiState = uiState, viewModel = viewModel)
        }
    }
}

@Composable
private fun LiquidationsSubTab(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
    val activity = LocalContext.current as? Activity
    val liq = uiState.liquidations
    var heatmapByExchange by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val filterOptions = remember(uiState.watchlistSymbols) {
                listOf("Total") + uiState.watchlistSymbols
                    .map { it.removeSuffix("USDT") }
                    .distinct()
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filterOptions, key = { it }) { filter ->
                    val active = uiState.liquidationFilter == filter
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) MaterialTheme.colorScheme.primary else ext.chipBg,
                        modifier = Modifier.clickable {
                            viewModel.selectLiquidationFilter(filter)
                            AdMobManager.trackNavigationAction(activity)
                        }
                    ) {
                        Text(
                            text = filter,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        if (liq == null) {
            item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@LazyColumn
        }

        // Liquidaciones Totales Table
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.totalLiquidations, fontWeight = FontWeight.Bold, fontSize = 16.sp)

                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text(s.colTime, color = ext.mutedText, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(0.65f))
                        Text(s.colTotal, color = ext.mutedText, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(s.colLongs, color = ext.mutedText, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(s.colShorts, color = ext.mutedText, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    }

                    liq.intervals.forEach { row ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ext.cardElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(row.label, color = ext.mutedText, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(0.65f))
                                Text(Formatters.formatCompactUsd(row.totalUsd), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                                Text(Formatters.formatCompactUsd(row.longsUsd), color = ext.bull, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                                Text(Formatters.formatCompactUsd(row.shortsUsd), color = ext.bear, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Text(
                        text = "• 24h: ${Formatters.formatInt(liq.tradersLiquidated24h)} traders · ${Formatters.formatCompactUsd(liq.total24hUsd)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Max: ${liq.largestExchange} (${liq.largestPair}) · ${Formatters.formatCompactUsd(liq.largestOrderUsd)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Mapa de Calor de Liquidaciones — FIX: stacked title + full-width segmented toggle (no squeezing!)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(s.heatmap24h, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.chipBg)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(true to s.exchanges, false to s.assetLabel).forEach { (isExch, title) ->
                            val active = heatmapByExchange == isExch
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) MaterialTheme.colorScheme.surface else Color.Transparent)
                                    .clickable { heatmapByExchange = isExch }
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MaterialTheme.colorScheme.onSurface else ext.mutedText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    val blocks = if (heatmapByExchange) liq.exchangeHeatmap else liq.assetHeatmap
                    LiquidationTreemapGrid(blocks = blocks)
                }
            }
        }

        // Historial de Liquidaciones
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.liquidationHistory, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("45d", color = ext.mutedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    LiquidationHistoryChart(points = liq.history90d, height = 195.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        LegendDot(ext.bull, s.colLongs)
                        LegendDot(ext.bear, s.colShorts)
                        LegendDot(
                            MaterialTheme.colorScheme.onSurface,
                            if (uiState.liquidationFilter == "Total") "BTC" else uiState.liquidationFilter
                        )
                    }
                }
            }
        }

        // Top Eventos Históricos
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(s.topLiqEvents, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    liq.topEvents.forEach { ev ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (ev.rank == 1) MaterialTheme.colorScheme.onSurface else ext.chipBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${ev.rank}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (ev.rank == 1) MaterialTheme.colorScheme.surface else ext.mutedText
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1.3f)) {
                                Text(ev.date, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                Text(ev.description, color = ext.mutedText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(0.8f), horizontalAlignment = Alignment.End) {
                                Text(Formatters.formatCompactUsd(ev.amountUsd), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { ev.ratio },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    color = ext.mutedText,
                                    trackColor = ext.chipBg
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }
}

@Composable
private fun LiquidationTreemapGrid(blocks: List<HeatmapBlock>) {
    val ext = LocalCrypTopColors.current
    if (blocks.size < 6) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HeatmapTile(blocks[0], Modifier.fillMaxWidth().height(98.dp), 20.sp, ext.bull, ext.bear)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HeatmapTile(blocks[1], Modifier.weight(1.1f).height(88.dp), 16.sp, ext.bull, ext.bear)
            HeatmapTile(blocks[2], Modifier.weight(0.9f).height(88.dp), 16.sp, ext.bull, ext.bear)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HeatmapTile(blocks[3], Modifier.weight(1f).height(80.dp), 14.sp, ext.bull, ext.bear)
            HeatmapTile(blocks[4], Modifier.weight(0.85f).height(80.dp), 13.sp, ext.bull, ext.bear)
            HeatmapTile(blocks[5], Modifier.weight(0.75f).height(80.dp), 12.sp, ext.bull, ext.bear)
        }
    }
}

@Composable
private fun HeatmapTile(
    block: HeatmapBlock,
    modifier: Modifier,
    titleSize: androidx.compose.ui.unit.TextUnit,
    bull: Color,
    bear: Color
) {
    val bg = if (block.isBullishColor) bull.copy(alpha = 0.85f) else bear.copy(alpha = 0.88f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(block.label, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = titleSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Formatters.formatCompactUsd(block.amountUsd), color = Color.White.copy(alpha = 0.95f), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun OpenInterestSubTab(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
    val activity = LocalContext.current as? Activity
    val oi = uiState.openInterest

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.assets, key = { it.symbol }) { asset ->
                    FilterChip(
                        selected = asset.symbol == uiState.selectedSymbol,
                        onClick = {
                            viewModel.selectAsset(asset.symbol)
                            AdMobManager.trackNavigationAction(activity)
                        },
                        label = { Text(asset.baseAsset, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        if (oi == null) {
            item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@LazyColumn
        }

        item {
            val base = oi.symbol.removeSuffix("USDT")
            val isPos = oi.oiChange24hPct >= 0
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("$base · ${s.openInterestTotal}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(s.oiValue, color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
                            Text(Formatters.formatCompactUsd(oi.totalOiUsd), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1)
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${s.oiAmount} ($base)", color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
                            Text(Formatters.formatCompactNumber(oi.totalOiCoins), fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                        }
                        Column(Modifier.weight(0.8f), horizontalAlignment = Alignment.End) {
                            Text(s.var24h, color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
                            Text(
                                Formatters.formatPercent(oi.oiChange24hPct),
                                color = if (isPos) ext.bull else ext.bear,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${s.colPrice}: ${Formatters.formatPrice(oi.currentPrice)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Binance: ${Formatters.formatCompactNumber(oi.binanceOiCoins)} $base", fontSize = 12.sp, color = ext.bull, fontWeight = FontWeight.SemiBold)
                    }

                    OpenInterestChart(oiValues = oi.oiSeries.map { it.second }, prices = oi.priceSeries, height = 195.dp)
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.futuresVolOi, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Ratio ${String.format("%.2f", oi.futuresVolOiRatio)}", color = ext.bull, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
                    }
                    OpenInterestChart(oiValues = oi.volOiSeries, prices = oi.priceSeries, height = 175.dp)
                }
            }
        }
    }
}

@Composable
private fun WhaleTrackerSubTab(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
    val activity = LocalContext.current as? Activity
    val whale = uiState.whaleData
    var combinePrice by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.assets, key = { it.symbol }) { asset ->
                    FilterChip(
                        selected = asset.symbol == uiState.selectedSymbol,
                        onClick = {
                            viewModel.selectAsset(asset.symbol)
                            AdMobManager.trackNavigationAction(activity)
                        },
                        label = { Text(asset.baseAsset, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        if (whale == null) {
            item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@LazyColumn
        }

        // Whales vs Retail Chart Card — FIX: stacked title + full-width Split/Combine toggle (no vertical wrapping!)
        item {
            val base = whale.symbol.removeSuffix("USDT")
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text("$base · ${s.whalesVsRetail}", fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Binance · 4h · ${Formatters.formatPrice(whale.currentPrice)}", color = ext.mutedText, fontSize = 12.sp)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.chipBg)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(false to s.splitLabel, true to s.combineLabel).forEach { (comb, lbl) ->
                            val active = combinePrice == comb
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) MaterialTheme.colorScheme.surface else Color.Transparent)
                                    .clickable { combinePrice = comb }
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MaterialTheme.colorScheme.onSurface else ext.mutedText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricMiniCard(s.whaleAccounts, String.format("%.2f", whale.latestWhaleRatio), Modifier.weight(1f), ext.whaleTeal)
                        MetricMiniCard(s.allAccounts, String.format("%.2f", whale.latestAllRatio), Modifier.weight(1f))
                        MetricMiniCard(s.whalePositions, String.format("%.2f", whale.latestWhalePositionRatio), Modifier.weight(1f), ext.bull)
                    }

                    WhalesVsRetailChart(points = whale.points, showCombined = combinePrice, height = 195.dp)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        LegendDot(ext.whaleTeal, s.whaleAccounts)
                        LegendDot(ext.mutedText, s.retailLabel)
                        if (combinePrice) LegendDot(MaterialTheme.colorScheme.onSurface, s.colPrice)
                    }
                }
            }
        }

        item {
            Text(s.whaleTrackerLive, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        items(whale.liveAlerts, key = { it.id }) { alert ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (alert.isBuy) ext.bullBg else ext.bearBg
                        ) {
                            Text(
                                text = if (alert.isBuy) s.buyBadge else s.sellBadge,
                                color = if (alert.isBuy) ext.bull else ext.bear,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${Formatters.formatCompactUsd(alert.amountUsd)} · ${alert.symbol}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${alert.exchange} · ${String.format("%.2f", alert.quantity)} ${alert.symbol}",
                                color = ext.mutedText,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Formatters.formatPrice(alert.price), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                        Text(alert.timeLabel, color = ext.mutedText, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.sp, color = LocalCrypTopColors.current.mutedText, maxLines = 1, softWrap = false)
    }
}
