package com.jijascuas.cryptop

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jijascuas.cryptop.ads.AdMobManager
import com.jijascuas.cryptop.ads.TestBannerAd
import com.jijascuas.cryptop.ui.screens.DerivativesHubScreen
import com.jijascuas.cryptop.ui.screens.FuturesSimulatorScreen
import com.jijascuas.cryptop.ui.screens.MarketHubScreen
import com.jijascuas.cryptop.ui.screens.NewsScreen
import com.jijascuas.cryptop.ui.screens.SettingsScreen
import com.jijascuas.cryptop.ui.theme.CrypTopTheme
import com.jijascuas.cryptop.ui.theme.LocalCrypTopColors
import com.jijascuas.cryptop.util.LocalAppStrings
import com.jijascuas.cryptop.util.getAppStrings
import com.jijascuas.cryptop.viewmodel.CrypTopViewModel

private data class NavTab(
    val id: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AdMobManager.preloadInterstitial(this)

        setContent {
            val viewModel: CrypTopViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsState()
            val strings = remember(uiState.languageCode) { getAppStrings(uiState.languageCode) }

            CompositionLocalProvider(LocalAppStrings provides strings) {
                CrypTopTheme(darkTheme = uiState.isDarkTheme) {
                    CrypTopMainScaffold(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun CrypTopMainScaffold(viewModel: CrypTopViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val s = LocalAppStrings.current
    val ext = LocalCrypTopColors.current
    val activity = LocalContext.current as? Activity
    var currentTab by remember { mutableStateOf("market") }

    val tabs = remember(s) {
        listOf(
            NavTab("market", s.navMarket, Icons.Default.CandlestickChart),
            NavTab("derivatives", s.navDerivatives, Icons.Default.WaterDrop),
            NavTab("simulator", s.navFutures, Icons.Default.AccountBalanceWallet),
            NavTab("news", s.navNews, Icons.Default.Newspaper),
            NavTab("settings", s.navSettings, Icons.Default.Settings),
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.cryptop_logo_header),
                        contentDescription = "CrypTop",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(38.dp)
                    )
                }
                HorizontalDivider(color = ext.subtleBorder, thickness = 0.8.dp)
            }
        },
        bottomBar = {
            Column {
                TestBannerAd()
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        val selected = currentTab == tab.id
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentTab != tab.id) {
                                    currentTab = tab.id
                                    AdMobManager.trackNavigationAction(activity)
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                "market" -> MarketHubScreen(uiState = uiState, viewModel = viewModel)
                "derivatives" -> DerivativesHubScreen(uiState = uiState, viewModel = viewModel)
                "simulator" -> FuturesSimulatorScreen(uiState = uiState, viewModel = viewModel)
                "news" -> NewsScreen(uiState = uiState, viewModel = viewModel)
                "settings" -> SettingsScreen(uiState = uiState, viewModel = viewModel)
            }
        }
    }
}
