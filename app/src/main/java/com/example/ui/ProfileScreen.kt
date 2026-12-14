package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.PlayerProfile
import com.example.model.RankCatalog
import com.example.model.RankTier
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun ProfileScreen(
    profile: PlayerProfile,
    onUpdateNickname: (String) -> Unit,
    onUpdateSettings: (Float?, Boolean?, Boolean?, Boolean?) -> Unit,
    onOpenSettings: () -> Unit
) {
    var editingName by remember { mutableStateOf(false) }
    var nameInput by remember(profile.nickname) { mutableStateOf(profile.nickname) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Identity & Nickname
        item {
            Surface(
                color = TacticalSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, TacticalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (editingName) {
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {
                                onUpdateNickname(nameInput)
                                editingName = false
                            }) {
                                Text("ОК")
                            }
                        } else {
                            Column {
                                Text(profile.nickname, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                                Text("Уровень ${profile.level} • ID: ${profile.playerId}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            IconButton(onClick = { editingName = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Изменить ник", tint = TacticalGold)
                            }
                        }
                    }

                    val xpRatio = (profile.xp.toFloat() / profile.xpToNextLevel.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { xpRatio },
                        color = TacticalGold,
                        trackColor = TacticalSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text("XP: ${profile.xp} / ${profile.xpToNextLevel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        // Persistent Ranks (MM & Allies)
        item {
            Text("СОХРАНЯЕМЫЕ ЗВАНИЯ", style = MaterialTheme.typography.labelLarge, color = TacticalGold)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RankProgressCard(
                    title = "Соревновательный (ММ)",
                    mmr = profile.mmMmr,
                    rank = profile.mmRank,
                    modifier = Modifier.weight(1f)
                )
                RankProgressCard(
                    title = "Союзники (2v2)",
                    mmr = profile.alliesMmr,
                    rank = profile.alliesRank,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Career Stats
        item {
            Surface(
                color = TacticalSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, TacticalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("СТАТИСТИКА БОЙЦА", style = MaterialTheme.typography.labelLarge, color = TacticalGold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatCell("K/D", String.format(Locale.US, "%.2f", profile.kdRatio))
                        StatCell("Убийств", "${profile.totalKills}")
                        StatCell("Хедшоты", "${profile.headshotPercent}%")
                        StatCell("Побед", "${profile.matchesWon}/${profile.matchesPlayed}")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatCell("Плэнтов C4", "${profile.bombsPlanted}")
                        StatCell("Дефьюзов C4", "${profile.bombsDefused}")
                        StatCell("Скинов", "${profile.ownedSkins.size}")
                        StatCell("Голда", "${profile.gold} G")
                    }
                }
            }
        }

        // Controls & Audio Settings
        item {
            Surface(
                color = TacticalSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, TacticalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("НАСТРОЙКИ УПРАВЛЕНИЯ", style = MaterialTheme.typography.labelLarge, color = TacticalGold)
                    Text(
                        "Чувствительность прицела: ${String.format(Locale.US, "%.2f", profile.sensitivity)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Slider(
                        value = profile.sensitivity,
                        onValueChange = { onUpdateSettings(it, null, null, null) },
                        valueRange = 0.35f..2.5f,
                        colors = SliderDefaults.colors(thumbColor = TacticalGold, activeTrackColor = TacticalGold)
                    )
                    SettingSwitchRow("Звук выстрелов и бомбы", profile.soundEnabled) {
                        onUpdateSettings(null, it, null, null)
                    }
                    SettingSwitchRow("Вибрация (отдача)", profile.hapticsEnabled) {
                        onUpdateSettings(null, null, it, null)
                    }
                    SettingSwitchRow("Динамический прицел", profile.dynamicCrosshair) {
                        onUpdateSettings(null, null, null, it)
                    }
                    Button(
                        onClick = onOpenSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalGold, contentColor = ObsidianBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("НАСТРОЙКА КНОПОК, ПРИЦЕЛА И ГРАФИКИ")
                    }
                }
            }
        }

        // Match History
        item {
            Text("ИСТОРИЯ МАТЧЕЙ (${profile.history.size})", style = MaterialTheme.typography.labelLarge, color = TacticalGold)
        }
        if (profile.history.isEmpty()) {
            item {
                Text("Сыграйте первый матч в ММ или Союзниках, чтобы увидеть историю!", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
        } else {
            items(profile.history) { h ->
                Surface(
                    color = TacticalSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (h.won) EmeraldOnline.copy(alpha = 0.45f) else DangerRed.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${h.modeName} • ${h.mapName}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("K/D: ${h.kills}/${h.deaths} • Счёт ${h.scoreCt}:${h.scoreT}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (h.won) "ПОБЕДА" else "ПОРАЖЕНИЕ",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (h.won) EmeraldOnline else DangerRed
                            )
                            if (h.mmrDelta != 0) {
                                Text(
                                    text = if (h.mmrDelta > 0) "+${h.mmrDelta} MMR" else "${h.mmrDelta} MMR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (h.mmrDelta > 0) TacticalGold else TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankProgressCard(title: String, mmr: Int, rank: RankTier, modifier: Modifier = Modifier) {
    val next = RankCatalog.nextRank(rank)
    val progress = if (next == null) 1f else {
        ((mmr - rank.minMmr).toFloat() / (next.minMmr - rank.minMmr).coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    Surface(
        color = TacticalSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, rank.primaryColor.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
            RankEmblem(rank = rank, size = 38.dp, showLabel = true)
            LinearProgressIndicator(
                progress = { progress },
                color = rank.accentColor,
                trackColor = TacticalSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Text(
                text = if (next != null) "$mmr / ${next.minMmr} MMR" else "MAX RANK ($mmr)",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = TacticalGold)
        )
    }
}
