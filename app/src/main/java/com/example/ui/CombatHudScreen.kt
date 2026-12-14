package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.*
import com.example.model.*
import com.example.ui.theme.*
import kotlin.math.*

@Composable
fun CombatHudScreen(
    simulation: GameSimulation,
    hud: HudSnapshot,
    profile: PlayerProfile,
    matchSummary: MatchSummaryResult?,
    onHudUpdate: (HudSnapshot) -> Unit,
    onOpenSettings: () -> Unit,
    onExitMatch: () -> Unit,
    onDismissSummary: () -> Unit
) {
    val controls = profile.controls
    val hl = controls.hudLayout
    var showBuyMenu by remember { mutableStateOf(false) }
    var showScoreboard by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var fpsValue by remember { mutableIntStateOf(60) }
    var lastFpsTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var frameCounter by remember { mutableIntStateOf(0) }

    BackHandler {
        if (showBuyMenu) showBuyMenu = false
        else if (showScoreboard) showScoreboard = false
        else showExitConfirm = true
    }

    val renderer = remember(simulation) {
        OpenGlWorldRenderer(simulation) { snap ->
            frameCounter++
            val now = System.currentTimeMillis()
            if (now - lastFpsTickMs >= 1000L) {
                fpsValue = (frameCounter * 3).coerceIn(24, 60)
                frameCounter = 0
                lastFpsTickMs = now
            }
            onHudUpdate(snap)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // 1. 3D OpenGL World Surface
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Full-screen Touch Look / Aim Area (per-pointer, zero slop, ignores consumed HUD/joystick touches)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(controls) {
                    awaitPointerEventScope {
                        var aimPointerId: PointerId? = null
                        var lastPos = Offset.Zero
                        while (true) {
                            val event = awaitPointerEvent()
                            if (aimPointerId == null) {
                                val start = event.changes.firstOrNull { it.changedToDown() && !it.isConsumed }
                                if (start != null) {
                                    aimPointerId = start.id
                                    lastPos = start.position
                                    start.consume()
                                }
                            } else {
                                val active = event.changes.firstOrNull { it.id == aimPointerId }
                                if (active == null || !active.pressed || active.changedToUpIgnoreConsumed()) {
                                    aimPointerId = null
                                } else {
                                    val dx = active.position.x - lastPos.x
                                    val dy = active.position.y - lastPos.y
                                    lastPos = active.position
                                    if (abs(dx) > 0.05f || abs(dy) > 0.05f) {
                                        val mag = hypot(dx, dy)
                                        val accel = if (controls.aimAcceleration && mag > 16f) 1.35f else 1.0f
                                        val sens = 0.22f * controls.sensitivity * accel
                                        val ySign = if (controls.invertY) 1f else -1f
                                        simulation.rotateLocalCamera(
                                            deltaYaw = dx * sens,
                                            deltaPitch = dy * sens * ySign,
                                            scopeSensMult = controls.scopeSensitivity
                                        )
                                    }
                                    active.consume()
                                }
                            }
                        }
                    }
                }
        )

        // 3. AWM Sniper Scope Overlay
        if (hud.isScoped) {
            SniperScopeOverlay()
        }

        // 4. Center Crosshair & Hitmarker
        if (hud.localAlive && !hud.isScoped) {
            val spread = if (controls.dynamicCrosshair) hud.crosshairSpreadPx else 10f
            val showHitMarker = (System.currentTimeMillis() - hud.hitMarkerTimeMs) < 180L
            CrosshairOverlay(
                spreadPx = spread,
                controls = controls,
                showHitMarker = showHitMarker,
                isHeadshot = hud.hitMarkerHeadshot
            )
        }

        // 5. Top HUD: Mini-Radar | Score & Timer | KillFeed
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Mini-Radar + FPS + Spectator Count
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MiniRadarView(simulation = simulation, hud = hud, modifier = Modifier.size(92.dp))
                    if (controls.showFps) {
                        Text(
                            text = "${fpsValue} FPS • ${if (simulation.lobbyState.isConnected) "LAN 8ms" else "OFFLINE"}${if (hud.spectatorCount > 0) " • 👁 ${hud.spectatorCount}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldOnline,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(ObsidianBg.copy(alpha = 0.65f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                // Center Scoreboard Pill
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianBg.copy(alpha = 0.78f))
                            .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                            .clickable { showScoreboard = !showScoreboard }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("${hud.scoreCt}", style = MaterialTheme.typography.headlineMedium, color = CtCyan)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (hud.bombState == BombState.PLANTED) {
                                Text(
                                    text = "C4 • ${hud.bombTimerSec}с",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DangerRed
                                )
                            } else {
                                Text(
                                    text = formatClock(hud.phaseTimeLeftSec),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                            Text(
                                text = "R${hud.roundNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalGold
                            )
                        }
                        Text("${hud.scoreT}", style = MaterialTheme.typography.headlineMedium, color = TerroristCrimson)
                    }

                    if (hud.bannerText.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(ObsidianBg.copy(alpha = 0.72f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(hud.bannerText, style = MaterialTheme.typography.labelSmall, color = TacticalGold)
                        }
                    }
                }

                // Top-Right Controls & KillFeed
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianBg.copy(alpha = 0.7f))
                                .testTag("in_match_settings_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Настройки управления", tint = TacticalGold, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { showScoreboard = !showScoreboard },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianBg.copy(alpha = 0.7f))
                        ) {
                            Icon(Icons.Default.Leaderboard, contentDescription = "Таблица счёта", tint = TextPrimary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { showExitConfirm = true },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianBg.copy(alpha = 0.7f))
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Выйти из матча", tint = DangerRed, modifier = Modifier.size(18.dp))
                        }
                    }

                    hud.killFeed.take(4).forEach { kf ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(ObsidianBg.copy(alpha = 0.72f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                kf.killerName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (kf.killerTeam == TeamSide.CT) CtCyan else TerroristCrimson
                            )
                            Text(
                                "[${kf.weaponName}${if (kf.headshot) " HS" else ""}]",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (kf.headshot) DangerRed else TextSecondary
                            )
                            Text(
                                kf.victimName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (kf.victimTeam == TeamSide.CT) CtCyan else TerroristCrimson
                            )
                        }
                    }
                }
            }
        }

        // 6. Spectator Mode HUD (when dead or joined as Spectator)
        if (hud.isSpectating) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 62.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianBg.copy(alpha = 0.78f))
                    .border(1.dp, TacticalGold.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                val statusPrefix = when {
                    hud.localTeam == TeamSide.SPECTATOR -> "НАБЛЮДАТЕЛЬ"
                    simulation.lobbyState.mode.respawnOnDeath -> "ВОЗРОЖДЕНИЕ ЧЕРЕЗ 3С • НАБЛЮДЕНИЕ"
                    else -> "ВЫ УБИТЫ • НАБЛЮДЕНИЕ"
                }
                Text(
                    text = "$statusPrefix • ${hud.spectatorMode.labelRu}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalGold
                )
            }

            if (hud.spectatorMode == SpectatorCameraMode.FREE_CAM) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 18.dp, bottom = 18.dp)
                ) {
                    VirtualThumbstick(
                        onMove = { mx, my ->
                            simulation.moveInputX = mx
                            simulation.moveInputY = my
                        }
                    )
                }
            }

            SpectatorControlBar(
                hud = hud,
                onPrev = { simulation.cycleSpectatorTarget(-1) },
                onNext = { simulation.cycleSpectatorTarget(1) },
                onCycleMode = { simulation.cycleSpectatorMode() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 12.dp, start = 12.dp, end = 12.dp)
            )
        }

        // 7. Plant / Defuse Progress & Hold Buttons
        if (hud.canPlantBomb || hud.canDefuseBomb) {
            val isPlant = hud.canPlantBomb
            val progress = if (isPlant) hud.plantProgress else hud.defuseProgress
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 85.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (progress > 0.01f) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        color = if (isPlant) TerroristAmber else CtCyan,
                        trackColor = ObsidianBg.copy(alpha = 0.8f),
                        modifier = Modifier
                            .width(180.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isPlant) TerroristCrimson.copy(alpha = 0.88f) else CtDark.copy(alpha = 0.92f))
                        .border(2.dp, if (isPlant) TacticalGold else CtCyan, RoundedCornerShape(10.dp))
                        .pointerInput(isPlant) {
                            detectTapGestures(
                                onPress = {
                                    if (isPlant) simulation.isPlantingInput = true else simulation.isDefusingInput = true
                                    tryAwaitRelease()
                                    simulation.isPlantingInput = false
                                    simulation.isDefusingInput = false
                                }
                            )
                        }
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = if (isPlant) "УСТАНОВИТЬ БОМБУ (УДЕРЖ.)" else "ОБЕЗВРЕДИТЬ C4 (УДЕРЖ.)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }
        }

        // 8-10. Combat Controls (only when alive and not spectating)
        if (!hud.isSpectating) {
            // Left Movement Joystick + Buy Button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 16.dp, bottom = 18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.Start) {
                    if (hud.canOpenBuyMenu) {
                        Button(
                            onClick = { showBuyMenu = true },
                            colors = ButtonDefaults.buttonColors(containerColor = TacticalGold, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("open_buy_menu_button")
                        ) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ЗАКУПКА $${hud.money}", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianBg.copy(alpha = 0.7f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("$${hud.money}", style = MaterialTheme.typography.labelLarge, color = EmeraldOnline)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(hl.joystick.offsetX.roundToInt(), hl.joystick.offsetY.roundToInt()) }
                            .scale(hl.joystick.scale)
                            .alpha(hl.joystick.alpha)
                    ) {
                        VirtualThumbstick(
                            onMove = { mx, my ->
                                simulation.moveInputX = mx
                                simulation.moveInputY = my
                            }
                        )
                    }
                }
            }

            // Custom Crouch button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 148.dp, bottom = 30.dp)
                    .offset { IntOffset(hl.crouch.offsetX.roundToInt(), hl.crouch.offsetY.roundToInt()) }
                    .scale(hl.crouch.scale)
                    .alpha(hl.crouch.alpha)
            ) {
                Surface(
                    color = if (hud.isCrouching) TacticalGold else ObsidianBg.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, if (hud.isCrouching) TacticalGold else TacticalBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pointerInput(controls.crouchHoldMode) {
                            detectTapGestures(
                                onPress = {
                                    if (controls.crouchHoldMode) {
                                        simulation.setCrouchLocal(true)
                                        tryAwaitRelease()
                                        simulation.setCrouchLocal(false)
                                    } else {
                                        simulation.toggleCrouchLocal()
                                    }
                                }
                            )
                        }
                ) {
                    Text(
                        text = if (hud.isCrouching) "ВСТАТЬ" else "ПРИСЕД",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hud.isCrouching) ObsidianBg else TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            // Optional Left Fire Button
            if (controls.leftFireButton) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 20.dp)
                        .offset { IntOffset(hl.fireLeft.offsetX.roundToInt(), hl.fireLeft.offsetY.roundToInt()) }
                        .scale(hl.fireLeft.scale)
                        .alpha(hl.fireLeft.alpha)
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(DangerRed.copy(alpha = 0.78f))
                        .border(2.dp, CtCyan, CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    simulation.isFiringInput = true
                                    tryAwaitRelease()
                                    simulation.isFiringInput = false
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.GpsFixed, contentDescription = "Левый огонь", tint = TextPrimary, modifier = Modifier.size(28.dp))
                }
            }

            // Right Fire + Jump + Reload + Scope + Inspect
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 20.dp, bottom = 24.dp)
                    .offset { IntOffset(hl.fireRight.offsetX.roundToInt(), hl.fireRight.offsetY.roundToInt()) }
                    .scale(hl.fireRight.scale)
                    .alpha(hl.fireRight.alpha)
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(DangerRed.copy(alpha = 0.82f))
                    .border(2.5.dp, TacticalGold, CircleShape)
                    .pointerInput(controls) {
                        awaitPointerEventScope {
                            var firePointerId: PointerId? = null
                            var prevPos = Offset.Zero
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (firePointerId == null) {
                                    val start = ev.changes.firstOrNull { it.changedToDown() && !it.isConsumed }
                                    if (start != null) {
                                        firePointerId = start.id
                                        prevPos = start.position
                                        start.consume()
                                        simulation.isFiringInput = true
                                    }
                                } else {
                                    val active = ev.changes.firstOrNull { it.id == firePointerId }
                                    if (active == null || !active.pressed || active.changedToUpIgnoreConsumed()) {
                                        firePointerId = null
                                        simulation.isFiringInput = false
                                    } else {
                                        val dx = active.position.x - prevPos.x
                                        val dy = active.position.y - prevPos.y
                                        prevPos = active.position
                                        if (abs(dx) > 0.1f || abs(dy) > 0.1f) {
                                            val mag = hypot(dx, dy)
                                            val accel = if (controls.aimAcceleration && mag > 16f) 1.35f else 1.0f
                                            val sens = 0.22f * controls.sensitivity * accel
                                            val ySign = if (controls.invertY) 1f else -1f
                                            simulation.rotateLocalCamera(
                                                deltaYaw = dx * sens,
                                                deltaPitch = dy * sens * ySign,
                                                scopeSensMult = controls.scopeSensitivity
                                            )
                                        }
                                        active.consume()
                                    }
                                }
                            }
                        }
                    }
                    .testTag("fire_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.GpsFixed, contentDescription = "Стрелять", tint = TextPrimary, modifier = Modifier.size(34.dp))
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 122.dp, bottom = 30.dp)
                    .offset { IntOffset(hl.jump.offsetX.roundToInt(), hl.jump.offsetY.roundToInt()) }
                    .scale(hl.jump.scale)
                    .alpha(hl.jump.alpha)
            ) {
                HudActionPill(label = "ПРЫЖОК", active = false, onClick = { simulation.jumpLocal() })
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 122.dp, bottom = 86.dp)
                    .offset { IntOffset(hl.reload.offsetX.roundToInt(), hl.reload.offsetY.roundToInt()) }
                    .scale(hl.reload.scale)
                    .alpha(hl.reload.alpha)
            ) {
                HudActionPill(label = "ПЕРЕЗАР.", active = hud.isReloading, onClick = { simulation.reloadLocal() })
            }

            if (simulation.localEntity.currentWeaponDef().hasScope) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(end = 24.dp, bottom = 132.dp)
                        .offset { IntOffset(hl.scope.offsetX.roundToInt(), hl.scope.offsetY.roundToInt()) }
                        .scale(hl.scope.scale)
                        .alpha(hl.scope.alpha)
                ) {
                    HudActionPill(label = "ПРИЦЕЛ", active = hud.isScoped, onClick = { simulation.toggleScopeLocal() })
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(end = 24.dp, bottom = 132.dp)
                ) {
                    HudActionPill(label = "ОСМОТР", active = false, onClick = { simulation.triggerInspectLocal() })
                }
            }

            // Bottom Center HP / Armor / Weapon Slots / Ammo
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hud.primaryWeaponName != null) {
                        WeaponSlotChip(
                            title = hud.primaryWeaponName,
                            selected = hud.activeSlot == 0,
                            onClick = { simulation.localEntity.switchSlot(0) }
                        )
                    }
                    WeaponSlotChip(
                        title = hud.secondaryWeaponName,
                        selected = hud.activeSlot == 1,
                        onClick = { simulation.localEntity.switchSlot(1) }
                    )
                    WeaponSlotChip(
                        title = "Нож",
                        selected = hud.activeSlot == 2,
                        onClick = { simulation.localEntity.switchSlot(2) }
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianBg.copy(alpha = 0.82f))
                        .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("HP ${hud.hp}", style = MaterialTheme.typography.titleMedium, color = if (hud.hp > 35) EmeraldOnline else DangerRed)
                    Text("БР ${hud.armor}", style = MaterialTheme.typography.labelLarge, color = CtCyan)
                    if (hud.activeSlot != 2) {
                        Text(
                            text = if (hud.isReloading) "ПЕРЕЗАР..." else "${hud.magAmmo} / ${hud.reserveAmmo}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TacticalGold
                        )
                    }
                }
            }
        }

        // 11. Buy Menu Modal
        if (showBuyMenu) {
            BuyMenuOverlay(
                simulation = simulation,
                hud = hud,
                onDismiss = { showBuyMenu = false }
            )
        }

        // 12. Scoreboard Modal
        if (showScoreboard) {
            ScoreboardOverlay(
                hud = hud,
                onDismiss = { showScoreboard = false }
            )
        }

        // 13. Exit Confirmation Dialog
        if (showExitConfirm) {
            AlertDialog(
                onDismissRequest = { showExitConfirm = false },
                title = { Text("Выйти из матча?") },
                text = { Text("Текущий прогресс матча будет потерян.") },
                confirmButton = {
                    Button(
                        onClick = {
                            showExitConfirm = false
                            onExitMatch()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) { Text("ВЫЙТИ") }
                },
                dismissButton = {
                    TextButton(onClick = { showExitConfirm = false }) { Text("ОТМЕНА") }
                }
            )
        }

        // 14. Post-Match Summary Dialog
        if (matchSummary != null) {
            MatchSummaryDialog(
                summary = matchSummary,
                onContinue = onDismissSummary
            )
        }
    }
}

