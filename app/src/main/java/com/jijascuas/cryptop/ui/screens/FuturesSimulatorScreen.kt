package com.jijascuas.cryptop.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jijascuas.cryptop.ads.AdMobManager
import com.jijascuas.cryptop.data.model.ClosedTrade
import com.jijascuas.cryptop.data.model.PositionSide
import com.jijascuas.cryptop.data.model.SimulatedPosition
import com.jijascuas.cryptop.ui.theme.LocalCrypTopColors
import com.jijascuas.cryptop.util.Formatters
import com.jijascuas.cryptop.util.LocalAppStrings
import com.jijascuas.cryptop.viewmodel.CrypTopUiState
import com.jijascuas.cryptop.viewmodel.CrypTopViewModel

@Composable
fun FuturesSimulatorScreen(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
    val activity = LocalContext.current as? Activity

    var selectedSymbol by remember { mutableStateOf(uiState.selectedSymbol) }
    var side by remember { mutableStateOf(PositionSide.LONG) }
    var marginText by remember { mutableStateOf("500") }
    var leverage by remember { mutableStateOf(10f) }
    var stopLossText by remember { mutableStateOf("") }
    var takeProfitText by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }

    val asset = uiState.assets.find { it.symbol == selectedSymbol } ?: uiState.assets.firstOrNull()
    val activeSymbol = asset?.symbol ?: selectedSymbol
    val markPrice = asset?.price ?: 65_000.0

    val totalUnrealizedPnl = uiState.openPositions.sumOf { pos ->
        val p = uiState.assets.find { it.symbol == pos.symbol }?.price ?: pos.entryPrice
        pos.unrealizedPnl(p)
    }
    val totalMarginInUse = uiState.openPositions.sumOf { it.marginUsdt }
    val totalEquity = uiState.simBalanceUsdt + totalMarginInUse + totalUnrealizedPnl

    val marginVal = marginText.toDoubleOrNull() ?: 0.0
    val levInt = leverage.toInt().coerceIn(1, 100)
    val estSize = marginVal * levInt
    val estLiq = if (side == PositionSide.LONG) {
        markPrice * (1.0 - (1.0 / levInt) + 0.005)
    } else {
        markPrice * (1.0 + (1.0 / levInt) - 0.005)
    }.coerceAtLeast(0.0001)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.simTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.simSubtitle, color = ext.mutedText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { viewModel.resetSimulator() }) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, tint = ext.gold)
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(s.totalEquity, color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
                            Text(Formatters.formatPrice(totalEquity), fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, maxLines = 1)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(s.unrealizedPnl, color = ext.mutedText, fontSize = 11.sp, maxLines = 1)
                            Text(
                                text = "${if (totalUnrealizedPnl >= 0) "+" else ""}${Formatters.formatPrice(totalUnrealizedPnl)}",
                                color = if (totalUnrealizedPnl >= 0) ext.bull else ext.bear,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${s.availableLabel}: ${Formatters.formatPrice(uiState.simBalanceUsdt)}", color = ext.mutedText, fontSize = 12.sp, maxLines = 1)
                        Text("${s.inMarginLabel}: ${Formatters.formatPrice(totalMarginInUse)}", color = ext.mutedText, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }

        uiState.simToastMessage?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.gold.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.clearSimToast() }
                ) {
                    Text(msg, color = ext.gold, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.assets, key = { it.symbol }) { item ->
                    FilterChip(
                        selected = item.symbol == activeSymbol,
                        onClick = {
                            selectedSymbol = item.symbol
                            stopLossText = ""
                            takeProfitText = ""
                            AdMobManager.trackNavigationAction(activity)
                        },
                        label = { Text("${item.baseAsset} · ${Formatters.formatPrice(item.price)}", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                    )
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
                    // Long / Short Toggle — FIX: crisp single-line button, zero vertical clipping!
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { side = PositionSide.LONG },
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (side == PositionSide.LONG) ext.bull else ext.chipBg,
                                contentColor = if (side == PositionSide.LONG) Color.White else ext.mutedText
                            )
                        ) {
                            Text(
                                s.openLong,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { side = PositionSide.SHORT },
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (side == PositionSide.SHORT) ext.bear else ext.chipBg,
                                contentColor = if (side == PositionSide.SHORT) Color.White else ext.mutedText
                            )
                        ) {
                            Text(
                                s.openShort,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.leverageIsolated, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("${levInt}x", color = ext.gold, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                    Slider(value = leverage, onValueChange = { leverage = it }, valueRange = 1f..100f)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2, 5, 10, 25, 50, 100).forEach { lv ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (levInt == lv) MaterialTheme.colorScheme.primary else ext.chipBg,
                                modifier = Modifier.weight(1f).clickable { leverage = lv.toFloat() }
                            ) {
                                Box(Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        "${lv}x",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = if (levInt == lv) MaterialTheme.colorScheme.onPrimary else ext.mutedText
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = marginText,
                        onValueChange = { marginText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(s.marginUsdtLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 25, 50, 100).forEach { pct ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ext.chipBg,
                                modifier = Modifier.weight(1f).clickable {
                                    val amt = (uiState.simBalanceUsdt * pct / 100.0)
                                    marginText = String.format("%.0f", amt)
                                }
                            ) {
                                Box(Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                    Text("$pct%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ext.mutedText, maxLines = 1)
                                }
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stopLossText,
                            onValueChange = { stopLossText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Stop Loss ($)", fontSize = 11.sp, maxLines = 1) },
                            placeholder = {
                                val sug = if (side == PositionSide.LONG) markPrice * 0.97 else markPrice * 1.03
                                Text(String.format("%.2f", sug), fontSize = 12.sp)
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = takeProfitText,
                            onValueChange = { takeProfitText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Take Profit ($)", fontSize = 11.sp, maxLines = 1) },
                            placeholder = {
                                val sug = if (side == PositionSide.LONG) markPrice * 1.06 else markPrice * 0.94
                                Text(String.format("%.2f", sug), fontSize = 12.sp)
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    Surface(shape = RoundedCornerShape(10.dp), color = ext.cardElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(s.positionSize, color = ext.mutedText, fontSize = 12.sp)
                                Text("${Formatters.formatCompactUsd(estSize)} (${activeSymbol.removeSuffix("USDT")})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(s.entryPriceMarket, color = ext.mutedText, fontSize = 12.sp)
                                Text(Formatters.formatPrice(markPrice), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(s.estLiqPrice, color = ext.mutedText, fontSize = 12.sp)
                                Text(Formatters.formatPrice(estLiq), color = ext.bear, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val sl = stopLossText.toDoubleOrNull()
                            val tp = takeProfitText.toDoubleOrNull()
                            AdMobManager.showInterstitial(activity) {
                                viewModel.openSimulatedPosition(activeSymbol, side, marginVal, levInt, sl, tp)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (side == PositionSide.LONG) ext.bull else ext.bear,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "${if (side == PositionSide.LONG) s.confirmLong else s.confirmShort} ${levInt}x",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "${s.openPositionsTab} (${uiState.openPositions.size})",
                    fontWeight = if (!showHistory) FontWeight.Bold else FontWeight.Medium,
                    color = if (!showHistory) MaterialTheme.colorScheme.onBackground else ext.mutedText,
                    maxLines = 1,
                    modifier = Modifier.clickable { showHistory = false }
                )
                Text(
                    "${s.historyTab} (${uiState.closedTrades.size})",
                    fontWeight = if (showHistory) FontWeight.Bold else FontWeight.Medium,
                    color = if (showHistory) MaterialTheme.colorScheme.onBackground else ext.mutedText,
                    maxLines = 1,
                    modifier = Modifier.clickable { showHistory = true }
                )
            }
        }

        if (!showHistory) {
            if (uiState.openPositions.isEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = ext.cardElevated, modifier = Modifier.fillMaxWidth()) {
                        Text(s.noOpenPositions, color = ext.mutedText, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                items(uiState.openPositions, key = { it.id }) { pos ->
                    val livePrice = uiState.assets.find { it.symbol == pos.symbol }?.price ?: pos.entryPrice
                    OpenPositionCard(pos = pos, markPrice = livePrice, onClose = { viewModel.closeSimulatedPosition(pos.id, "Manual") })
                }
            }
        } else {
            if (uiState.closedTrades.isEmpty()) {
                item { Text(s.noClosedTrades, color = ext.mutedText, fontSize = 12.sp) }
            } else {
                items(uiState.closedTrades, key = { "${it.id}_${it.closedAtMillis}" }) { trade ->
                    ClosedTradeCard(trade = trade)
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }
}

@Composable
private fun OpenPositionCard(
    pos: SimulatedPosition,
    markPrice: Double,
    onClose: () -> Unit
) {
    val ext = LocalCrypTopColors.current
    val s = LocalAppStrings.current
    val pnl = pos.unrealizedPnl(markPrice)
    val roe = pos.roePercent(markPrice)
    val pnlColor = if (pnl >= 0) ext.bull else ext.bear
    val sideColor = if (pos.side == PositionSide.LONG) ext.bull else ext.bear

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(14.dp))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(sideColor).padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("${pos.side.name} ${pos.leverage}x", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                    }
                    Text(pos.symbol, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${if (pnl >= 0) "+" else ""}${Formatters.formatPrice(pnl)}", color = pnlColor, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
                    Text(Formatters.formatPercent(roe), color = pnlColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(s.entryLabel, color = ext.mutedText, fontSize = 10.sp)
                    Text(Formatters.formatPrice(pos.entryPrice), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
                Column {
                    Text(s.markPriceLabel, color = ext.mutedText, fontSize = 10.sp)
                    Text(Formatters.formatPrice(markPrice), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(s.liquidationLabel, color = ext.mutedText, fontSize = 10.sp)
                    Text(Formatters.formatPrice(pos.liquidationPrice), color = ext.bear, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "SL: ${pos.stopLoss?.let { Formatters.formatPrice(it) } ?: "—"} | TP: ${pos.takeProfit?.let { Formatters.formatPrice(it) } ?: "—"}",
                    color = ext.mutedText,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onClose,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(s.closeBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun ClosedTradeCard(trade: ClosedTrade) {
    val ext = LocalCrypTopColors.current
    val pnlColor = if (trade.realizedPnl >= 0) ext.bull else ext.bear
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("${trade.symbol} · ${trade.side.name} ${trade.leverage}x", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                Text("${trade.closeReason} · ${Formatters.formatPrice(trade.entryPrice)} → ${Formatters.formatPrice(trade.exitPrice)}", color = ext.mutedText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("${if (trade.realizedPnl >= 0) "+" else ""}${Formatters.formatPrice(trade.realizedPnl)}", color = pnlColor, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                Text(Formatters.formatPercent(trade.roePct), color = pnlColor, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}
