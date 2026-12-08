package com.jijascuas.cryptop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jijascuas.cryptop.ui.theme.LocalCrypTopColors
import com.jijascuas.cryptop.viewmodel.CrypTopUiState
import com.jijascuas.cryptop.viewmodel.CrypTopViewModel

@Composable
fun SettingsScreen(
    uiState: CrypTopUiState,
    viewModel: CrypTopViewModel
) {
    val ext = LocalCrypTopColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Ajustes", fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text("Personalización y configuración de CrypTop", color = ext.mutedText, fontSize = 12.sp)
        }

        // Aspecto (Modo Día / Modo Noche — inspired by screenshot 6)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                imageVector = if (uiState.isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                contentDescription = null,
                                tint = ext.gold
                            )
                            Column {
                                Text("Aspecto", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(if (uiState.isDarkTheme) "Modo Noche activo" else "Modo Día activo", color = ext.mutedText, fontSize = 12.sp)
                            }
                        }
                        Switch(
                            checked = uiState.isDarkTheme,
                            onCheckedChange = { viewModel.toggleTheme(it) }
                        )
                    }

                    HorizontalDivider(color = ext.subtleBorder)

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = ext.bull)
                            Column {
                                Text("Idioma", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(if (uiState.languageEs) "Español" else "English", color = ext.mutedText, fontSize = 12.sp)
                            }
                        }
                        TextButton(onClick = { viewModel.toggleLanguage(!uiState.languageEs) }) {
                            Text(if (uiState.languageEs) "Cambiar a EN" else "Switch to ES", fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = ext.subtleBorder)

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, tint = ext.bear)
                            Column {
                                Text("Simulador de Futuros", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Reiniciar cartera virtual a $10,000 USDT", color = ext.mutedText, fontSize = 12.sp)
                            }
                        }
                        TextButton(onClick = { viewModel.resetSimulator() }) {
                            Text("Reiniciar", color = ext.bear, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // System Status Card (Firebase, GitHub 24h Sync, AdMob Test Mode, No Auth / No IAP)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, ext.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = ext.bull)
                        Text("CrypTop v1.0.0 · Nativa Android", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Text("• Proyecto Firebase vinculado: cryptop-jijascuas", fontSize = 12.sp, color = ext.mutedText)
                    Text("• Acceso libre: sin registro de cuenta ni compras dentro de la app.", fontSize = 12.sp, color = ext.mutedText)
                    Text("• Anuncios configurados en modo de prueba oficial (Google AdMob Test IDs).", fontSize = 12.sp, color = ext.mutedText)
                    Text("• Noticias IA sincronizadas automáticamente cada 24h mediante GitHub Actions (github.com/jijascuas).", fontSize = 12.sp, color = ext.mutedText)
                    Text("• Aviso: Los análisis de zona de compra y el simulador son herramientas informativas y educativas, no asesoramiento financiero.", fontSize = 11.sp, color = ext.mutedText)
                }
            }
        }
    }
}