@Composable
private fun VirtualThumbstick(onMove: (Float, Float) -> Unit) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadiusPx = 95f

    Box(
        modifier = Modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.48f))
            .border(1.5.dp, TextPrimary.copy(alpha = 0.35f), CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var stickPointerId: PointerId? = null
                    var startTouch = Offset.Zero
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (stickPointerId == null) {
                            val down = ev.changes.firstOrNull { it.changedToDown() && !it.isConsumed }
                            if (down != null) {
                                stickPointerId = down.id
                                startTouch = down.position
                                down.consume()
                            }
                        } else {
                            val active = ev.changes.firstOrNull { it.id == stickPointerId }
                            if (active == null || !active.pressed || active.changedToUpIgnoreConsumed()) {
                                stickPointerId = null
                                knobOffset = Offset.Zero
                                onMove(0f, 0f)
                            } else {
                                val delta = active.position - startTouch
                                val len = hypot(delta.x, delta.y)
                                knobOffset = if (len > maxRadiusPx) {
                                    Offset(delta.x / len * maxRadiusPx, delta.y / len * maxRadiusPx)
                                } else delta
                                onMove(
                                    (knobOffset.x / maxRadiusPx).coerceIn(-1f, 1f),
                                    (-knobOffset.y / maxRadiusPx).coerceIn(-1f, 1f)
                                )
                                active.consume()
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(46.dp)
                .clip(CircleShape)
                .background(TacticalGold.copy(alpha = 0.78f))
        )
    }
}

