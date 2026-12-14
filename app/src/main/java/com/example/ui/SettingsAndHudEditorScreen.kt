package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.*
import java.util.Locale
import kotlin.math.roundToInt

private enum class SettingsTab(val titleRu: String) {
    CONTROLS("УПРАВЛЕНИЕ"),
    CROSSHAIR("ПРИЦЕЛ"),
    VIDEO_AUDIO("ЗВУК И ВИДЕО")
}

private enum class EditableHudElement(val labelRu: String) {
    JOYSTICK("Джойстик"),
    FIRE_RIGHT("Огонь (Прав)"),
    FIRE_LEFT("Огонь (Лев)"),
    JUMP("Прыжок"),
    CROUCH("Присед"),
    RELOAD("Перезарядка"),
    SCOPE("Прицел AWM")
}

@Composable
fun SettingsScreen(
    controls: ControlSettings,
    onUpdateControls: ((ControlSettings) -> ControlSettings) -> Unit,
    onResetControls: () -> Unit,
    onOpenHudEditor: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    var currentTab by remember { mutableStateOf(SettingsTab.CONTROLS) }

    Surface(
        color = ObsidianBg,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TacticalSurface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = TextPrimary)
                    }
                    Text("НАСТРОЙКИ", style = MaterialTheme.typography.headlineMedium, color = TacticalGold)
                }
                TextButton(onClick = onResetControls) {
                    Text("СБРОСИТЬ", style = MaterialTheme.typography.labelLarge, color = DangerRed)
                }
            }

            // Tab Strip
            TabRow(
                selectedTabIndex = currentTab.ordinal,
                containerColor = TacticalSurface,
                contentColor = TacticalGold
            ) {
                SettingsTab.entries.forEach { tab ->
                    Tab(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        text = {
                            Text(
                                text = tab.titleRu,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (currentTab == tab) TacticalGold else TextSecondary
                            )
                        }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (currentTab) {
                    SettingsTab.CONTROLS -> {
                        item {
                            Button(
                                onClick = onOpenHudEditor,
                                colors = ButtonDefaults.buttonColors(containerColor = TacticalGold, contentColor = ObsidianBg),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("open_hud_editor_button")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("КАСТОМИЗАЦИЯ КНОПОК (РЕДАКТОР HUD)", style = MaterialTheme.typography.titleMedium)
                            }
                        }

                        item {
                            SettingsGroupCard(title = "ЧУВСТВИТЕЛЬНОСТЬ КАМЕРЫ") {
                                SettingsSliderRow(
                                    label = "Общая чувствительность",
                                    value = controls.sensitivity,
                                    range = 0.25f..3.0f,
                                    valueLabel = String.format(Locale.US, "%.2f", controls.sensitivity),
                                    onChange = { v -> onUpdateControls { it.copy(sensitivity = v) } }
                                )
                                SettingsSliderRow(
                                    label = "Чувствительность в прицеле (AWM)",
                                    value = controls.scopeSensitivity,
                                    range = 0.2f..1.5f,
                                    valueLabel = String.format(Locale.US, "%.2f", controls.scopeSensitivity),
                                    onChange = { v -> onUpdateControls { it.copy(scopeSensitivity = v) } }
                                )
                                SettingsToggleRow(
                                    title = "Ускорение прицела",
                                    subtitle = "Быстрый разворот при резком свайпе",
                                    checked = controls.aimAcceleration,
                                    onToggle = { v -> onUpdateControls { it.copy(aimAcceleration = v) } }
                                )
                                SettingsToggleRow(
                                    title = "Инверсия оси Y",
                                    subtitle = "Инвертировать вертикальное наведение",
                                    checked = controls.invertY,
                                    onToggle = { v -> onUpdateControls { it.copy(invertY = v) } }
                                )
                            }
                        }

                        item {
                            SettingsGroupCard(title = "СХЕМА УПРАВЛЕНИЯ") {
                                SettingsToggleRow(
                                    title = "Вторая кнопка огня (слева)",
                                    subtitle = "Удобно для игры в 3–4 пальца (Claw)",
                                    checked = controls.leftFireButton,
                                    onToggle = { v -> onUpdateControls { it.copy(leftFireButton = v) } }
                                )
                                SettingsToggleRow(
                                    title = "Приседание по удержанию",
                                    subtitle = if (controls.crouchHoldMode) "Режим: Удерживать кнопку" else "Режим: Нажать для переключения",
                                    checked = controls.crouchHoldMode,
                                    onToggle = { v -> onUpdateControls { it.copy(crouchHoldMode = v) } }
                                )
                            }
                        }
                    }

                    SettingsTab.CROSSHAIR -> {
                        item {
                            // Live Crosshair Preview Box
                            Surface(
                                color = TacticalSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, TacticalBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("ПРЕДПРОСМОТР ПРИЦЕЛА", style = MaterialTheme.typography.labelLarge, color = TacticalGold)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(130.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF28313D)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val cx = size.width * 0.5f
                                            val cy = size.height * 0.5f
                                            val gap = 10f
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
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            SettingsGroupCard(title = "ПАРАМЕТРЫ ПРИЦЕЛА") {
                                Text("Цвет прицела", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CrosshairColorPreset.entries.forEach { preset ->
                                        val selected = preset == controls.crosshairColor
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(Color(preset.hex))
                                                .border(
                                                    width = if (selected) 3.dp else 1.dp,
                                                    color = if (selected) TacticalGold else TacticalBorder,
                                                    shape = CircleShape
                                                )
                                                .clickable { onUpdateControls { it.copy(crosshairColor = preset) } }
                                        )
                                    }
                                }
                                SettingsSliderRow(
                                    label = "Длина линий",
                                    value = controls.crosshairSize,
                                    range = 6f..28f,
                                    valueLabel = "${controls.crosshairSize.toInt()} px",
                                    onChange = { v -> onUpdateControls { it.copy(crosshairSize = v) } }
                                )
                                SettingsSliderRow(
                                    label = "Толщина линий",
                                    value = controls.crosshairThickness,
                                    range = 1.5f..6f,
                                    valueLabel = String.format(Locale.US, "%.1f px", controls.crosshairThickness),
                                    onChange = { v -> onUpdateControls { it.copy(crosshairThickness = v) } }
                                )
                                SettingsToggleRow(
                                    title = "Точка в центре",
                                    subtitle = "Помогает при точных выстрелах в голову",
                                    checked = controls.crosshairDot,
                                    onToggle = { v -> onUpdateControls { it.copy(crosshairDot = v) } }
                                )
                                SettingsToggleRow(
                                    title = "Динамический разброс",
                                    subtitle = "Прицел расширяется при движении и стрельбе",
                                    checked = controls.dynamicCrosshair,
                                    onToggle = { v -> onUpdateControls { it.copy(dynamicCrosshair = v) } }
                                )
                            }
                        }
                    }

                    SettingsTab.VIDEO_AUDIO -> {
                        item {
                            SettingsGroupCard(title = "ЭКРАН, ЗВУК И ИНТЕРФЕЙС") {
                                SettingsToggleRow(
                                    title = "Альбомная ориентация в бою",
                                    subtitle = "Автоматически поворачивать экран горизонтально во время матча",
                                    checked = controls.combatLandscapeLock,
                                    onToggle = { v -> onUpdateControls { it.copy(combatLandscapeLock = v) } }
                                )
                                SettingsToggleRow(
                                    title = "Показывать FPS и Пинг",
                                    subtitle = "Счётчик кадров в верхнем углу во время боя",
                                    checked = controls.showFps,
                                    onToggle = { v -> onUpdateControls { it.copy(showFps = v) } }
                                )
                                SettingsToggleRow(
                                    title = "Звуковые эффекты",
                                    subtitle = "Выстрелы, попадания, таймер бомбы и кейсы",
                                    checked = controls.soundEnabled,
                                    onToggle = { v -> onUpdateControls { it.copy(soundEnabled = v) } }
                                )
                                SettingsToggleRow(
                                    title = "Вибрация (отдача)",
                                    subtitle = "Тактильная отдача при выстрелах и ножевых ударах",
                                    checked = controls.hapticsEnabled,
                                    onToggle = { v -> onUpdateControls { it.copy(hapticsEnabled = v) } }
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
fun HudLayoutEditorScreen(
    controls: ControlSettings,
    onSaveLayout: (HudLayoutConfig) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    var draftLayout by remember(controls) { mutableStateOf(controls.hudLayout) }
    var selectedElement by remember { mutableStateOf(EditableHudElement.FIRE_RIGHT) }

    fun configFor(el: EditableHudElement): HudButtonConfig = when (el) {
        EditableHudElement.JOYSTICK -> draftLayout.joystick
        EditableHudElement.FIRE_RIGHT -> draftLayout.fireRight
        EditableHudElement.FIRE_LEFT -> draftLayout.fireLeft
        EditableHudElement.JUMP -> draftLayout.jump
        EditableHudElement.CROUCH -> draftLayout.crouch
        EditableHudElement.RELOAD -> draftLayout.reload
        EditableHudElement.SCOPE -> draftLayout.scope
    }

    fun updateElement(el: EditableHudElement, transform: (HudButtonConfig) -> HudButtonConfig) {
        draftLayout = when (el) {
            EditableHudElement.JOYSTICK -> draftLayout.copy(joystick = transform(draftLayout.joystick))
            EditableHudElement.FIRE_RIGHT -> draftLayout.copy(fireRight = transform(draftLayout.fireRight))
            EditableHudElement.FIRE_LEFT -> draftLayout.copy(fireLeft = transform(draftLayout.fireLeft))
            EditableHudElement.JUMP -> draftLayout.copy(jump = transform(draftLayout.jump))
            EditableHudElement.CROUCH -> draftLayout.copy(crouch = transform(draftLayout.crouch))
            EditableHudElement.RELOAD -> draftLayout.copy(reload = transform(draftLayout.reload))
            EditableHudElement.SCOPE -> draftLayout.copy(scope = transform(draftLayout.scope))
        }
    }

    val selCfg = configFor(selectedElement)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF161D26))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Simulated background grid
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 64f
            var x = 0f
            while (x < size.width) {
                drawLine(Color.White.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, size.height))
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y))
                y += step
            }
        }

        // Top Inspector Panel
        Surface(
            color = ObsidianBg.copy(alpha = 0.92f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, TacticalGold),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(10.dp)
                .fillMaxWidth(0.96f)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ПЕРЕТАСКИВАЙТЕ КНОПКИ • ${selectedElement.labelRu}", style = MaterialTheme.typography.titleMedium, color = TacticalGold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { draftLayout = HudLayoutConfig() }) {
                            Text("СБРОС", color = DangerRed)
                        }
                        Button(
                            onClick = {
                                onSaveLayout(draftLayout)
                                onClose()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOnline, contentColor = ObsidianBg)
                        ) {
                            Text("СОХРАНИТЬ")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Размер: ${(selCfg.scale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        Slider(
                            value = selCfg.scale,
                            onValueChange = { s -> updateElement(selectedElement) { it.copy(scale = s) } },
                            valueRange = 0.65f..1.55f
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Прозрачность: ${(selCfg.alpha * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        Slider(
                            value = selCfg.alpha,
                            onValueChange = { a -> updateElement(selectedElement) { it.copy(alpha = a) } },
                            valueRange = 0.35f..1.0f
                        )
                    }
                }
            }
        }

        // Draggable Joystick
        DraggableHudToken(
            alignment = Alignment.BottomStart,
            basePaddingStart = 20.dp,
            basePaddingBottom = 24.dp,
            cfg = draftLayout.joystick,
            selected = selectedElement == EditableHudElement.JOYSTICK,
            onSelect = { selectedElement = EditableHudElement.JOYSTICK },
            onDrag = { dx, dy -> updateElement(EditableHudElement.JOYSTICK) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } }
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg.copy(alpha = 0.55f))
                    .border(2.dp, TacticalGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("ДВИЖ.", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
        }

        // Draggable Right Fire
        DraggableHudToken(
            alignment = Alignment.BottomEnd,
            basePaddingEnd = 20.dp,
            basePaddingBottom = 24.dp,
            cfg = draftLayout.fireRight,
            selected = selectedElement == EditableHudElement.FIRE_RIGHT,
            onSelect = { selectedElement = EditableHudElement.FIRE_RIGHT },
            onDrag = { dx, dy -> updateElement(EditableHudElement.FIRE_RIGHT) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } }
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(DangerRed.copy(alpha = 0.75f))
                    .border(2.dp, TacticalGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("ОГОНЬ", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
        }

        // Optional Draggable Left Fire
        if (controls.leftFireButton) {
            DraggableHudToken(
                alignment = Alignment.CenterStart,
                basePaddingStart = 20.dp,
                cfg = draftLayout.fireLeft,
                selected = selectedElement == EditableHudElement.FIRE_LEFT,
                onSelect = { selectedElement = EditableHudElement.FIRE_LEFT },
                onDrag = { dx, dy -> updateElement(EditableHudElement.FIRE_LEFT) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } }
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(DangerRed.copy(alpha = 0.72f))
                        .border(2.dp, CtCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("ОГОНЬ L", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }
        }

        // Draggable Crouch
        DraggableHudToken(
            alignment = Alignment.BottomStart,
            basePaddingStart = 148.dp,
            basePaddingBottom = 30.dp,
            cfg = draftLayout.crouch,
            selected = selectedElement == EditableHudElement.CROUCH,
            onSelect = { selectedElement = EditableHudElement.CROUCH },
            onDrag = { dx, dy -> updateElement(EditableHudElement.CROUCH) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } }
        ) {
            HudEditorChip("ПРИСЕД")
        }

        // Draggable Jump
        DraggableHudToken(
            alignment = Alignment.BottomEnd,
            basePaddingEnd = 122.dp,
            basePaddingBottom = 30.dp,
            cfg = draftLayout.jump,
            selected = selectedElement == EditableHudElement.JUMP,
            onSelect = { selectedElement = EditableHudElement.JUMP },
            onDrag = { dx, dy -> updateElement(EditableHudElement.JUMP) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } }
        ) {
            HudEditorChip("ПРЫЖОК")
        }

        // Draggable Reload
        DraggableHudToken(
            alignment = Alignment.BottomEnd,
            basePaddingEnd = 122.dp,
            basePaddingBottom = 86.dp,
            cfg = draftLayout.reload,
            selected = selectedElement == EditableHudElement.RELOAD,
            onSelect = { selectedElement = EditableHudElement.RELOAD },
            onDrag = { dx, dy -> updateElement(EditableHudElement.RELOAD) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } }
        ) {
            HudEditorChip("ПЕРЕЗАР.")
        }

        // Draggable Scope
        DraggableHudToken(
            alignment = Alignment.BottomEnd,
            basePaddingEnd = 24.dp,
            basePaddingBottom = 132.dp,
            cfg = draftLayout.scope,
            selected = selectedElement == EditableHudElement.SCOPE,
            onSelect = { selectedElement = EditableHudElement.SCOPE },
            onDrag = { dx, dy -> updateElement(EditableHudElement.SCOPE) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } }
        ) {
            HudEditorChip("ПРИЦЕЛ")
        }
    }
}

@Composable
private fun BoxScope.DraggableHudToken(
    alignment: Alignment,
    basePaddingStart: androidx.compose.ui.unit.Dp = 0.dp,
    basePaddingEnd: androidx.compose.ui.unit.Dp = 0.dp,
    basePaddingBottom: androidx.compose.ui.unit.Dp = 0.dp,
    cfg: HudButtonConfig,
    selected: Boolean,
    onSelect: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .align(alignment)
            .padding(start = basePaddingStart, end = basePaddingEnd, bottom = basePaddingBottom)
            .offset { IntOffset(cfg.offsetX.roundToInt(), cfg.offsetY.roundToInt()) }
            .scale(cfg.scale)
            .alpha(cfg.alpha)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) EmeraldOnline else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { onSelect() }
                ) { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            }
            .clickable { onSelect() }
    ) {
        content()
    }
}

@Composable
private fun HudEditorChip(label: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianBg.copy(alpha = 0.8f))
            .border(1.5.dp, TacticalBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
    }
}

@Composable
private fun SettingsGroupCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = TacticalSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TacticalBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = TacticalGold)
            content()
        }
    }
}

@Composable
private fun SettingsSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = TacticalGold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = TacticalGold, activeTrackColor = TacticalGold)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = TacticalGold)
        )
    }
}
