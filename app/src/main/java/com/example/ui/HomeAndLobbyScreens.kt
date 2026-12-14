package com.example.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.Weapon3DInspectView
import com.example.model.*
import com.example.network.LobbyRoomState
import com.example.ui.theme.*

@Composable
fun TopProfileBar(
    profile: PlayerProfile,
    onRankClick: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = TacticalSurface,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable { onRankClick() }
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.linearGradient(listOf(TacticalGold, TerroristAmber))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${profile.level}",
                        style = MaterialTheme.typography.titleLarge,
                        color = ObsidianBg,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.nickname,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "MM: ${profile.mmRank.nameRu} (${profile.mmMmr})",
                        style = MaterialTheme.typography.labelSmall,
                        color = profile.mmRank.accentColor,
                        maxLines = 1
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                CurrencyPill(
                    amount = profile.silver.toString(),
                    color = SilverCurrency,
                    label = "S"
                )
                CurrencyPill(
                    amount = profile.gold.toString(),
                    color = GoldCurrency,
                    label = "G"
                )
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TacticalSurfaceVariant)
                        .testTag("top_settings_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки", tint = TacticalGold, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun CurrencyPill(amount: String, color: Color, label: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(TacticalSurfaceVariant)
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = ObsidianBg)
        }
        Text(
            text = amount,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary
        )
    }
}