@Composable
private fun SpectatorControlBar(
    hud: HudSnapshot,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onCycleMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val teamCol = when (hud.spectatedTeam) {
        TeamSide.CT -> CtCyan
        TeamSide.T -> TerroristCrimson
        else -> TacticalGold
    }
    Surface(
        color = ObsidianBg.copy(alpha = 0.88f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, teamCol.copy(alpha = 0.75f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onPrev,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalSurfaceVariant)
                    .testTag("spectator_prev_button")
            ) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Предыдущий игрок", tint = TextPrimary)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = hud.spectatedTeam.shortRu,
                        style = MaterialTheme.typography.labelSmall,
                        color = teamCol
                    )
                    Text(
                        text = hud.spectatedName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    if (hud.spectatedHp > 0) {
                        Text(
                            text = "HP ${hud.spectatedHp}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (hud.spectatedHp > 35) EmeraldOnline else DangerRed
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hud.spectatedWeapon.isNotEmpty()) {
                        Text(
                            text = "${hud.spectatedWeapon} ${hud.spectatedAmmo}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalGold
                        )
                    }
                    Text(
                        text = "K:${hud.spectatedKills} D:${hud.spectatedDeaths}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Surface(
                color = TacticalSurfaceVariant,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, TacticalGold.copy(alpha = 0.65f)),
                modifier = Modifier
                    .clickable { onCycleMode() }
                    .testTag("spectator_mode_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, tint = TacticalGold, modifier = Modifier.size(16.dp))
                    Text(hud.spectatorMode.labelRu, style = MaterialTheme.typography.labelSmall, color = TacticalGold)
                }
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalSurfaceVariant)
                    .testTag("spectator_next_button")
            ) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Следующий игрок", tint = TextPrimary)
            }
        }
    }
}

