package com.jijascuas.cryptop.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jijascuas.cryptop.data.model.HeatmapBlock
import com.jijascuas.cryptop.ui.components.LiquidationHistoryChart
import com.jijascuas.cryptop.ui.components.OpenInterestChart
import com.jijascuas.cryptop.ui.components.WhalesVsRetailChart
import com.jijascuas.cryptop.ui.theme.LocalCrypTopColors
import com.jijascuas.cryptop.util.Formatters
import com.jijascuas.cryptop.viewmodel.CrypTopUiState
import com.jijascuas.cryptop.viewmodel.CrypTopViewModel

/**
 * CoinGlass-style Derivatives & Analytics Hub:
 * 0 = Liquidaciones (Table, Heatmap, 90d History, Top Events)
 * 1 = Open Interest & Vol/OI
 * 2 = Ballenas (Whales vs Retail L/S Ratio + Live Whale Trades)
 */
@Composable
fun DerivativesHubScreen(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    var activeTab by remember { mutableStateOf(0) }
    val ext = LocalCrypTopColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Sub-tabs matching CoinGlass header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Liquidaciones", "Open Interest", "Ballenas").forEachIndexed { idx, label ->
                val selected = activeTab == idx
                Text(
                    text = label,
                    fontSize = if (selected) 19.sp else 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onBackground else ext.mutedText,
                    modifier = Modifier.clickable { activeTab = idx }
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
    val liq = uiState.liquidations
    var heatmapByExchange by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Asset Filter Pills (Total, BTC, ETH, SOL)
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Total", "BTC", "ETH", "SOL").forEach { filter ->
                    val active = uiState.liquidationFilter == filter
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) MaterialTheme.colorScheme.primary else ext.chipBg,
                        modifier = Modifier.clickable { viewModel.selectLiquidationFilter(filter) }
                    ) {
                        Text(
                            text = filter,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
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

        // Liquidaciones Totales Table (1h, 4h, 12h, 24h)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Liquidaciones Totales", fontWeight = FontWeight.Bold, fontSize = 17.sp)

                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Text("Hora", color = ext.mutedText, fontSize = 11.sp, modifier = Modifier.weight(0.65f))
                        Text("Total", color = ext.mutedText, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        Text("Largos", color = ext.mutedText, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        Text("Cortos", color = ext.mutedText, fontSize = 11.sp, modifier = Modifier.weight(1f))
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
                                Text(row.label, color = ext.mutedText, fontSize = 13.sp, modifier = Modifier.weight(0.65f))
                                Text(Formatters.formatCompactUsd(row.totalUsd), fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text(Formatters.formatCompactUsd(row.longsUsd), color = ext.bull, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text(Formatters.formatCompactUsd(row.shortsUsd), color = ext.bear, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "• En las últimas 24 horas, más de ${Formatters.formatInt(liq.tradersLiquidated24h)} comerciantes fueron liquidados, con un total de ${Formatters.formatCompactUsd(liq.total24hUsd)}.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "• La orden de liquidación más grande ocurrió en ${liq.largestExchange} - ${liq.largestPair} por un valor de ${Formatters.formatCompactUsd(liq.largestOrderUsd)}.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // Mapa de Calor de Liquidaciones (Intercambios / Activo)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mapa de calor (24h)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ext.chipBg)
                                .padding(3.dp)
                        ) {
                            listOf(true to "Intercambios", false to "Activo").forEach { (isExch, title) ->
                                val active = heatmapByExchange == isExch
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) MaterialTheme.colorScheme.surface else Color.Transparent)
                                        .clickable { heatmapByExchange = isExch }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = title,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        color = if (active) MaterialTheme.colorScheme.onSurface else ext.mutedText
                                    )
                                }
                            }
                        }
                    }

                    val blocks = if (heatmapByExchange) liq.exchangeHeatmap else liq.assetHeatmap
                    LiquidationTreemapGrid(blocks = blocks)
                }
            }
        }

        // Historial de Liquidaciones (Chart)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Historial de liquidaciones", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("45d", color = ext.mutedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    LiquidationHistoryChart(points = liq.history90d, height = 195.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        LegendDot(ext.bull, "Largos")
                        LegendDot(ext.bear, "Cortos")
                        LegendDot(MaterialTheme.colorScheme.onSurface, "Precio BTC")
                    }
                }
            }
        }

        // Top Eventos Históricos de Liquidación
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Top eventos de liquidación", fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
                                Text(ev.date, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(ev.description, color = ext.mutedText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(0.8f), horizontalAlignment = Alignment.End) {
                                Text(Formatters.formatCompactUsd(ev.amountUsd), fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
    val top = blocks[0]
    val row2Left = blocks[1]
    val row2Right = blocks[2]
    val row3Left = blocks[3]
    val row3Mid = blocks[4]
    val row3Right = blocks[5]

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HeatmapTile(top, Modifier.fillMaxWidth().height(98.dp), 20.sp, ext.bull, ext.bear)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HeatmapTile(row2Left, Modifier.weight(1.1f).height(88.dp), 16.sp, ext.bull, ext.bear)
            HeatmapTile(row2Right, Modifier.weight(0.9f).height(88.dp), 16.sp, ext.bull, ext.bear)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HeatmapTile(row3Left, Modifier.weight(1f).height(80.dp), 14.sp, ext.bull, ext.bear)
            HeatmapTile(row3Mid, Modifier.weight(0.85f).height(80.dp), 13.sp, ext.bull, ext.bear)
            HeatmapTile(row3Right, Modifier.weight(0.75f).height(80.dp), 12.sp, ext.bull, ext.bear)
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
            Text(block.label, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = titleSize, maxLines = 1)
            Text(Formatters.formatCompactUsd(block.amountUsd), color = Color.White.copy(alpha = 0.95f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun OpenInterestSubTab(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    val ext = LocalCrypTopColors.current
    val oi = uiState.openInterest

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.assets.take(6)) { asset ->
                    FilterChip(
                        selected = asset.symbol == uiState.selectedSymbol,
                        onClick = { viewModel.selectAsset(asset.symbol) },
                        label = { Text(asset.baseAsset, fontWeight = FontWeight.Bold) }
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

        // Open Interest Total Card (matching CoinGlass screenshot 12)
        item {
            val base = oi.symbol.removeSuffix("USDT")
            val isPos = oi.oiChange24hPct >= 0
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("$base Open Interest total", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Valor OI", color = ext.mutedText, fontSize = 11.sp)
                            Text(Formatters.formatCompactUsd(oi.totalOiUsd), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Cantidad ($base)", color = ext.mutedText, fontSize = 11.sp)
                            Text(Formatters.formatCompactNumber(oi.totalOiCoins), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Var. 24h", color = ext.mutedText, fontSize = 11.sp)
                            Text(
                                Formatters.formatPercent(oi.oiChange24hPct),
                                color = if (isPos) ext.bull else ext.bear,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Precio: ${Formatters.formatPrice(oi.currentPrice)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Binance OI: ${Formatters.formatCompactNumber(oi.binanceOiCoins)} $base", fontSize = 12.sp, color = ext.bull, fontWeight = FontWeight.SemiBold)
                    }

                    OpenInterestChart(
                        oiValues = oi.oiSeries.map { it.second },
                        prices = oi.priceSeries,
                        height = 195.dp
                    )
                }
            }
        }

        // Futures Volume / OI Ratio 24h Card (matching CoinGlass screenshot 11)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Volumen de futuros / OI de 24h", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Ratio ${String.format("%.2f", oi.futuresVolOiRatio)}", color = ext.bull, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    OpenInterestChart(
                        oiValues = oi.volOiSeries,
                        prices = oi.priceSeries,
                        height = 175.dp
                    )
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
    val whale = uiState.whaleData
    var combinePrice by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.assets.take(6)) { asset ->
                    FilterChip(
                        selected = asset.symbol == uiState.selectedSymbol,
                        onClick = { viewModel.selectAsset(asset.symbol) },
                        label = { Text(asset.baseAsset, fontWeight = FontWeight.Bold) }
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

        // Whales vs Retail Chart Card (matching CoinGlass screenshots 9, 10, 13)
        item {
            val base = whale.symbol.removeSuffix("USDT")
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("$base Ballenas vs. Minoristas", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Binance · 4h · Precio ${Formatters.formatPrice(whale.currentPrice)}", color = ext.mutedText, fontSize = 12.sp)
                        }
                        Row(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(ext.chipBg).padding(3.dp)
                        ) {
                            listOf(false to "Dividir", true to "Combinar").forEach { (comb, lbl) ->
                                val active = combinePrice == comb
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) MaterialTheme.colorScheme.surface else Color.Transparent)
                                        .clickable { combinePrice = comb }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(lbl, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricMiniCard("Cuentas Ballena", String.format("%.2f", whale.latestWhaleRatio), Modifier.weight(1f), ext.whaleTeal)
                        MetricMiniCard("Todas Cuentas", String.format("%.2f", whale.latestAllRatio), Modifier.weight(1f))
                        MetricMiniCard("Pos. Ballena", String.format("%.2f", whale.latestWhalePositionRatio), Modifier.weight(1f), ext.bull)
                    }

                    WhalesVsRetailChart(points = whale.points, showCombined = combinePrice, height = 195.dp)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        LegendDot(ext.whaleTeal, "Cuenta Ballena")
                        LegendDot(ext.mutedText, "Minoristas")
                        if (combinePrice) LegendDot(MaterialTheme.colorScheme.onSurface, "Precio")
                    }
                }
            }
        }

        // Live Whale Alerts Feed
        item {
            Text("Rastreador de Órdenes Ballena (En Vivo)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
                                text = if (alert.isBuy) "COMPRA" else "VENTA",
                                color = if (alert.isBuy) ext.bull else ext.bear,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "${Formatters.formatCompactUsd(alert.amountUsd)} · ${alert.symbol}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${alert.exchange} · ${String.format("%.2f", alert.quantity)} ${alert.symbol}",
                                color = ext.mutedText,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Formatters.formatPrice(alert.price), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(alert.timeLabel, color = ext.mutedText, fontSize = 10.sp)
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
        Text(label, fontSize = 11.sp, color = LocalCrypTopColors.current.mutedText)
    }
}