@Composable
fun HomePlayScreen(
    profile: PlayerProfile,
    selectedMode: GameMode,
    selectedMap: GameMapId,
    selectedDifficulty: BotDifficulty,
    selectedSide: TeamSide,
    onSelectMode: (GameMode) -> Unit,
    onSelectMap: (GameMapId) -> Unit,
    onSelectDifficulty: (BotDifficulty) -> Unit,
    onSelectSide: (TeamSide) -> Unit,
    onStartSoloMatch: () -> Unit,
    onOpenLanLobby: () -> Unit
) {
    val featuredWeaponId = if (selectedSide == TeamSide.CT) "m4" else "akr"
    val featuredWeapon = WeaponCatalog.weaponById(featuredWeaponId)
    val equippedSkinId = profile.equippedSkins[featuredWeaponId]
    val featuredSkin = if (equippedSkinId != null) WeaponCatalog.skinById(equippedSkinId) else WeaponCatalog.defaultSkinForWeapon(featuredWeaponId)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner + 3D Showcase
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, TacticalBorder, RoundedCornerShape(14.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_tactical_1797242901561),
                    contentDescription = "StrikeOps 2 Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    ObsidianBg.copy(alpha = 0.92f),
                                    ObsidianBg.copy(alpha = 0.55f),
                                    ObsidianBg.copy(alpha = 0.25f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1.1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "STRIKEOPS 2",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TacticalGold
                        )
                        Text(
                            text = "Тактический FPS • 3D модели и физика",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RankEmblem(rank = profile.mmRank, size = 34.dp, showLabel = true)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SideChoiceChip(
                                label = "CT",
                                selected = selectedSide == TeamSide.CT,
                                accent = CtCyan,
                                onClick = { onSelectSide(TeamSide.CT) }
                            )
                            SideChoiceChip(
                                label = "T",
                                selected = selectedSide == TeamSide.T,
                                accent = TerroristCrimson,
                                onClick = { onSelectSide(TeamSide.T) }
                            )
                            SideChoiceChip(
                                label = "Набл.",
                                selected = selectedSide == TeamSide.SPECTATOR,
                                accent = TacticalGold,
                                onClick = { onSelectSide(TeamSide.SPECTATOR) }
                            )
                        }
                    }

                    // Live interactive 3D weapon preview right in menu
                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Weapon3DInspectView(
                            weapon = featuredWeapon,
                            skin = featuredSkin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, featuredSkin.rarity.color.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${featuredWeapon.name} | ${featuredSkin.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = featuredSkin.rarity.color,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Primary Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartSoloMatch,
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalGold, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(54.dp)
                        .testTag("play_bots_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("В БОЙ", style = MaterialTheme.typography.titleLarge)
                }
                OutlinedButton(
                    onClick = onOpenLanLobby,
                    border = BorderStroke(1.5.dp, CtCyan),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CtCyan),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("open_lan_lobby_button")
                ) {
                    Icon(Icons.Default.Wifi, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("WI-FI ЛОББИ", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Game Mode Selector
        item {
            Text(
                text = "РЕЖИМ ИГРЫ",
                style = MaterialTheme.typography.labelLarge,
                color = TacticalGold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GameMode.entries.forEach { mode ->
                    val isSelected = mode == selectedMode
                    Surface(
                        color = if (isSelected) TacticalSurfaceVariant else TacticalSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isSelected) TacticalGold else TacticalBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMode(mode) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(mode.titleRu, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    if (mode.isRanked) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(TacticalGold.copy(alpha = 0.2f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("ЗВАНИЕ", style = MaterialTheme.typography.labelSmall, color = TacticalGold)
                                        }
                                    }
                                }
                                Text(mode.subtitleRu, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectMode(mode) },
                                colors = RadioButtonDefaults.colors(selectedColor = TacticalGold)
                            )
                        }
                    }
                }
            }
        }

        // Map Selector
        item {
            Text(
                text = "КАРТА",
                style = MaterialTheme.typography.labelLarge,
                color = TacticalGold
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(GameMapId.entries) { mapId ->
                    val isSelected = mapId == selectedMap
                    val resId = when (mapId) {
                        GameMapId.SANDSTONE -> R.drawable.img_map_sandstone_1797242904220
                        GameMapId.PROVINCE -> R.drawable.img_map_province_1797242904384
                        GameMapId.RUST -> R.drawable.img_map_rust_1797242918963
                    }
                    Box(
                        modifier = Modifier
                            .width(210.dp)
                            .height(115.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) TacticalGold else TacticalBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectMap(mapId) }
                    ) {
                        Image(
                            painter = painterResource(id = resId),
                            contentDescription = mapId.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.92f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = mapId.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = if (isSelected) TacticalGold else TextPrimary
                            )
                            Text(
                                text = mapId.subtitleRu,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Bot AI Difficulty
        item {
            Text(
                text = "ИНТЕЛЛЕКТ БОТОВ",
                style = MaterialTheme.typography.labelLarge,
                color = TacticalGold
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BotDifficulty.entries) { diff ->
                    val isSelected = diff == selectedDifficulty
                    Surface(
                        color = if (isSelected) TacticalGold.copy(alpha = 0.16f) else TacticalSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isSelected) TacticalGold else TacticalBorder),
                        modifier = Modifier.clickable { onSelectDifficulty(diff) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = diff.titleRu,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) TacticalGold else TextPrimary
                            )
                            Text(
                                text = diff.descRu,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SideChoiceChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.25f) else TacticalSurface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (selected) accent else TacticalBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accent else TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun LanLobbyScreen(
    profile: PlayerProfile,
    lobbyState: LobbyRoomState,
    discoveredLobbies: List<DiscoveredLobby>,
    selectedMode: GameMode,
    selectedMap: GameMapId,
    selectedDifficulty: BotDifficulty,
    localIp: String,
    onCreateLobby: () -> Unit,
    onJoinIp: (String) -> Unit,
    onSwitchTeam: (TeamSide) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectMap: (GameMapId) -> Unit,
    onSelectDifficulty: (BotDifficulty) -> Unit,
    onStartMatch: () -> Unit,
    onLeaveLobby: () -> Unit
) {
    var manualIp by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = TacticalSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CtCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ЛОКАЛЬНАЯ СЕТЬ (WI-FI / ХОТ-СПОТ)",
                            style = MaterialTheme.typography.titleMedium,
                            color = CtCyan
                        )
                        Text(
                            text = "Ваш IP: $localIp • Играйте в одной команде или друг против друга",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Default.WifiTethering, contentDescription = null, tint = CtCyan)
                }
            }
        }

        if (!lobbyState.isConnected) {
            item {
                Button(
                    onClick = onCreateLobby,
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalGold, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("create_lan_lobby_button")
                ) {
                    Icon(Icons.Default.AddCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("СОЗДАТЬ ЛОББИ ДЛЯ ДРУЗЕЙ", style = MaterialTheme.typography.titleMedium)
                }
            }

            item {
                Text("ПОДКЛЮЧИТЬСЯ ПО IP", style = MaterialTheme.typography.labelLarge, color = TacticalGold)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualIp,
                        onValueChange = { manualIp = it },
                        placeholder = { Text("Например: 192.168.1.42") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { if (manualIp.isNotBlank()) onJoinIp(manualIp) },
                        colors = ButtonDefaults.buttonColors(containerColor = CtCyan, contentColor = ObsidianBg),
                        modifier = Modifier.height(54.dp)
                    ) {
                        Text("ВОЙТИ", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (lobbyState.statusMessage.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(lobbyState.statusMessage, style = MaterialTheme.typography.bodyMedium, color = TerroristAmber)
                }
            }

            item {
                Text(
                    text = "НАЙДЕННЫЕ ИГРЫ В СЕТИ (${discoveredLobbies.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = TacticalGold
                )
            }

            if (discoveredLobbies.isEmpty()) {
                item {
                    Surface(
                        color = TacticalSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Radar, contentDescription = null, tint = TextMuted, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Поиск серверов в Wi-Fi сети...", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                            Text("Создайте лобби на одном устройстве или введите IP хоста.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        }
                    }
                }
            } else {
                items(discoveredLobbies) { lob ->
                    Surface(
                        color = TacticalSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TacticalBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${lob.hostName} • ${lob.map.title}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("${lob.mode.titleRu} • ${lob.hostIp} • Боты: ${lob.botDifficulty.titleRu}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            Button(
                                onClick = { onJoinIp(lob.hostIp) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldOnline, contentColor = ObsidianBg)
                            ) {
                                Text("ИГРАТЬ")
                            }
                        }
                    }
                }
            }
        } else {
            // Inside active LAN Lobby
            item {
                Surface(
                    color = TacticalSurfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TacticalGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (lobbyState.isHost) "ВЫ ХОСТ • IP: ${lobbyState.hostIp}" else "ЛОББИ ХОСТА: ${lobbyState.hostIp}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TacticalGold
                                )
                                Text(
                                    text = "${lobbyState.mode.titleRu} • ${lobbyState.map.title} • ИИ: ${lobbyState.botDifficulty.titleRu}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            TextButton(onClick = onLeaveLobby) {
                                Text("ВЫЙТИ", color = DangerRed)
                            }
                        }

                        if (lobbyState.isHost) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(GameMode.entries) { m ->
                                    FilterChip(
                                        selected = m == selectedMode,
                                        onClick = { onSelectMode(m) },
                                        label = { Text(m.titleRu, maxLines = 1) }
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(GameMapId.entries) { mp ->
                                    FilterChip(
                                        selected = mp == selectedMap,
                                        onClick = { onSelectMap(mp) },
                                        label = { Text(mp.title) }
                                    )
                                }
                                items(BotDifficulty.entries) { df ->
                                    FilterChip(
                                        selected = df == selectedDifficulty,
                                        onClick = { onSelectDifficulty(df) },
                                        label = { Text("ИИ: ${df.titleRu}") }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { onSwitchTeam(TeamSide.CT) },
                                colors = ButtonDefaults.buttonColors(containerColor = CtDark, contentColor = CtCyan),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("В CT", maxLines = 1)
                            }
                            Button(
                                onClick = { onSwitchTeam(TeamSide.T) },
                                colors = ButtonDefaults.buttonColors(containerColor = TerroristDark, contentColor = TerroristCrimson),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("В T", maxLines = 1)
                            }
                            Button(
                                onClick = { onSwitchTeam(TeamSide.SPECTATOR) },
                                colors = ButtonDefaults.buttonColors(containerColor = TacticalSurface, contentColor = TacticalGold),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("НАБЛ.", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Team CT vs T columns
            item {
                val ctHumans = lobbyState.members.filter { it.team == TeamSide.CT }
                val tHumans = lobbyState.members.filter { it.team == TeamSide.T }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TeamRosterCard(
                        title = "СПЕЦНАЗ (CT)",
                        accent = CtCyan,
                        members = ctHumans,
                        maxSlots = lobbyState.mode.maxPerTeam,
                        botDifficulty = lobbyState.botDifficulty,
                        localPlayerId = profile.playerId,
                        modifier = Modifier.weight(1f)
                    )
                    TeamRosterCard(
                        title = "ТЕРРОРИСТЫ (T)",
                        accent = TerroristCrimson,
                        members = tHumans,
                        maxSlots = lobbyState.mode.maxPerTeam,
                        botDifficulty = lobbyState.botDifficulty,
                        localPlayerId = profile.playerId,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Spectators Card
            item {
                val spectators = lobbyState.members.filter { it.team == TeamSide.SPECTATOR }
                Surface(
                    color = TacticalSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TacticalGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "НАБЛЮДАТЕЛИ (${spectators.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = TacticalGold
                        )
                        if (spectators.isEmpty()) {
                            Text(
                                text = "Нет наблюдателей — нажмите «НАБЛ.» чтобы смотреть матч",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                spectators.forEach { sp ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(TacticalSurfaceVariant)
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(sp.nickname, style = MaterialTheme.typography.labelLarge, color = TacticalGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (lobbyState.isHost) {
                item {
                    Button(
                        onClick = onStartMatch,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldOnline, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("НАЧАТЬ МАТЧ", style = MaterialTheme.typography.titleLarge)
                    }
                }
            } else {
                item {
                    Surface(
                        color = TacticalSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Ожидание запуска матча от хоста...",
                            style = MaterialTheme.typography.titleMedium,
                            color = TacticalGold,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TeamRosterCard(
    title: String,
    accent: Color,
    members: List<LobbyMember>,
    maxSlots: Int,
    botDifficulty: BotDifficulty,
    localPlayerId: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TacticalSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = accent)
            for (i in 0 until maxSlots) {
                val m = members.getOrNull(i)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (m?.id == localPlayerId) accent.copy(alpha = 0.18f) else TacticalSurfaceVariant)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = m?.nickname ?: "Бот (${botDifficulty.titleRu})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (m != null) TextPrimary else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = m?.rankName ?: "AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (m != null) accent else TextMuted
                    )
                }
            }
        }
    }
}