@Composable
private fun MiniRadarView(
    simulation: GameSimulation,
    hud: HudSnapshot,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianBg.copy(alpha = 0.76f))
            .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
    ) {
        val half = simulation.map.halfSize
        fun toRadar(wx: Float, wz: Float): Offset {
            val nx = (wx + half) / (half * 2f)
            val nz = (wz + half) / (half * 2f)
            return Offset(nx * size.width, nz * size.height)
        }

        simulation.map.boxes.forEach { b ->
            if (b.material == MaterialKind.SITE_MARKER) {
                val tl = toRadar(b.minX, b.minZ)
                val br = toRadar(b.maxX, b.maxZ)
                drawRect(
                    color = TerroristAmber.copy(alpha = 0.38f),
                    topLeft = tl,
                    size = Size(br.x - tl.x, br.y - tl.y)
                )
            } else {
                val tl = toRadar(b.minX, b.minZ)
                val br = toRadar(b.maxX, b.maxZ)
                drawRect(
                    color = Color(0xFF455A64),
                    topLeft = tl,
                    size = Size(max(2f, br.x - tl.x), max(2f, br.y - tl.y))
                )
            }
        }

        // Bomb dot
        if (simulation.bombState == BombState.PLANTED || simulation.bombState == BombState.DROPPED) {
            drawCircle(
                color = if (simulation.bombState == BombState.PLANTED) DangerRed else TacticalGold,
                radius = 5f,
                center = toRadar(simulation.bombX, simulation.bombZ)
            )
        }

        val localTeam = hud.localTeam
        val watchAll = localTeam == TeamSide.SPECTATOR || hud.isSpectating
        simulation.entities.forEach { e ->
            if (!e.alive || e.team == TeamSide.SPECTATOR) return@forEach
            val pt = toRadar(e.x, e.z)
            if (e.isLocal) {
                // Draw FOV direction cone
                val yawRad = Math.toRadians(e.yaw.toDouble())
                val fx = -sin(yawRad).toFloat()
                val fz = cos(yawRad).toFloat()
                val rx = -cos(yawRad).toFloat()
                val rz = -sin(yawRad).toFloat()
                val tip = Offset(pt.x + fx * 15f, pt.y + fz * 15f)
                val left = Offset(pt.x + fx * 12f - rx * 6f, pt.y + fz * 12f - rz * 6f)
                val right = Offset(pt.x + fx * 12f + rx * 6f, pt.y + fz * 12f + rz * 6f)
                val path = Path().apply {
                    moveTo(pt.x, pt.y)
                    lineTo(left.x, left.y)
                    lineTo(tip.x, tip.y)
                    lineTo(right.x, right.y)
                    close()
                }
                drawPath(path, EmeraldOnline.copy(alpha = 0.28f))
                drawCircle(color = EmeraldOnline, radius = 4.5f, center = pt)
            } else if (e.id == hud.spectatedId) {
                drawCircle(color = TacticalGold, radius = 6f, center = pt, style = Stroke(width = 2f))
                drawCircle(color = if (e.team == TeamSide.CT) CtCyan else TerroristCrimson, radius = 4f, center = pt)
            } else if (e.team == localTeam || watchAll) {
                drawCircle(color = if (e.team == TeamSide.CT) CtCyan else TerroristCrimson, radius = 3.5f, center = pt)
            } else if (e.id in hud.recentShooterIds) {
                drawCircle(color = DangerRed, radius = 4.2f, center = pt)
            }
        }
    }
}

