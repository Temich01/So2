package com.example.model

import androidx.compose.ui.graphics.Color

data class RankTier(
    val index: Int,
    val nameRu: String,
    val shortName: String,
    val minMmr: Int,
    val primaryColor: Color,
    val accentColor: Color,
    val stars: Int
)

object RankCatalog {
    val ranks: List<RankTier> = listOf(
        RankTier(0, "Bronze I", "B1", 0, Color(0xFF8D6E63), Color(0xFFBCAAA4), 1),
        RankTier(1, "Bronze II", "B2", 150, Color(0xFF8D6E63), Color(0xFFD7CCC8), 2),
        RankTier(2, "Bronze III", "B3", 300, Color(0xFFA1887F), Color(0xFFEFEBE9), 3),
        RankTier(3, "Bronze IV", "B4", 450, Color(0xFFA1887F), Color(0xFFFFCCBC), 4),
        RankTier(4, "Silver I", "S1", 600, Color(0xFF90A4AE), Color(0xFFCFD8DC), 1),
        RankTier(5, "Silver II", "S2", 750, Color(0xFF90A4AE), Color(0xFFECEFF1), 2),
        RankTier(6, "Silver III", "S3", 900, Color(0xFFB0BEC5), Color(0xFFFFFFFF), 3),
        RankTier(7, "Silver IV", "S4", 1050, Color(0xFFB0BEC5), Color(0xFFE0F7FA), 4),
        RankTier(8, "Gold I", "G1", 1200, Color(0xFFFFB300), Color(0xFFFFE082), 1),
        RankTier(9, "Gold II", "G2", 1350, Color(0xFFFFB300), Color(0xFFFFF8E1), 2),
        RankTier(10, "Gold III", "G3", 1500, Color(0xFFFFCA28), Color(0xFFFFECB3), 3),
        RankTier(11, "Gold IV", "G4", 1650, Color(0xFFFFD54F), Color(0xFFFFFFFF), 4),
        RankTier(12, "Phoenix", "PHX", 1800, Color(0xFFFF5722), Color(0xFFFFAB91), 1),
        RankTier(13, "Ranger", "RNG", 1950, Color(0xFF26A69A), Color(0xFF80CBC4), 2),
        RankTier(14, "Champion", "CMP", 2100, Color(0xFF42A5F5), Color(0xFF90CAF9), 3),
        RankTier(15, "Master", "MST", 2250, Color(0xFFAB47BC), Color(0xFFE1BEE7), 4),
        RankTier(16, "Elite", "ELT", 2400, Color(0xFFEC407A), Color(0xFFF8BBD0), 5),
        RankTier(17, "The Legend", "LGD", 2600, Color(0xFFFF1744), Color(0xFFFFD740), 6)
    )

    fun rankForMmr(mmr: Int): RankTier {
        return ranks.lastOrNull { mmr >= it.minMmr } ?: ranks.first()
    }

    fun nextRank(current: RankTier): RankTier? {
        return ranks.getOrNull(current.index + 1)
    }
}

data class MatchHistoryEntry(
    val id: String,
    val modeName: String,
    val mapName: String,
    val scoreCt: Int,
    val scoreT: Int,
    val playerSide: TeamSide,
    val won: Boolean,
    val kills: Int,
    val deaths: Int,
    val mmrDelta: Int,
    val timestamp: Long
)

enum class CrosshairColorPreset(val labelRu: String, val hex: Long) {
    GREEN("Зелёный", 0xFF00FF88),
    CYAN("Голубой", 0xFF00E5FF),
    YELLOW("Жёлтый", 0xFFFFD54F),
    RED("Красный", 0xFFFF3B4E),
    WHITE("Белый", 0xFFFFFFFF)
}

data class HudButtonConfig(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1.0f,
    val alpha: Float = 0.85f
)

data class HudLayoutConfig(
    val joystick: HudButtonConfig = HudButtonConfig(),
    val fireRight: HudButtonConfig = HudButtonConfig(),
    val fireLeft: HudButtonConfig = HudButtonConfig(),
    val jump: HudButtonConfig = HudButtonConfig(),
    val crouch: HudButtonConfig = HudButtonConfig(),
    val reload: HudButtonConfig = HudButtonConfig(),
    val scope: HudButtonConfig = HudButtonConfig()
)

data class ControlSettings(
    val sensitivity: Float = 1.0f,
    val scopeSensitivity: Float = 0.55f,
    val aimAcceleration: Boolean = true,
    val invertY: Boolean = false,
    val leftFireButton: Boolean = false,
    val crouchHoldMode: Boolean = false,
    val combatLandscapeLock: Boolean = false,
    val showFps: Boolean = true,
    val crosshairColor: CrosshairColorPreset = CrosshairColorPreset.GREEN,
    val crosshairSize: Float = 14f,
    val crosshairThickness: Float = 3f,
    val crosshairDot: Boolean = true,
    val dynamicCrosshair: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val hudLayout: HudLayoutConfig = HudLayoutConfig()
)

data class PlayerProfile(
    val playerId: String = "local_player",
    val nickname: String = "Operative_01",
    val level: Int = 1,
    val xp: Int = 0,
    val silver: Int = 2800,
    val gold: Int = 350,
    val mmMmr: Int = 650,       // Starts at Silver I
    val alliesMmr: Int = 650,   // Starts at Silver I
    val matchesPlayed: Int = 0,
    val matchesWon: Int = 0,
    val totalKills: Int = 0,
    val totalDeaths: Int = 0,
    val totalHeadshots: Int = 0,
    val bombsPlanted: Int = 0,
    val bombsDefused: Int = 0,
    val ownedSkins: List<OwnedSkin> = emptyList(),
    val equippedSkins: Map<String, String> = emptyMap(), // weaponId -> skinId
    val history: List<MatchHistoryEntry> = emptyList(),
    val controls: ControlSettings = ControlSettings()
) {
    val sensitivity: Float get() = controls.sensitivity
    val soundEnabled: Boolean get() = controls.soundEnabled
    val hapticsEnabled: Boolean get() = controls.hapticsEnabled
    val dynamicCrosshair: Boolean get() = controls.dynamicCrosshair

    val mmRank: RankTier get() = RankCatalog.rankForMmr(mmMmr)
    val alliesRank: RankTier get() = RankCatalog.rankForMmr(alliesMmr)
    val kdRatio: Float get() = if (totalDeaths == 0) totalKills.toFloat() else totalKills.toFloat() / totalDeaths
    val headshotPercent: Int get() = if (totalKills == 0) 0 else ((totalHeadshots * 100f) / totalKills).toInt()
    val xpToNextLevel: Int get() = 500 + (level - 1) * 250
}
