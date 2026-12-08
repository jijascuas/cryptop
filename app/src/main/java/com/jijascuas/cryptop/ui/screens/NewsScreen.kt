package com.jijascuas.cryptop.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jijascuas.cryptop.data.model.NewsArticle
import com.jijascuas.cryptop.ui.theme.LocalCrypTopColors
import com.jijascuas.cryptop.viewmodel.CrypTopUiState
import com.jijascuas.cryptop.viewmodel.CrypTopViewModel

/**
 * Categorized AI Crypto News Screen.
 * Automatically refreshed every 24h via GitHub Actions (github.com/jijascuas/cryptop).
 */
@Composable
fun NewsScreen(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    val ext = LocalCrypTopColors.current
    val feed = uiState.newsFeed
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Noticias Cripto · IA", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("Actualización automática cada 24h vía GitHub", color = ext.mutedText, fontSize = 11.sp)
            }
            Surface(shape = RoundedCornerShape(8.dp), color = ext.bullBg) {
                Text(
                    feed?.marketMood ?: "EN VIVO",
                    color = ext.bull,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        if (feed == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }

        // Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(feed.categories) { cat ->
                FilterChip(
                    selected = uiState.selectedNewsCategory == cat,
                    onClick = { viewModel.selectNewsCategory(cat) },
                    label = { Text(cat, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
                )
            }
        }

        val visibleArticles = if (uiState.selectedNewsCategory == "Todas") {
            feed.articles
        } else {
            feed.articles.filter { it.category.equals(uiState.selectedNewsCategory, ignoreCase = true) }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // AI Daily Executive Brief Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.2.dp, ext.gold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ext.gold, modifier = Modifier.size(18.dp))
                            Text("Resumen IA de los Eventos Más Relevantes", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Text(
                            text = feed.dailyBrief,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 19.sp
                        )
                        Text(
                            text = "Fuentes verificadas: The Block · CoinDesk · Cointelegraph · Decrypt · Bitcoin Magazine",
                            fontSize = 10.sp,
                            color = ext.mutedText
                        )
                    }
                }
            }

            if (visibleArticles.isEmpty()) {
                item {
                    Text(
                        "No hay noticias en la categoría '${uiState.selectedNewsCategory}' en este ciclo.",
                        color = ext.mutedText,
                        fontSize = 13.sp
                    )
                }
            } else {
                items(visibleArticles, key = { it.id }) { article ->
                    NewsArticleCard(
                        article = article,
                        onOpen = {
                            if (article.url.startsWith("http")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.url)))
                                }
                            }
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun NewsArticleCard(
    article: NewsArticle,
    onOpen: () -> Unit
) {
    val ext = LocalCrypTopColors.current
    val sentColor = when (article.sentiment.uppercase()) {
        "BULLISH" -> ext.bull
        "BEARISH" -> ext.bear
        else -> ext.gold
    }
    val badgeColor = runCatching { Color(android.graphics.Color.parseColor(article.sourceColor)) }
        .getOrDefault(ext.gold)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ext.subtleBorder, RoundedCornerShape(14.dp))
            .clickable { onOpen() }
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(badgeColor))
                    Text(article.source, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ext.mutedText)
                    Text("· ${article.publishedAt}", fontSize = 11.sp, color = ext.mutedText)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = RoundedCornerShape(6.dp), color = ext.chipBg) {
                        Text(article.category, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                    }
                    Surface(shape = RoundedCornerShape(6.dp), color = sentColor.copy(alpha = 0.16f)) {
                        Text(
                            text = when (article.sentiment.uppercase()) {
                                "BULLISH" -> "ALCISTA"
                                "BEARISH" -> "BAJISTA"
                                else -> "NEUTRAL"
                            },
                            color = sentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(article.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp)
            Text(article.summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Impacto: ${article.impact}", fontSize = 11.sp, color = ext.mutedText, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Leer fuente", fontSize = 11.sp, color = ext.bull, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = ext.bull, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}