@Composable
private fun CrosshairOverlay(
    spreadPx: Float,
    controls: ControlSettings,
    showHitMarker: Boolean,
    isHeadshot: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val gap = spreadPx.coerceIn(6f, 44f)
        val len = controls.crosshairSize
        val thick = controls.crosshairThickness
        val col = Color(controls.crosshairColor.hex)

        drawLine(col, Offset(cx - gap - len, cy), Offset(cx - gap, cy), strokeWidth = thick)
        drawLine(col, Offset(cx + gap, cy), Offset(cx + gap + len, cy), strokeWidth = thick)
        drawLine(col, Offset(cx, cy - gap - len), Offset(cx, cy - gap), strokeWidth = thick)
        drawLine(col, Offset(cx, cy + gap), Offset(cx, cy + gap + len), strokeWidth = thick)
        if (controls.crosshairDot) {
            drawCircle(col, radius = thick * 0.85f, center = Offset(cx, cy))
        }

        if (showHitMarker) {
            val hmCol = if (isHeadshot) Color(0xFFFF1744) else Color.White
            val d1 = 10f
            val d2 = 24f
            drawLine(hmCol, Offset(cx - d2, cy - d2), Offset(cx - d1, cy - d1), strokeWidth = 3.5f)
            drawLine(hmCol, Offset(cx + d1, cy - d1), Offset(cx + d2, cy - d2), strokeWidth = 3.5f)
            drawLine(hmCol, Offset(cx - d2, cy + d2), Offset(cx - d1, cy + d1), strokeWidth = 3.5f)
            drawLine(hmCol, Offset(cx + d1, cy + d1), Offset(cx + d2, cy + d2), strokeWidth = 3.5f)
        }
    }
}

