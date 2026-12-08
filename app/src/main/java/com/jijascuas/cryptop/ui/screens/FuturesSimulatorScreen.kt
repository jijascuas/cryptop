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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jijascuas.cryptop.ads.AdMobManager
import com.jijascuas.cryptop.data.model.ClosedTrade
import com.jijascuas.cryptop.data.model.PositionSide
import com.jijascuas.cryptop.data.model.SimulatedPosition
import com.jijascuas.cryptop.ui.theme.LocalCrypTopColors
import com.jijascuas.cryptop.util.Formatters
import com.jijascuas.cryptop.viewmodel.CrypTopUiState
import com.jijascuas.cryptop.viewmodel.CrypTopViewModel

@Composable
fun FuturesSimulatorScreen(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    val ext = LocalCrypTopColors.current
    val activity = LocalContext.current as? Activity

    var selectedSymbol by remember { mutableStateOf(uiState.selectedSymbol) }
    var side by remember { mutableStateOf(PositionSide.LONG) }
    var marginText by remember { mutableStateOf("500") }
    var leverage by remember { mutableStateOf(10f) }
    var stopLossText by remember { mutableStateOf("") }
    var takeProfitText by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }

    val asset = uiState.assets.find { it.symbol == selectedSymbol } ?: uiState.assets.firstOrNull()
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
        // Header + Virtual Wallet Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Simulador de Futuros (Demo)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("Dinero virtual · Precios reales en vivo", color = ext.mutedText, fontSize = 11.sp)
                        }
                        IconButton(onClick = { viewModel.resetSimulator() }) {
                            Icon(Icons.Default.RestartAlt, contentDescription = "Reiniciar cartera", tint = ext.gold)
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Patrimonio Total", color = ext.mutedText, fontSize = 11.sp)
                            Text(Formatters.formatPrice(totalEquity), fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("PnL No Realizado", color = ext.mutedText, fontSize = 11.sp)
                            Text(
                                text = "${if (totalUnrealizedPnl >= 0) "+" else ""}${Formatters.formatPrice(totalUnrealizedPnl)}",
                                color = if (totalUnrealizedPnl >= 0) ext.bull else ext.bear,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Disponible: ${Formatters.formatPrice(uiState.simBalanceUsdt)} USDT", color = ext.mutedText, fontSize = 12.sp)
                        Text("En margen: ${Formatters.formatPrice(totalMarginInUse)}", color = ext.mutedText, fontSize = 12.sp)
                    }
                }
            }
        }

        // Toast Banner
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

        // Coin Selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.assets.take(10)) { item ->
                    FilterChip(
                        selected = item.symbol == selectedSymbol,
                        onClick = {
                            selectedSymbol = item.symbol
                            stopLossText = ""
                            takeProfitText = ""
                        },
                        label = { Text("${item.baseAsset} · ${Formatters.formatPrice(item.price)}", fontSize = 12.sp) }
                    )
                }
            }
        }

        // Order Ticket Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Long / Short Toggle
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { side = PositionSide.LONG },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (side == PositionSide.LONG) ext.bull else ext.chipBg,
                                contentColor = if (side == PositionSide.LONG) Color.White else ext.mutedText
                            )
                        ) {
                            Text("Abrir LARGO (Long)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Button(
                            onClick = { side = PositionSide.SHORT },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (side == PositionSide.SHORT) ext.bear else ext.chipBg,
                                contentColor = if (side == PositionSide.SHORT) Color.White else ext.mutedText
                            )
                        ) {
                            Text("Abrir CORTO (Short)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    // Leverage Slider + Quick Chips
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Apalancamiento (Aislado)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("${levInt}x", color = ext.gold, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                    Slider(
                        value = leverage,
                        onValueChange = { leverage = it },
                        valueRange = 1f..100f
                    )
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
                                        color = if (levInt == lv) MaterialTheme.colorScheme.onPrimary else ext.mutedText
                                    )
                                }
                            }
                        }
                    }

                    // Margin Input + Quick % Buttons
                    OutlinedTextField(
                        value = marginText,
                        onValueChange = { marginText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Margen a invertir (USDT)") },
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
                                    Text("$pct%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ext.mutedText)
                                }
                            }
                        }
                    }

                    // Stop Loss & Take Profit Inputs
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stopLossText,
                            onValueChange = { stopLossText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Stop Loss ($)", fontSize = 12.sp) },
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
                            label = { Text("Take Profit ($)", fontSize = 12.sp) },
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

                    // Order Summary
                    Surface(shape = RoundedCornerShape(10.dp), color = ext.cardElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Tamaño de posición", color = ext.mutedText, fontSize = 12.sp)
                                Text("${Formatters.formatCompactUsd(estSize)} (${selectedSymbol.removeSuffix("USDT")})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Precio de entrada (Mercado)", color = ext.mutedText, fontSize = 12.sp)
                                Text(Formatters.formatPrice(markPrice), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Precio de liquidación est.", color = ext.mutedText, fontSize = 12.sp)
                                Text(Formatters.formatPrice(estLiq), color = ext.bear, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    // Execute Button
                    Button(
                        onClick = {
                            val sl = stopLossText.toDoubleOrNull()
                            val tp = takeProfitText.toDoubleOrNull()
                            AdMobManager.showInterstitial(activity) {
                                viewModel.openSimulatedPosition(selectedSymbol, side, marginVal, levInt, sl, tp)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (side == PositionSide.LONG) ext.bull else ext.bear,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (side == PositionSide.LONG) "Confirmar LARGO ${levInt}x" else "Confirmar CORTO ${levInt}x",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        // Toggle Open Positions / History
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "Posiciones Abiertas (${uiState.openPositions.size})",
                    fontWeight = if (!showHistory) FontWeight.Bold else FontWeight.Medium,
                    color = if (!showHistory) MaterialTheme.colorScheme.onBackground else ext.mutedText,
                    modifier = Modifier.clickable { showHistory = false }
                )
                Text(
                    "Historial (${uiState.closedTrades.size})",
                    fontWeight = if (showHistory) FontWeight.Bold else FontWeight.Medium,
                    color = if (showHistory) MaterialTheme.colorScheme.onBackground else ext.mutedText,
                    modifier = Modifier.clickable { showHistory = true }
                )
            }
        }

        if (!showHistory) {
            if (uiState.openPositions.isEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = ext.cardElevated, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No tienes posiciones abiertas. Abre una operación simulada arriba para probar tus estrategias con Stop Loss y Take Profit.",
                            color = ext.mutedText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.openPositions, key = { it.id }) { pos ->
                    val livePrice = uiState.assets.find { it.symbol == pos.symbol }?.price ?: pos.entryPrice
                    OpenPositionCard(
                        pos = pos,
                        markPrice = livePrice,
                        onClose = { viewModel.closeSimulatedPosition(pos.id, "Manual") }
                    )
                }
            }
        } else {
            if (uiState.closedTrades.isEmpty()) {
                item {
                    Text("Aún no hay operaciones cerradas.", color = ext.mutedText, fontSize = 12.sp)
                }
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
                        Text("${pos.side.name} ${pos.leverage}x", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    Text(pos.symbol, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${if (pnl >= 0) "+" else ""}${Formatters.formatPrice(pnl)}",
                        color = pnlColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(Formatters.formatPercent(roe), color = pnlColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Entrada", color = ext.mutedText, fontSize = 10.sp)
                    Text(Formatters.formatPrice(pos.entryPrice), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
                Column {
                    Text("Precio Marca", color = ext.mutedText, fontSize = 10.sp)
                    Text(Formatters.formatPrice(markPrice), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Liquidación", color = ext.mutedText, fontSize = 10.sp)
                    Text(Formatters.formatPrice(pos.liquidationPrice), color = ext.bear, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "SL: ${pos.stopLoss?.let { Formatters.formatPrice(it) } ?: "—"}  |  TP: ${pos.takeProfit?.let { Formatters.formatPrice(it) } ?: "—"}",
                    color = ext.mutedText,
                    fontSize = 11.sp
                )
                OutlinedButton(
                    onClick = onClose,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Cerrar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
            Column {
                Text("${trade.symbol} · ${trade.side.name} ${trade.leverage}x", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Cierre: ${trade.closeReason} · ${Formatters.formatPrice(trade.entryPrice)} → ${Formatters.formatPrice(trade.exitPrice)}", color = ext.mutedText, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${if (trade.realizedPnl >= 0) "+" else ""}${Formatters.formatPrice(trade.realizedPnl)}",
                    color = pnlColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(Formatters.formatPercent(trade.roePct), color = pnlColor, fontSize = 11.sp)
            }
        }
    }
}
