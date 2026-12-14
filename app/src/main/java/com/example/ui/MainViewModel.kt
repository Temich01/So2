package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.ProfileRepository
import com.example.game.GameSimulation
import com.example.game.HudSnapshot
import com.example.model.*
import com.example.network.LanMultiplayerManager
import com.example.network.LobbyRoomState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

enum class MainTab(val titleRu: String) {
    HOME("БОЙ"),
    LOBBY("ЛОББИ"),
    INVENTORY("ИНВЕНТАРЬ"),
    CASES("КЕЙСЫ"),
    PROFILE("ПРОФИЛЬ")
}

data class MatchSummaryResult(
    val won: Boolean,
    val scoreCt: Int,
    val scoreT: Int,
    val mode: GameMode,
    val map: GameMapId,
    val kills: Int,
    val deaths: Int,
    val headshots: Int,
    val mmrBefore: Int,
    val mmrAfter: Int,
    val silverEarned: Int,
    val goldEarned: Int,
    val xpEarned: Int
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ProfileRepository(application)
    val lanManager = LanMultiplayerManager(application)
    val soundEngine = SoundEngine()

    val profile: StateFlow<PlayerProfile> = repo.profileFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerProfile())

    val lobbyState: StateFlow<LobbyRoomState> = lanManager.lobbyState
    val discoveredLobbies: StateFlow<List<DiscoveredLobby>> = lanManager.discoveredLobbies

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedMode = MutableStateFlow(GameMode.COMPETITIVE_MM)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    private val _selectedMap = MutableStateFlow(GameMapId.SANDSTONE)
    val selectedMap: StateFlow<GameMapId> = _selectedMap.asStateFlow()

    private val _selectedDifficulty = MutableStateFlow(BotDifficulty.SMART)
    val selectedDifficulty: StateFlow<BotDifficulty> = _selectedDifficulty.asStateFlow()

    private val _selectedSide = MutableStateFlow(TeamSide.CT)
    val selectedSide: StateFlow<TeamSide> = _selectedSide.asStateFlow()

    private val _activeSimulation = MutableStateFlow<GameSimulation?>(null)
    val activeSimulation: StateFlow<GameSimulation?> = _activeSimulation.asStateFlow()

    private val _hudState = MutableStateFlow(HudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    private val _matchSummary = MutableStateFlow<MatchSummaryResult?>(null)
    val matchSummary: StateFlow<MatchSummaryResult?> = _matchSummary.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _showHudEditor = MutableStateFlow(false)
    val showHudEditor: StateFlow<Boolean> = _showHudEditor.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureInitialized()
            profile.collect { p ->
                soundEngine.enabled = p.soundEnabled
            }
        }
        viewModelScope.launch {
            lanManager.matchStartSignal.collect { room ->
                launchMatchWithLobby(room)
            }
        }
        viewModelScope.launch {
            lanManager.incomingSnapshots.collect { snap ->
                _activeSimulation.value?.applyHostSnapshot(snap)
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        if (tab == MainTab.LOBBY) {
            lanManager.startDiscovery()
        }
    }

    fun setMode(mode: GameMode) {
        _selectedMode.value = mode
        if (lobbyState.value.isHost) {
            lanManager.updateHostConfig(mode, _selectedMap.value, _selectedDifficulty.value)
        }
    }

    fun setMap(map: GameMapId) {
        _selectedMap.value = map
        if (lobbyState.value.isHost) {
            lanManager.updateHostConfig(_selectedMode.value, map, _selectedDifficulty.value)
        }
    }

    fun setDifficulty(diff: BotDifficulty) {
        _selectedDifficulty.value = diff
        if (lobbyState.value.isHost) {
            lanManager.updateHostConfig(_selectedMode.value, _selectedMap.value, diff)
        }
    }

    fun setPreferredSide(side: TeamSide) {
        _selectedSide.value = side
    }

    fun startSoloBotMatch() {
        val p = profile.value
        val soloMember = LobbyMember(
            id = p.playerId,
            nickname = p.nickname,
            team = _selectedSide.value,
            isHost = true,
            isBot = false,
            rankName = p.mmRank.shortName
        )
        val baseRoom = LobbyRoomState(
            lobbyId = "solo",
            isHost = true,
            hostIp = "127.0.0.1",
            mode = _selectedMode.value,
            map = _selectedMap.value,
            botDifficulty = _selectedDifficulty.value,
            members = listOf(soloMember),
            isConnected = false
        )
        val fullRoster = lanManager.buildFullRoster(baseRoom)
        launchMatchWithLobby(baseRoom.copy(members = fullRoster))
    }

    fun createLanLobby() {
        lanManager.hostLobby(
            profile = profile.value,
            mode = _selectedMode.value,
            map = _selectedMap.value,
            botDifficulty = _selectedDifficulty.value
        )
    }

    fun joinLanLobby(ip: String) {
        lanManager.joinLobby(
            hostIp = ip.trim(),
            profile = profile.value,
            preferredTeam = _selectedSide.value
        )
    }

    fun switchMyLobbyTeam(team: TeamSide) {
        _selectedSide.value = team
        lanManager.switchMyTeam(profile.value.playerId, team)
    }

    fun startLanMatch() {
        lanManager.startMatchFromHost()
    }

    fun leaveLanLobby() {
        lanManager.leaveLobby()
    }

    private fun launchMatchWithLobby(room: LobbyRoomState) {
        _matchSummary.value = null
        val sim = GameSimulation(
            lobbyState = room,
            localProfile = profile.value,
            soundEngine = soundEngine,
            lanManager = lanManager,
            onVibrate = { ms -> triggerHaptic(ms) },
            onMatchFinished = { finalHud -> handleMatchCompleted(room, finalHud) }
        )
        _activeSimulation.value = sim
        _hudState.value = sim.buildHudSnapshot()
    }

    fun updateHudFromRenderer(snapshot: HudSnapshot) {
        _hudState.value = snapshot
    }

    fun exitMatchEarly() {
        _activeSimulation.value = null
        if (lobbyState.value.isConnected) {
            lanManager.leaveLobby()
        }
    }

    fun dismissMatchSummary() {
        _matchSummary.value = null
        _activeSimulation.value = null
    }

    private fun handleMatchCompleted(room: LobbyRoomState, hud: HudSnapshot) {
        if (hud.localTeam == TeamSide.SPECTATOR) return
        val won = hud.matchWon == true
        val cur = profile.value
        val mmrBefore = if (room.mode.isAllies) cur.alliesMmr else cur.mmMmr
        val perfBonus = ((hud.localKills - hud.localDeaths) * 2).coerceIn(-10, 18)
        val mmrDelta = if (!room.mode.isRanked) {
            0
        } else if (won) {
            (28 + perfBonus).coerceIn(18, 52)
        } else {
            (-22 + perfBonus).coerceIn(-35, -8)
        }
        val mmrAfter = (mmrBefore + mmrDelta).coerceAtLeast(0)
        val silverEarned = (if (won) 240 else 110) + hud.localKills * 12
        val goldEarned = if (won && room.mode.isRanked) 25 else if (won) 10 else 0
        val xpEarned = (if (won) 180 else 90) + hud.localKills * 15

        val summary = MatchSummaryResult(
            won = won,
            scoreCt = hud.scoreCt,
            scoreT = hud.scoreT,
            mode = room.mode,
            map = room.map,
            kills = hud.localKills,
            deaths = hud.localDeaths,
            headshots = hud.localHeadshots,
            mmrBefore = mmrBefore,
            mmrAfter = mmrAfter,
            silverEarned = silverEarned,
            goldEarned = goldEarned,
            xpEarned = xpEarned
        )
        _matchSummary.value = summary

        viewModelScope.launch {
            repo.updateProfile { p ->
                var newXp = p.xp + xpEarned
                var newLevel = p.level
                while (newXp >= 500 + (newLevel - 1) * 250) {
                    newXp -= (500 + (newLevel - 1) * 250)
                    newLevel++
                }
                val entry = MatchHistoryEntry(
                    id = UUID.randomUUID().toString().take(8),
                    modeName = room.mode.titleRu,
                    mapName = room.map.title,
                    scoreCt = hud.scoreCt,
                    scoreT = hud.scoreT,
                    playerSide = hud.localTeam,
                    won = won,
                    kills = hud.localKills,
                    deaths = hud.localDeaths,
                    mmrDelta = mmrDelta,
                    timestamp = System.currentTimeMillis()
                )
                p.copy(
                    level = newLevel,
                    xp = newXp,
                    silver = p.silver + silverEarned,
                    gold = p.gold + goldEarned,
                    mmMmr = if (room.mode.isRanked && !room.mode.isAllies) mmrAfter else p.mmMmr,
                    alliesMmr = if (room.mode.isRanked && room.mode.isAllies) mmrAfter else p.alliesMmr,
                    matchesPlayed = p.matchesPlayed + 1,
                    matchesWon = p.matchesWon + if (won) 1 else 0,
                    totalKills = p.totalKills + hud.localKills,
                    totalDeaths = p.totalDeaths + hud.localDeaths,
                    totalHeadshots = p.totalHeadshots + hud.localHeadshots,
                    bombsPlanted = p.bombsPlanted + hud.plantsByLocal,
                    bombsDefused = p.bombsDefused + hud.defusesByLocal,
                    history = (listOf(entry) + p.history).take(25)
                )
            }
        }
    }

    fun rollCaseDrop(caseDef: CaseDef, useGold: Boolean): WeaponSkin? {
        val cur = profile.value
        if (useGold && cur.gold < caseDef.priceGold) return null
        if (!useGold && cur.silver < caseDef.priceSilver) return null

        val pool = caseDef.skinPoolIds.map { WeaponCatalog.skinById(it) }
        val totalWeight = pool.sumOf { it.rarity.weight }
        var roll = Random.nextInt(totalWeight.coerceAtLeast(1))
        var chosen = pool.last()
        for (skin in pool) {
            roll -= skin.rarity.weight
            if (roll < 0) {
                chosen = skin
                break
            }
        }

        val wonSkin = chosen
        viewModelScope.launch {
            delay(150L)
            repo.updateProfile { p ->
                val newItem = OwnedSkin(
                    instanceId = UUID.randomUUID().toString().take(10),
                    skinId = wonSkin.id,
                    statTrackKills = if (Random.nextFloat() < 0.12f && wonSkin.rarity.ordinal >= SkinRarity.RARE.ordinal) 1 else 0
                )
                p.copy(
                    gold = if (useGold) p.gold - caseDef.priceGold else p.gold,
                    silver = if (!useGold) p.silver - caseDef.priceSilver else p.silver,
                    ownedSkins = listOf(newItem) + p.ownedSkins
                )
            }
        }
        return wonSkin
    }

    fun equipSkin(skin: WeaponSkin) {
        viewModelScope.launch {
            repo.updateProfile { p ->
                val nextMap = p.equippedSkins.toMutableMap()
                nextMap[skin.weaponId] = skin.id
                p.copy(equippedSkins = nextMap)
            }
        }
    }

    fun sellOwnedSkin(owned: OwnedSkin) {
        val skin = WeaponCatalog.skinById(owned.skinId)
        val sellGold = (skin.marketPriceGold * 0.7f).toInt().coerceAtLeast(1)
        viewModelScope.launch {
            repo.updateProfile { p ->
                val remaining = p.ownedSkins.filterNot { it.instanceId == owned.instanceId }
                p.copy(
                    gold = p.gold + sellGold,
                    ownedSkins = remaining
                )
            }
        }
    }

    fun updateNickname(name: String) {
        val clean = name.trim().take(16).ifEmpty { "Operative" }
        viewModelScope.launch {
            repo.updateProfile { it.copy(nickname = clean) }
        }
    }

    fun openSettings() {
        _showSettings.value = true
    }

    fun closeSettings() {
        _showSettings.value = false
    }

    fun openHudEditor() {
        _showHudEditor.value = true
    }

    fun closeHudEditor() {
        _showHudEditor.value = false
    }

    fun updateControls(transform: (ControlSettings) -> ControlSettings) {
        viewModelScope.launch {
            repo.updateProfile { p ->
                p.copy(controls = transform(p.controls))
            }
        }
    }

    fun resetControls() {
        viewModelScope.launch {
            repo.updateProfile { p ->
                p.copy(controls = ControlSettings())
            }
        }
    }

    fun updateSettings(
        sensitivity: Float? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        dynamicCrosshair: Boolean? = null
    ) {
        updateControls { c ->
            c.copy(
                sensitivity = sensitivity ?: c.sensitivity,
                soundEnabled = soundEnabled ?: c.soundEnabled,
                hapticsEnabled = hapticsEnabled ?: c.hapticsEnabled,
                dynamicCrosshair = dynamicCrosshair ?: c.dynamicCrosshair
            )
        }
    }

    private fun triggerHaptic(durationMs: Long) {
        if (!profile.value.hapticsEnabled) return
        runCatching {
            val ctx = getApplication<Application>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(durationMs)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        lanManager.stopDiscovery()
        lanManager.leaveLobby()
    }
}