@Composable
private fun SniperScopeOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val radius = min(size.width, size.height) * 0.36f

        // Black vignette ring
        drawCircle(
            color = Color.Black,
            radius = max(size.width, size.height),
            center = Offset(cx, cy),
            style = Stroke(width = (max(size.width, size.height) - radius) * 2f)
        )
        drawCircle(color = Color.Black, radius = radius, center = Offset(cx, cy), style = Stroke(width = 6f))
        drawLine(Color.Black, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 2.5f)
        drawLine(Color.Black, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 2.5f)
        drawCircle(Color.Red, radius = 3.5f, center = Offset(cx, cy))
    }
}

@Composable
private fun HudActionPill(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (active) TacticalGold else ObsidianBg.copy(alpha = 0.72f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (active) TacticalGold else TacticalBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) ObsidianBg else TextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun WeaponSlotChip(title: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) TacticalGold.copy(alpha = 0.9f) else ObsidianBg.copy(alpha = 0.75f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (selected) TacticalGold else TacticalBorder),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ObsidianBg else TextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun BuyMenuOverlay(
    simulation: GameSimulation,
    hud: HudSnapshot,
    onDismiss: () -> Unit
) {
    val p = simulation.localEntity
    var purchasedMsg by remember { mutableStateOf("") }
    val availableWeapons = WeaponCatalog.weapons.filter {
        it.category != WeaponCategory.KNIFE && it.price > 0 && (it.side == TeamSide.BOTH || it.side == p.team)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.88f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, TacticalGold),
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .fillMaxHeight(0.86f)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("МАГАЗИН ОРУЖИЯ", style = MaterialTheme.typography.headlineMedium, color = TacticalGold)
                        if (purchasedMsg.isNotEmpty()) {
                            Text(purchasedMsg, style = MaterialTheme.typography.labelSmall, color = EmeraldOnline)
                        }
                    }
                    Text("$${hud.money}", style = MaterialTheme.typography.titleLarge, color = EmeraldOnline)
                }

                // Armor & Kit row
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { if (simulation.buyArmor(false)) purchasedMsg = "Куплено: Броня" },
                        enabled = hud.money >= 650 && hud.armor < 100,
                        modifier = Modifier.weight(1f)
                    ) { Text("Броня ($650)") }
                    Button(
                        onClick = { if (simulation.buyArmor(true)) purchasedMsg = "Куплено: Броня + Шлем" },
                        enabled = hud.money >= 1000 && (!hud.hasHelmet || hud.armor < 100),
                        modifier = Modifier.weight(1f)
                    ) { Text("Броня+Шлем ($1000)") }
                    if (p.team == TeamSide.CT) {
                        Button(
                            onClick = { if (simulation.buyDefuseKit()) purchasedMsg = "Куплено: Набор сапёра" },
                            enabled = hud.money >= 400 && !hud.hasDefuseKit,
                            modifier = Modifier.weight(1f)
                        ) { Text("Сапёр ($400)") }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(availableWeapons) { w ->
                        val affordable = hud.money >= w.price
                        Surface(
                            color = TacticalSurfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (affordable) TacticalBorder else DangerRed.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = affordable) {
                                    if (simulation.buyWeapon(w.id)) {
                                        purchasedMsg = "Куплено: ${w.name}"
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(w.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        "${w.category.labelRu} • Урон ${w.baseDamage.toInt()} • Патроны ${w.magSize}/${w.reserveAmmo}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    "$${w.price}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (affordable) EmeraldOnline else DangerRed
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalGold, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ГОТОВО (В БОЙ)")
                }
            }
        }
    }
}

