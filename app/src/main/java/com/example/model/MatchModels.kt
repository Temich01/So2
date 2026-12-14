package com.example.model

enum class GameMode(
    val titleRu: String,
    val subtitleRu: String,
    val maxPerTeam: Int,
    val roundsToWin: Int,
    val hasBomb: Boolean,
    val isRanked: Boolean,
    val isAllies: Boolean,
    val respawnOnDeath: Boolean
) {
    COMPETITIVE_MM(
        titleRu = "Соревновательный (ММ)",
        subtitleRu = "5v5 • Закладка бомбы • До 9 побед • Влияет на звание ММ",
        maxPerTeam = 5,
        roundsToWin = 9,
        hasBomb = true,
        isRanked = true,
        isAllies = false,
        respawnOnDeath = false
    ),
    ALLIES_2V2(
        titleRu = "Союзники (2v2)",
        subtitleRu = "2v2 • Быстрый тактический бой • До 6 побед • Звание Союзников",
        maxPerTeam = 2,
        roundsToWin = 6,
        hasBomb = true,
        isRanked = true,
        isAllies = true,
        respawnOnDeath = false
    ),
    DEFUSE_CASUAL(
        titleRu = "Закладка бомбы",
        subtitleRu = "5v5 • Классический режим без потери звания • До 6 побед",
        maxPerTeam = 5,
        roundsToWin = 6,
        hasBomb = true,
        isRanked = false,
        isAllies = false,
        respawnOnDeath = false
    ),
    TEAM_DEATHMATCH(
        titleRu = "Командный бой",
        subtitleRu = "5v5 • Мгновенное возрождение • Первый до 35 фрагов",
        maxPerTeam = 5,
        roundsToWin = 1,
        hasBomb = false,
        isRanked = false,
        isAllies = false,
        respawnOnDeath = true
    )
}

enum class GameMapId(
    val title: String,
    val subtitleRu: String,
    val skyTopColor: Int,
    val skyBottomColor: Int,
    val floorColor: Int,
    val wallColor: Int,
    val trimColor: Int
) {
    SANDSTONE(
        title = "Sandstone",
        subtitleRu = "Песчаный город • Арки, Мид, Точки A и B",
        skyTopColor = 0x4A90E2,
        skyBottomColor = 0xE6C999,
        floorColor = 0xC8A97E,
        wallColor = 0xD6B88D,
        trimColor = 0x8C6B43
    ),
    PROVINCE(
        title = "Province",
        subtitleRu = "Средиземноморские улочки • Перепады высот",
        skyTopColor = 0x357ABD,
        skyBottomColor = 0xD9E4F5,
        floorColor = 0x8F8A82,
        wallColor = 0xC9B99B,
        trimColor = 0x6E5B4B
    ),
    RUST(
        title = "Rust",
        subtitleRu = "Промзона и контейнеры • Плотный ближний бой",
        skyTopColor = 0x485868,
        skyBottomColor = 0x9AA9B8,
        floorColor = 0x5E646B,
        wallColor = 0x7A4B3A,
        trimColor = 0x33475B
    )
}

enum class BotDifficulty(
    val titleRu: String,
    val descRu: String,
    val reactionMs: Long,
    val aimInaccuracyDeg: Float,
    val headshotChance: Float,
    val strafeChance: Float,
    val smartTactics: Boolean
) {
    WEAK("Слабые", "Медленная реакция, неточный прицел", 650L, 7.5f, 0.08f, 0.15f, false),
    MEDIUM("Средние", "Уверенная стрельба, базовые ротации", 420L, 4.2f, 0.18f, 0.45f, false),
    STRONG("Сильные", "Контр-стрейфы, плотные зажимы, фланги", 250L, 2.2f, 0.32f, 0.78f, true),
    SMART("Умные (Про)", "Тактический ИИ: укрытия, ретейк, фейк-дефьюз", 170L, 1.3f, 0.44f, 0.92f, true)
}

data class LobbyMember(
    val id: String,
    val nickname: String,
    val team: TeamSide,
    val isHost: Boolean,
    val isBot: Boolean,
    val rankName: String,
    val isReady: Boolean = true
)

data class DiscoveredLobby(
    val lobbyId: String,
    val hostName: String,
    val hostIp: String,
    val port: Int,
    val mode: GameMode,
    val map: GameMapId,
    val botDifficulty: BotDifficulty,
    val playerCount: Int,
    val maxPlayers: Int,
    val lastSeenMs: Long = System.currentTimeMillis()
)
