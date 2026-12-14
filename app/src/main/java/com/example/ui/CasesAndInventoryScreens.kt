package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.audio.SoundEngine
import com.example.game.Weapon3DInspectView
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun CasesScreen(
    profile: PlayerProfile,
    soundEngine: SoundEngine,
    onRollCase: (CaseDef, Boolean) -> WeaponSkin?,
    onEquipSkin: (WeaponSkin) -> Unit
) {
    var activeCase by remember { mutableStateOf<CaseDef?>(null) }
    var winningSkin by remember { mutableStateOf<WeaponSkin?>(null) }
    var roulettePool by remember { mutableStateOf<List<WeaponSkin>>(emptyList()) }
    var showWinDialog by remember { mutableStateOf(false) }

    val scrollOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val tileWidthDp = 112.dp
    val tilePx = with(LocalDensity.current) { tileWidthDp.toPx() }

    fun launchCaseRoll(caseDef: CaseDef, useGold: Boolean) {
        val drop = onRollCase(caseDef, useGold) ?: return
        val pool = caseDef.skinPoolIds.map { WeaponCatalog.skinById(it) }
        val winIndex = 34
        val strip = List(42) { idx ->
            if (idx == winIndex) drop else pool.random()
        }
        roulettePool = strip
        winningSkin = drop
        activeCase = caseDef
        showWinDialog = false

        scope.launch {
            scrollOffset.snapTo(0f)
            val targetX = winIndex * tilePx + tilePx * 0.5f - (tilePx * 1.4f)
            var lastTickIdx = -1
            scrollOffset.animateTo(
                targetValue = targetX,
                animationSpec = tween(
                    durationMillis = 4200,
                    easing = CubicBezierEasing(0.08f, 0.85f, 0.16f, 1.0f)
                )
            ) {
                val curIdx = (value / tilePx).toInt()
                if (curIdx != lastTickIdx) {
                    lastTickIdx = curIdx
                    soundEngine.playCaseTick()
                }
            }
            soundEngine.playCaseWin(drop.rarity.ordinal >= SkinRarity.EPIC.ordinal)
            showWinDialog = true
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("КЕЙСЫ И БОКСЫ", style = MaterialTheme.typography.headlineMedium, color = TacticalGold)
            Text(
                "Откройте кейсы за Голду или Серебро с анимацией рулетки",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        items(WeaponCatalog.cases) { caseDef ->
            val accent = Color(caseDef.accentHex)
            Surface(
                color = TacticalSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(caseDef.name, style = MaterialTheme.typography.titleLarge, color = accent)
                            Text(caseDef.subtitleRu, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Icon(Icons.Default.Inventory2, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
                    }

                    // Preview drop pool chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(caseDef.skinPoolIds.reversed()) { sId ->
                            val sk = WeaponCatalog.skinById(sId)
                            val wp = WeaponCatalog.weaponById(sk.weaponId)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TacticalSurfaceVariant)
                                    .border(1.dp, sk.rarity.color.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${wp.name} ${sk.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sk.rarity.color
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { launchCaseRoll(caseDef, true) },
                            enabled = profile.gold >= caseDef.priceGold && activeCase == null,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldCurrency, contentColor = ObsidianBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ОТКРЫТЬ (${caseDef.priceGold} G)", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = { launchCaseRoll(caseDef, false) },
                            enabled = profile.silver >= caseDef.priceSilver && activeCase == null,
                            border = BorderStroke(1.dp, SilverCurrency),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ОТКРЫТЬ (${caseDef.priceSilver} S)", color = SilverCurrency, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    // Roulette Overlay Modal
    if (activeCase != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = activeCase?.name ?: "",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TacticalGold
                )

                // Roulette Strip Viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TacticalSurface)
                        .border(2.dp, TacticalGold, RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .offset { IntOffset(-scrollOffset.value.roundToInt(), 0) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        roulettePool.forEach { sk ->
                            val wp = WeaponCatalog.weaponById(sk.weaponId)
                            Column(
                                modifier = Modifier
                                    .width(tileWidthDp)
                                    .fillMaxHeight()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(TacticalSurfaceVariant, sk.rarity.color.copy(alpha = 0.25f))
                                        )
                                    )
                                    .border(1.5.dp, sk.rarity.color, RoundedCornerShape(6.dp))
                                    .padding(6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(wp.name, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                                Box(
                                    modifier = Modifier
                                        .size(width = 64.dp, height = 18.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF000000L or sk.primaryColor.toLong()))
                                )
                                Text(
                                    sk.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sk.rarity.color,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Center Golden Needle
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(TacticalGold)
                    )
                }

                if (showWinDialog && winningSkin != null) {
                    val drop = winningSkin!!
                    val wDef = WeaponCatalog.weaponById(drop.weaponId)
                    Surface(
                        color = TacticalSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(2.dp, drop.rarity.color),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(drop.rarity.labelRu.uppercase(), style = MaterialTheme.typography.labelLarge, color = drop.rarity.color)
                            Text("${wDef.name} | ${drop.name}", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                            Weapon3DInspectView(
                                weapon = wDef,
                                skin = drop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        onEquipSkin(drop)
                                        activeCase = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldOnline, contentColor = ObsidianBg),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("ЭКИПИРОВАТЬ")
                                }
                                OutlinedButton(
                                    onClick = { activeCase = null },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("В ИНВЕНТАРЬ")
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
fun InventoryScreen(
    profile: PlayerProfile,
    onEquipSkin: (WeaponSkin) -> Unit,
    onSellSkin: (OwnedSkin) -> Unit
) {
    var selectedCategory by remember { mutableStateOf<WeaponCategory?>(null) }
    var inspectedItem by remember { mutableStateOf(profile.ownedSkins.firstOrNull()) }

    val filtered = remember(profile.ownedSkins, selectedCategory) {
        profile.ownedSkins.filter { owned ->
            val sk = WeaponCatalog.skinById(owned.skinId)
            val wp = WeaponCatalog.weaponById(sk.weaponId)
            selectedCategory == null || wp.category == selectedCategory
        }
    }

    val currentInspect = inspectedItem ?: filtered.firstOrNull()
    val inspectSkin = currentInspect?.let { WeaponCatalog.skinById(it.skinId) } ?: WeaponCatalog.defaultSkinForWeapon("akr")
    val inspectWeapon = WeaponCatalog.weaponById(inspectSkin.weaponId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 3D Weapon Inspector Card
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, inspectSkin.rarity.color.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${inspectWeapon.name} | ${inspectSkin.name}", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(
                            "${inspectSkin.collection} • ${inspectSkin.rarity.labelRu} • Крутите пальцем 3D-модель",
                            style = MaterialTheme.typography.labelSmall,
                            color = inspectSkin.rarity.color
                        )
                    }
                    val isEquipped = profile.equippedSkins[inspectWeapon.id] == inspectSkin.id
                    Button(
                        onClick = { onEquipSkin(inspectSkin) },
                        enabled = !isEquipped,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isEquipped) TacticalSurfaceVariant else TacticalGold,
                            contentColor = ObsidianBg
                        )
                    ) {
                        Text(if (isEquipped) "НАДЕТО" else "НАДЕТЬ")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Weapon3DInspectView(
                    weapon = inspectWeapon,
                    skin = inspectSkin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(165.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }
        }

        // Category Filters
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("Все (${profile.ownedSkins.size})") }
                )
            }
            items(WeaponCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.labelRu) }
                )
            }
        }

        // Grid of owned skins
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filtered, key = { it.instanceId }) { owned ->
                val sk = WeaponCatalog.skinById(owned.skinId)
                val wp = WeaponCatalog.weaponById(sk.weaponId)
                val isEquipped = profile.equippedSkins[wp.id] == sk.id
                val isBaseDefault = sk.rarity == SkinRarity.COMMON && owned.instanceId.startsWith("start_")

                Surface(
                    color = TacticalSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (isEquipped) 2.dp else 1.dp, if (isEquipped) TacticalGold else sk.rarity.color.copy(alpha = 0.65f)),
                    modifier = Modifier.clickable { inspectedItem = owned }
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(wp.name, style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                            if (owned.statTrackKills > 0) {
                                Text("ST", style = MaterialTheme.typography.labelSmall, color = TerroristAmber)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF000000L or sk.primaryColor.toLong()),
                                            Color(0xFF000000L or sk.secondaryColor.toLong()),
                                            Color(0xFF000000L or sk.accentColor.toLong())
                                        )
                                    )
                                )
                        )
                        Text(sk.name, style = MaterialTheme.typography.titleMedium, color = sk.rarity.color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isEquipped) "ЭКИП." else "${sk.marketPriceGold.toInt()} G",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isEquipped) TacticalGold else GoldCurrency
                            )
                            if (!isBaseDefault && !isEquipped) {
                                TextButton(
                                    onClick = { onSellSkin(owned) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Продать", style = MaterialTheme.typography.labelSmall, color = DangerRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