@Composable
private fun ScoreboardOverlay(hud: HudSnapshot, onDismiss: () -> Unit) {
    val fighters = hud.scoreboard.filter { it.team != TeamSide.SPECTATOR }.sortedByDescending { it.kills }
    val spectators = hud.scoreboard.filter { it.team == TeamSide.SPECTATOR }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.85f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .fillMaxHeight(0.86f)
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ТАБЛИЦА СЧЁТА • ${hud.scoreCt} : ${hud.scoreT}", style = MaterialTheme.typography.titleLarge, color = TacticalGold)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    fighters.forEach { e ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(TacticalSurfaceVariant)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${e.team.shortRu} | ${e.nickname}${if (!e.alive) " [RIP]" else ""}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (e.team == TeamSide.CT) CtCyan else TerroristCrimson
                            )
                            Text(
                                text = "K: ${e.kills}  D: ${e.deaths}  $${e.money}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }

                    if (spectators.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text("НАБЛЮДАТЕЛИ (${spectators.size})", style = MaterialTheme.typography.labelLarge, color = TacticalGold)
                        spectators.forEach { sp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TacticalSurfaceVariant.copy(alpha = 0.65f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("SPEC | ${sp.nickname}", style = MaterialTheme.typography.bodyMedium, color = TacticalGold)
                                Text("Смотрит", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("ЗАКРЫТЬ")
                }
            }
        }
    }
}

@Composable
private fun MatchSummaryDialog(summary: MatchSummaryResult, onContinue: () -> Unit) {
    val rankBefore = RankCatalog.rankForMmr(summary.mmrBefore)
    val rankAfter = RankCatalog.rankForMmr(summary.mmrAfter)
    val delta = summary.mmrAfter - summary.mmrBefore

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, if (summary.won) TacticalGold else DangerRed),
            modifier = Modifier.fillMaxWidth(0.9f)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (summary.won) "ПОБЕДА!" else "ПОРАЖЕНИЕ",
                    style = MaterialTheme.typography.displayLarge,
                    color = if (summary.won) TacticalGold else DangerRed
                )
                Text(
                    text = "${summary.mode.titleRu} • ${summary.map.title} (${summary.scoreCt}:${summary.scoreT})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary
                )
                Text(
                    text = "Убийств: ${summary.kills} • Смертей: ${summary.deaths} • Хедшоты: ${summary.headshots}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )

                if (summary.mode.isRanked) {
                    Surface(
                        color = TacticalSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RankEmblem(rank = rankAfter, size = 44.dp, showLabel = true)
                            Text(
                                text = "MMR: ${summary.mmrAfter} (${if (delta >= 0) "+$delta" else "$delta"})",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (delta >= 0) EmeraldOnline else DangerRed
                            )
                            if (rankAfter.index > rankBefore.index) {
                                Text("ПОВЫШЕНИЕ ЗВАНИЯ!", style = MaterialTheme.typography.labelLarge, color = TacticalGold)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("+${summary.silverEarned} Серебра", style = MaterialTheme.typography.titleMedium, color = SilverCurrency)
                    if (summary.goldEarned > 0) {
                        Text("+${summary.goldEarned} Голды", style = MaterialTheme.typography.titleMedium, color = GoldCurrency)
                    }
                    Text("+${summary.xpEarned} XP", style = MaterialTheme.typography.titleMedium, color = CtCyan)
                }

                Button(
                    onClick = onContinue,
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalGold, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("В ГЛАВНОЕ МЕНЮ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatClock(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return "$m:${s.toString().padStart(2, '0')}"
}
