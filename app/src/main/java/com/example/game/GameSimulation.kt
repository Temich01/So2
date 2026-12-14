package com.example.game

import com.example.audio.SoundEngine
import com.example.model.*
import com.example.network.LanMultiplayerManager
import com.example.network.LobbyRoomState
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.*
import kotlin.random.Random

enum class RoundPhase(val labelRu: String) {
    FREEZE_BUY("ЗАКУПКА"),
    LIVE("РАУНД"),
    ROUND_END("КОНЕЦ РАУНДА"),
    MATCH_OVER("МАТЧ ЗАВЕРШЁН")
}

enum class BombState {
    CARRIED,
    DROPPED,
    PLANTED,
    DEFUSED,
    EXPLODED
}

data class KillFeedEntry(
    val id: Long,
    val killerName: String,
    val killerTeam: TeamSide,
    val victimName: String,
    val victimTeam: TeamSide,
    val weaponName: String,
    val headshot: Boolean,
    val createdAtMs: Long
)

enum class SpectatorCameraMode(val labelRu: String) {
    FIRST_PERSON("1-е лицо"),
    THIRD_PERSON("3-е лицо"),
    FREE_CAM("Свободная")
}

data class BulletTracer(
    val x1: Float,
    val y1: Float,
    val z1: Float,
    val x2: Float,
    val y2: Float,
    val z2: Float,
    val colorRgb: Int,
    val expiresAtMs: Long
)

data class ImpactSpark(
    val x: Float,
    val y: Float,
    val z: Float,
    val colorRgb: Int,
    val expiresAtMs: Long
)

class CombatEntity(
    val id: String,
    val nickname: String,
    val team: TeamSide,
    val isBot: Boolean,
    val isLocal: Boolean
) {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var yaw: Float = 0f
    var pitch: Float = 0f
    var hp: Float = 100f
    var armor: Float = 0f
    var hasHelmet: Boolean = false
    var hasDefuseKit: Boolean = false
    var money: Int = 800
    var alive: Boolean = true
    var hasBomb: Boolean = false

    var primaryWeaponId: String? = null
    var secondaryWeaponId: String = if (team == TeamSide.CT) "usp" else "g22"
    var activeSlot: Int = 1 // 0=primary, 1=secondary, 2=knife
    var equippedSkins: Map<String, String> = emptyMap()

    var magAmmo: Int = 12
    var reserveAmmo: Int = 36
    var primaryMag: Int = 0
    var primaryReserve: Int = 0
    var secondaryMag: Int = 12
    var secondaryReserve: Int = 36

    var isReloading: Boolean = false
    var reloadEndMs: Long = 0L
    var fireCooldownUntilMs: Long = 0L

    var isCrouching: Boolean = false
    var isScoped: Boolean = false
    var walkBobPhase: Float = 0f
    var recoilKickPitch: Float = 0f
    var recoilKickYaw: Float = 0f
    var sprayShots: Int = 0
    var lastShotMs: Long = 0L
    var muzzleFlashUntilMs: Long = 0L
    var inspectUntilMs: Long = 0L
    var hurtFlashUntilMs: Long = 0L

    var kills: Int = 0
    var deaths: Int = 0
    var headshots: Int = 0
    var plantProgress: Float = 0f
    var defuseProgress: Float = 0f
    var respawnAtMs: Long = 0L

    fun currentWeaponId(): String {
        return when (activeSlot) {
            0 -> primaryWeaponId ?: secondaryWeaponId
            1 -> secondaryWeaponId
            else -> "knife"
        }
    }

    fun currentWeaponDef(): WeaponDef = WeaponCatalog.weaponById(currentWeaponId())

    fun currentSkin(): WeaponSkin {
        val wid = currentWeaponId()
        val skinId = equippedSkins[wid]
        return if (skinId != null) WeaponCatalog.skinById(skinId) else WeaponCatalog.defaultSkinForWeapon(wid)
    }

    fun switchSlot(slot: Int) {
        if (slot == 0 && primaryWeaponId == null) return
        if (slot == activeSlot) return
        // Save current mag
        if (activeSlot == 0) {
            primaryMag = magAmmo
            primaryReserve = reserveAmmo
        } else if (activeSlot == 1) {
            secondaryMag = magAmmo
            secondaryReserve = reserveAmmo
        }
        activeSlot = slot
        isReloading = false
        isScoped = false
        when (slot) {
            0 -> {
                magAmmo = primaryMag
                reserveAmmo = primaryReserve
            }
            1 -> {
                magAmmo = secondaryMag
                reserveAmmo = secondaryReserve
            }
            else -> {
                magAmmo = 1
                reserveAmmo = 0
            }
        }
    }

    fun startReload(nowMs: Long) {
        val def = currentWeaponDef()
        if (activeSlot == 2 || isReloading || magAmmo >= def.magSize || reserveAmmo <= 0) return
        isReloading = true
        isScoped = false
        reloadEndMs = nowMs + def.reloadMs
    }

    fun eyeHeight(): Float = if (isCrouching) 1.05f else 1.55f
}

data class HudSnapshot(
    val roundNumber: Int = 1,
    val scoreCt: Int = 0,
    val scoreT: Int = 0,
    val roundPhase: RoundPhase = RoundPhase.FREEZE_BUY,
    val phaseTimeLeftSec: Int = 5,
    val bannerText: String = "",
    val hp: Int = 100,
    val armor: Int = 0,
    val hasHelmet: Boolean = false,
    val hasDefuseKit: Boolean = false,
    val money: Int = 800,
    val weaponName: String = "USP",
    val skinName: String = "Standard",
    val activeSlot: Int = 1,
    val primaryWeaponName: String? = null,
    val secondaryWeaponName: String = "USP",
    val magAmmo: Int = 12,
    val reserveAmmo: Int = 36,
    val isReloading: Boolean = false,
    val isScoped: Boolean = false,
    val isCrouching: Boolean = false,
    val hasBomb: Boolean = false,
    val canPlantBomb: Boolean = false,
    val canDefuseBomb: Boolean = false,
    val canOpenBuyMenu: Boolean = true,
    val bombState: BombState = BombState.CARRIED,
    val bombTimerSec: Int = 40,
    val plantProgress: Float = 0f,
    val defuseProgress: Float = 0f,
    val crosshairSpreadPx: Float = 10f,
    val hitMarkerTimeMs: Long = 0L,
    val hitMarkerHeadshot: Boolean = false,
    val killFeed: List<KillFeedEntry> = emptyList(),
    val scoreboard: List<CombatEntitySnapshot> = emptyList(),
    val localTeam: TeamSide = TeamSide.CT,
    val localAlive: Boolean = true,
    val localYaw: Float = 0f,
    val localKills: Int = 0,
    val localDeaths: Int = 0,
    val localHeadshots: Int = 0,
    val plantsByLocal: Int = 0,
    val defusesByLocal: Int = 0,
    val isSpectating: Boolean = false,
    val spectatorMode: SpectatorCameraMode = SpectatorCameraMode.FIRST_PERSON,
    val spectatedId: String? = null,
    val spectatedName: String = "",
    val spectatedTeam: TeamSide = TeamSide.CT,
    val spectatedHp: Int = 0,
    val spectatedArmor: Int = 0,
    val spectatedWeapon: String = "",
    val spectatedAmmo: String = "",
    val spectatedKills: Int = 0,
    val spectatedDeaths: Int = 0,
    val spectatorCount: Int = 0,
    val recentShooterIds: Set<String> = emptySet(),
    val matchWon: Boolean? = null
)

data class CombatEntitySnapshot(
    val id: String,
    val nickname: String,
    val team: TeamSide,
    val isBot: Boolean,
    val alive: Boolean,
    val kills: Int,
    val deaths: Int,
    val hp: Int,
    val money: Int
)

class GameSimulation(
    val lobbyState: LobbyRoomState,
    val localProfile: PlayerProfile,
    val soundEngine: SoundEngine,
    val lanManager: LanMultiplayerManager,
    val onVibrate: (Long) -> Unit,
    val onMatchFinished: (HudSnapshot) -> Unit
) {
    val map: TacticalMap = MapFactory.buildMap(lobbyState.map)
    val entities = CopyOnWriteArrayList<CombatEntity>()
    val tracers = CopyOnWriteArrayList<BulletTracer>()
    val sparks = CopyOnWriteArrayList<ImpactSpark>()
    val killFeed = CopyOnWriteArrayList<KillFeedEntry>()
    private val botAiStates = mutableMapOf<String, BotAiState>()

    var localEntity: CombatEntity
        private set

    var roundNumber: Int = 1
    var scoreCt: Int = 0
    var scoreT: Int = 0
    var lossStreakCt: Int = 0
    var lossStreakT: Int = 0
    var roundPhase: RoundPhase = if (lobbyState.mode.respawnOnDeath) RoundPhase.LIVE else RoundPhase.FREEZE_BUY
    var phaseEndMs: Long = System.currentTimeMillis() + if (lobbyState.mode.respawnOnDeath) 240_000L else 5_000L
    var bannerText: String = if (lobbyState.mode.respawnOnDeath) "КОМАНДНЫЙ БОЙ" else "РАУНД 1 • ЗАКУПКА"

    var bombState: BombState = BombState.CARRIED
    var bombX: Float = 0f
    var bombZ: Float = 0f
    var bombExplodeAtMs: Long = 0L
    private var lastBombBeepMs: Long = 0L
    private var localPlantsCount: Int = 0
    private var localDefusesCount: Int = 0
    private var matchResultReported = false

    // Spectator state
    @Volatile var spectatorMode: SpectatorCameraMode = SpectatorCameraMode.FIRST_PERSON
    @Volatile var spectatedEntityId: String? = null
    @Volatile var freeCamX: Float = 0f
    @Volatile var freeCamY: Float = 8f
    @Volatile var freeCamZ: Float = -14f
    @Volatile var freeCamYaw: Float = 0f
    @Volatile var freeCamPitch: Float = -22f
    @Volatile var orbitYawOffset: Float = 0f
    @Volatile var orbitPitchOffset: Float = 16f

    // Local Player Input State
    @Volatile var moveInputX: Float = 0f
    @Volatile var moveInputY: Float = 0f
    @Volatile var isFiringInput: Boolean = false
    @Volatile var isPlantingInput: Boolean = false
    @Volatile var isDefusingInput: Boolean = false
    @Volatile var hitMarkerAtMs: Long = 0L
    @Volatile var hitMarkerWasHs: Boolean = false

    private var localShotSeq: Int = 0
    private var lastNetworkSendMs: Long = 0L
    private var lastSnapshotBroadcastMs: Long = 0L
    private var killSeq: Long = 1L

    init {
        val roster = if (lobbyState.members.isNotEmpty()) lobbyState.members else lanManager.buildFullRoster(lobbyState)
        var createdLocal: CombatEntity? = null
        roster.forEach { m ->
            val isLocal = m.id == localProfile.playerId
            val entity = CombatEntity(
                id = m.id,
                nickname = m.nickname,
                team = m.team,
                isBot = m.isBot,
                isLocal = isLocal
            )
            if (isLocal) {
                entity.equippedSkins = localProfile.equippedSkins
                createdLocal = entity
            }
            if (m.isBot) {
                botAiStates[m.id] = BotAiState()
            }
            entities.add(entity)
        }
        if (createdLocal == null) {
            val fallback = CombatEntity(localProfile.playerId, localProfile.nickname, TeamSide.CT, isBot = false, isLocal = true)
            fallback.equippedSkins = localProfile.equippedSkins
            entities.add(0, fallback)
            createdLocal = fallback
        }
        localEntity = createdLocal!!
        setupRoundPositions(resetEconomy = true)
    }

    private fun setupRoundPositions(resetEconomy: Boolean) {
        val ctList = entities.filter { it.team == TeamSide.CT }
        val tList = entities.filter { it.team == TeamSide.T }

        ctList.forEachIndexed { idx, e ->
            val sp = map.ctSpawns[idx % map.ctSpawns.size]
            resetEntityForRound(e, sp, resetEconomy)
        }
        tList.forEachIndexed { idx, e ->
            val sp = map.tSpawns[idx % map.tSpawns.size]
            resetEntityForRound(e, sp, resetEconomy)
        }
        entities.filter { it.team == TeamSide.SPECTATOR }.forEach { spec ->
            spec.alive = false
            spec.hp = 0f
            spec.hasBomb = false
        }

        // Assign C4 bomb to first alive T (prefer human or bot)
        if (lobbyState.mode.hasBomb) {
            val carrier = tList.firstOrNull { !it.isBot } ?: tList.firstOrNull()
            carrier?.hasBomb = true
            bombState = BombState.CARRIED
            bombX = carrier?.x ?: 0f
            bombZ = carrier?.z ?: 0f
        }

        // Bots buy at round start
        val nowMs = System.currentTimeMillis()
        entities.filter { it.isBot }.forEach { bot ->
            BotAiSystem.performBotBuy(bot, lobbyState.botDifficulty, roundNumber)
            botAiStates[bot.id] = BotAiState()
        }

        roundPhase = if (lobbyState.mode.respawnOnDeath) RoundPhase.LIVE else RoundPhase.FREEZE_BUY
        phaseEndMs = nowMs + if (lobbyState.mode.respawnOnDeath) 240_000L else 5_500L
        bannerText = if (lobbyState.mode.respawnOnDeath) "КОМАНДНЫЙ БОЙ" else "РАУНД $roundNumber • ЗАКУПКА"
    }

    private fun resetEntityForRound(e: CombatEntity, sp: SpawnLocation, resetEconomy: Boolean) {
        e.x = sp.x
        e.y = 0f
        e.z = sp.z
        e.vx = 0f
        e.vy = 0f
        e.vz = 0f
        e.yaw = sp.yawDeg
        e.pitch = 0f
        e.alive = true
        e.hp = 100f
        e.hasBomb = false
        e.isReloading = false
        e.isScoped = false
        e.isCrouching = false
        e.plantProgress = 0f
        e.defuseProgress = 0f
        if (resetEconomy) {
            e.money = if (lobbyState.mode.respawnOnDeath) 16000 else 800
            e.armor = 0f
            e.hasHelmet = false
            e.hasDefuseKit = false
            e.primaryWeaponId = if (lobbyState.mode.respawnOnDeath) (if (e.team == TeamSide.CT) "m4" else "akr") else null
            e.secondaryWeaponId = if (e.team == TeamSide.CT) "usp" else "g22"
            val sec = WeaponCatalog.weaponById(e.secondaryWeaponId)
            e.secondaryMag = sec.magSize
            e.secondaryReserve = sec.reserveAmmo
            if (e.primaryWeaponId != null) {
                val pri = WeaponCatalog.weaponById(e.primaryWeaponId!!)
                e.primaryMag = pri.magSize
                e.primaryReserve = pri.reserveAmmo
                e.activeSlot = 0
                e.magAmmo = pri.magSize
                e.reserveAmmo = pri.reserveAmmo
            } else {
                e.activeSlot = 1
                e.magAmmo = sec.magSize
                e.reserveAmmo = sec.reserveAmmo
            }
        } else {
            // Refill ammo on survived weapons
            e.primaryWeaponId?.let { pid ->
                val pri = WeaponCatalog.weaponById(pid)
                e.primaryMag = pri.magSize
                e.primaryReserve = pri.reserveAmmo
            }
            val sec = WeaponCatalog.weaponById(e.secondaryWeaponId)
            e.secondaryMag = sec.magSize
            e.secondaryReserve = sec.reserveAmmo
            if (e.activeSlot == 0 && e.primaryWeaponId != null) {
                e.magAmmo = e.primaryMag
                e.reserveAmmo = e.primaryReserve
            } else {
                e.activeSlot = 1
                e.magAmmo = e.secondaryMag
                e.reserveAmmo = e.secondaryReserve
            }
        }
    }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        val nowMs = System.currentTimeMillis()

        // Clean expired tracers, sparks & killfeed
        tracers.removeAll { it.expiresAtMs < nowMs }
        sparks.removeAll { it.expiresAtMs < nowMs }
        killFeed.removeAll { nowMs - it.createdAtMs > 6000L }

        if (lobbyState.isHost || !lobbyState.isConnected) {
            stepAuthoritative(dt, nowMs)
        } else {
            stepClient(dt, nowMs)
        }
    }

    private fun stepAuthoritative(dt: Float, nowMs: Long) {
        // Reload completion & recoil recovery for all entities
        entities.forEach { e ->
            if (e.isReloading && nowMs >= e.reloadEndMs) {
                val def = e.currentWeaponDef()
                val needed = def.magSize - e.magAmmo
                val load = min(needed, e.reserveAmmo)
                e.magAmmo += load
                e.reserveAmmo -= load
                e.isReloading = false
            }
            // Recover recoil smoothly
            e.recoilKickPitch = max(0f, e.recoilKickPitch - dt * 14f)
            e.recoilKickYaw *= (1f - min(1f, dt * 10f))
            if (nowMs - e.lastShotMs > 280L) {
                e.sprayShots = 0
            }
            // TDM Respawn (never respawn spectators)
            if (lobbyState.mode.respawnOnDeath && e.team != TeamSide.SPECTATOR && !e.alive && nowMs >= e.respawnAtMs) {
                val sp = if (e.team == TeamSide.CT) map.ctSpawns.random() else map.tSpawns.random()
                resetEntityForRound(e, sp, resetEconomy = false)
                e.money = 16000
            }
        }

        // Local player movement & actions
        updateLocalPlayerPhysics(dt, nowMs)

        // Remote LAN clients
        entities.filter { !it.isBot && !it.isLocal }.forEach { remote ->
            val inp = lanManager.remoteInputs[remote.id]
            if (inp != null && remote.alive) {
                remote.x = inp.x
                remote.y = inp.y
                remote.z = inp.z
                remote.yaw = inp.yaw
                remote.pitch = inp.pitch
                remote.isCrouching = inp.isCrouching
                if (inp.weaponId != remote.currentWeaponId()) {
                    when (inp.weaponId) {
                        "knife" -> remote.activeSlot = 2
                        remote.secondaryWeaponId -> remote.activeSlot = 1
                        else -> {
                            remote.primaryWeaponId = inp.weaponId
                            remote.activeSlot = 0
                        }
                    }
                }
                if (lanManager.consumeClientShot(remote.id, inp.shotEventSeq)) {
                    fireWeaponRay(remote, nowMs, forceHeadshotBias = false)
                }
                if (inp.isPlanting && remote.hasBomb && roundPhase == RoundPhase.LIVE && bombState == BombState.CARRIED) {
                    advancePlant(remote, dt, nowMs)
                } else {
                    remote.plantProgress = 0f
                }
                if (inp.isDefusing && remote.team == TeamSide.CT && bombState == BombState.PLANTED) {
                    advanceDefuse(remote, dt, nowMs)
                } else {
                    remote.defuseProgress = 0f
                }
            }
        }

        // Phase state machine
        when (roundPhase) {
            RoundPhase.FREEZE_BUY -> {
                if (nowMs >= phaseEndMs) {
                    roundPhase = RoundPhase.LIVE
                    phaseEndMs = nowMs + 115_000L
                    bannerText = "В БОЙ!"
                }
            }
            RoundPhase.LIVE -> {
                // Update Bots
                entities.filter { it.isBot }.forEach { bot ->
                    val ai = botAiStates.getOrPut(bot.id) { BotAiState() }
                    BotAiSystem.updateBot(
                        bot = bot,
                        allEntities = entities,
                        map = map,
                        bombState = bombState,
                        bombX = bombX,
                        bombZ = bombZ,
                        mode = lobbyState.mode,
                        difficulty = lobbyState.botDifficulty,
                        dt = dt,
                        nowMs = nowMs,
                        aiState = ai,
                        onBotShoot = { b, wantHs -> fireWeaponRay(b, nowMs, forceHeadshotBias = wantHs) },
                        onBotPlantProgress = { b, d -> advancePlant(b, d, nowMs) },
                        onBotDefuseProgress = { b, d -> advanceDefuse(b, d, nowMs) }
                    )
                }

                // Bomb timer & beeps
                if (bombState == BombState.PLANTED) {
                    val leftMs = bombExplodeAtMs - nowMs
                    val beepInterval = when {
                        leftMs < 5000L -> 220L
                        leftMs < 15000L -> 450L
                        else -> 950L
                    }
                    if (nowMs - lastBombBeepMs >= beepInterval) {
                        lastBombBeepMs = nowMs
                        soundEngine.playBombBeep(urgent = leftMs < 10000L)
                    }
                    if (leftMs <= 0L) {
                        bombState = BombState.EXPLODED
                        // Kill nearby players
                        entities.filter { it.alive && hypot(it.x - bombX, it.z - bombZ) < 12f }.forEach {
                            it.hp = 0f
                            it.alive = false
                        }
                        endRound(TeamSide.T, "БОМБА ВЗОРВАЛАСЬ • ПОБЕДА T", nowMs)
                    }
                } else if (nowMs >= phaseEndMs) {
                    if (lobbyState.mode.respawnOnDeath) {
                        val winner = if (scoreCt >= scoreT) TeamSide.CT else TeamSide.T
                        finishMatch(winner)
                    } else {
                        endRound(TeamSide.CT, "ВРЕМЯ ИСТЕКЛО • ПОБЕДА CT", nowMs)
                    }
                }

                // Check team elimination (if not TDM)
                if (!lobbyState.mode.respawnOnDeath && roundPhase == RoundPhase.LIVE) {
                    val ctAlive = entities.count { it.team == TeamSide.CT && it.alive }
                    val tAlive = entities.count { it.team == TeamSide.T && it.alive }
                    if (ctAlive == 0) {
                        endRound(TeamSide.T, "ВСЕ CT УНИЧТОЖЕНЫ • ПОБЕДА T", nowMs)
                    } else if (tAlive == 0 && bombState != BombState.PLANTED) {
                        endRound(TeamSide.CT, "ВСЕ T УНИЧТОЖЕНЫ • ПОБЕДА CT", nowMs)
                    }
                } else if (lobbyState.mode.respawnOnDeath) {
                    if (scoreCt >= 35) finishMatch(TeamSide.CT)
                    else if (scoreT >= 35) finishMatch(TeamSide.T)
                }
            }
            RoundPhase.ROUND_END -> {
                if (nowMs >= phaseEndMs) {
                    if (scoreCt >= lobbyState.mode.roundsToWin) {
                        finishMatch(TeamSide.CT)
                    } else if (scoreT >= lobbyState.mode.roundsToWin) {
                        finishMatch(TeamSide.T)
                    } else {
                        roundNumber++
                        // Half-time side swap? Keep intuitive or optional; standard quick match stays consistent for clear LAN play
                        setupRoundPositions(resetEconomy = false)
                    }
                }
            }
            RoundPhase.MATCH_OVER -> {}
        }

        // Broadcast authoritative LAN snapshot at ~25Hz
        if (lobbyState.isHost && nowMs - lastSnapshotBroadcastMs >= 40L) {
            lastSnapshotBroadcastMs = nowMs
            lanManager.broadcastGameSnapshot(encodeSnapshot())
        }
    }

    private fun stepClient(dt: Float, nowMs: Long) {
        updateLocalPlayerPhysics(dt, nowMs)
        // Send input to host at 25Hz
        if (nowMs - lastNetworkSendMs >= 40L) {
            lastNetworkSendMs = nowMs
            lanManager.sendClientInput(
                com.example.network.RemotePlayerInput(
                    playerId = localEntity.id,
                    x = localEntity.x,
                    y = localEntity.y,
                    z = localEntity.z,
                    yaw = localEntity.yaw,
                    pitch = localEntity.pitch,
                    isCrouching = localEntity.isCrouching,
                    isFiring = isFiringInput,
                    weaponId = localEntity.currentWeaponId(),
                    skinId = localEntity.currentSkin().id,
                    isPlanting = isPlantingInput,
                    isDefusing = isDefusingInput,
                    shotEventSeq = localShotSeq
                )
            )
        }
    }

    fun applyHostSnapshot(msg: JSONObject) {
        roundNumber = msg.optInt("round", roundNumber)
        scoreCt = msg.optInt("scoreCt", scoreCt)
        scoreT = msg.optInt("scoreT", scoreT)
        roundPhase = runCatching { RoundPhase.valueOf(msg.optString("phase")) }.getOrDefault(roundPhase)
        val remMs = msg.optLong("remMs", 5000L)
        phaseEndMs = System.currentTimeMillis() + remMs
        bannerText = msg.optString("banner", bannerText)
        bombState = runCatching { BombState.valueOf(msg.optString("bombState")) }.getOrDefault(bombState)
        bombX = msg.optDouble("bombX", 0.0).toFloat()
        bombZ = msg.optDouble("bombZ", 0.0).toFloat()
        bombExplodeAtMs = System.currentTimeMillis() + msg.optLong("bombLeftMs", 0L)

        val arr = msg.optJSONArray("entities") ?: return
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.getString("id")
            val target = entities.firstOrNull { it.id == id } ?: continue
            if (!target.isLocal) {
                target.x = o.optDouble("x", target.x.toDouble()).toFloat()
                target.y = o.optDouble("y", target.y.toDouble()).toFloat()
                target.z = o.optDouble("z", target.z.toDouble()).toFloat()
                target.yaw = o.optDouble("yaw", target.yaw.toDouble()).toFloat()
                target.pitch = o.optDouble("pitch", target.pitch.toDouble()).toFloat()
                target.isCrouching = o.optBoolean("crouch", false)
            }
            target.hp = o.optDouble("hp", 100.0).toFloat()
            target.alive = o.optBoolean("alive", true)
            target.kills = o.optInt("kills", 0)
            target.deaths = o.optInt("deaths", 0)
            target.hasBomb = o.optBoolean("hasBomb", false)
            if (target.isLocal && !target.alive) {
                // Keep authoritative death sync
            }
        }
        if (roundPhase == RoundPhase.MATCH_OVER && !matchResultReported) {
            val winner = if (scoreCt > scoreT) TeamSide.CT else TeamSide.T
            finishMatch(winner)
        }
    }

    private fun updateLocalPlayerPhysics(dt: Float, nowMs: Long) {
        val p = localEntity
        if (!p.alive) {
            // Spectator Free-Cam flight movement using joystick
            if (spectatorMode == SpectatorCameraMode.FREE_CAM && (abs(moveInputX) > 0.05f || abs(moveInputY) > 0.05f)) {
                val yawRad = Math.toRadians(freeCamYaw.toDouble())
                val pitchRad = Math.toRadians(freeCamPitch.toDouble())
                val fwdX = (-sin(yawRad) * cos(pitchRad)).toFloat()
                val fwdY = sin(pitchRad).toFloat()
                val fwdZ = (cos(yawRad) * cos(pitchRad)).toFloat()
                val rightX = -cos(yawRad).toFloat()
                val rightZ = -sin(yawRad).toFloat()
                val speed = 11.5f
                freeCamX = (freeCamX + (fwdX * moveInputY + rightX * moveInputX) * speed * dt)
                    .coerceIn(-map.halfSize - 4f, map.halfSize + 4f)
                freeCamY = (freeCamY + fwdY * moveInputY * speed * dt).coerceIn(1.0f, 20f)
                freeCamZ = (freeCamZ + (fwdZ * moveInputY + rightZ * moveInputX) * speed * dt)
                    .coerceIn(-map.halfSize - 4f, map.halfSize + 4f)
            }
            return
        }

        // Gravity / jump / crate climbing
        val floorY = map.groundHeightAt(p.x, p.z, p.y)
        if (p.y > floorY || p.vy != 0f) {
            p.vy -= 18f * dt
            p.y += p.vy * dt
            if (p.y <= floorY) {
                p.y = floorY
                p.vy = 0f
            }
        }

        // Freeze time blocks movement
        if (roundPhase != RoundPhase.FREEZE_BUY && (abs(moveInputX) > 0.05f || abs(moveInputY) > 0.05f)) {
            val rad = Math.toRadians(p.yaw.toDouble())
            val forwardX = -sin(rad).toFloat()
            val forwardZ = cos(rad).toFloat()
            val rightX = -cos(rad).toFloat()
            val rightZ = -sin(rad).toFloat()

            val dirX = forwardX * moveInputY + rightX * moveInputX
            val dirZ = forwardZ * moveInputY + rightZ * moveInputX
            val len = max(1f, sqrt(dirX * dirX + dirZ * dirZ))

            val baseSpeed = if (p.isCrouching) 2.5f else if (p.isScoped) 2.7f else 5.0f
            val speed = baseSpeed * p.currentWeaponDef().moveSpeedMult
            val (nx, nz) = map.resolveMovement(
                p.x, p.z,
                p.x + (dirX / len) * speed * dt,
                p.z + (dirZ / len) * speed * dt,
                currentY = p.y
            )
            p.vx = (nx - p.x) / max(0.001f, dt)
            p.vz = (nz - p.z) / max(0.001f, dt)
            p.x = nx
            p.z = nz
            p.walkBobPhase += dt * (if (p.isCrouching) 5f else 10f)
        } else {
            p.vx = 0f
            p.vz = 0f
        }

        // Pick up dropped bomb
        if (p.team == TeamSide.T && bombState == BombState.DROPPED && hypot(p.x - bombX, p.z - bombZ) < 1.8f) {
            bombState = BombState.CARRIED
            p.hasBomb = true
        }

        // Plant / Defuse
        if (isPlantingInput && canLocalPlant()) {
            advancePlant(p, dt, nowMs)
        } else {
            p.plantProgress = 0f
        }
        if (isDefusingInput && canLocalDefuse()) {
            advanceDefuse(p, dt, nowMs)
        } else {
            p.defuseProgress = 0f
        }

        // Firing
        if (isFiringInput && roundPhase != RoundPhase.FREEZE_BUY && !isPlantingInput && !isDefusingInput) {
            if (p.activeSlot == 2) {
                if (nowMs >= p.fireCooldownUntilMs) {
                    performKnifeSlash(p, nowMs)
                }
            } else if (!p.isReloading && nowMs >= p.fireCooldownUntilMs) {
                if (p.magAmmo > 0) {
                    if (lobbyState.isHost || !lobbyState.isConnected) {
                        fireWeaponRay(p, nowMs, forceHeadshotBias = false)
                    } else {
                        // Client local feedback + seq
                        localShotSeq++
                        p.magAmmo--
                        p.fireCooldownUntilMs = nowMs + p.currentWeaponDef().fireRateMs
                        soundEngine.playGunshot(p.currentWeaponId())
                    }
                    if (!p.currentWeaponDef().isAutomatic) {
                        isFiringInput = false
                    }
                } else {
                    p.startReload(nowMs)
                }
            }
        }
    }

    private fun performKnifeSlash(attacker: CombatEntity, nowMs: Long) {
        val def = attacker.currentWeaponDef()
        attacker.fireCooldownUntilMs = nowMs + def.fireRateMs
        attacker.muzzleFlashUntilMs = nowMs + 120L
        if (attacker.isLocal) {
            soundEngine.playGunshot("knife")
            onVibrate(25L)
        }
        val radYaw = Math.toRadians(attacker.yaw.toDouble())
        val fx = -sin(radYaw).toFloat()
        val fz = cos(radYaw).toFloat()
        for (target in entities) {
            if (!target.alive || target.team == attacker.team) continue
            val dx = target.x - attacker.x
            val dz = target.z - attacker.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 2.2f) {
                val dot = (dx / max(0.01f, dist)) * fx + (dz / max(0.01f, dist)) * fz
                if (dot > 0.45f) {
                    applyDamage(attacker, target, def.baseDamage, false, def.name, nowMs)
                    break
                }
            }
        }
    }

    private fun fireWeaponRay(shooter: CombatEntity, nowMs: Long, forceHeadshotBias: Boolean) {
        val def = shooter.currentWeaponDef()
        if (shooter.activeSlot != 2 && shooter.magAmmo <= 0) return
        if (shooter.activeSlot != 2) shooter.magAmmo--

        shooter.fireCooldownUntilMs = nowMs + def.fireRateMs
        shooter.muzzleFlashUntilMs = nowMs + 65L
        shooter.lastShotMs = nowMs
        shooter.sprayShots++

        if (shooter.isLocal) {
            soundEngine.playGunshot(def.id)
            onVibrate(if (def.id == "awm" || def.id == "deagle") 40L else 18L)
        } else if (hypot(shooter.x - localEntity.x, shooter.z - localEntity.z) < 22f) {
            soundEngine.playGunshot(def.id)
        }

        // Calculate realistic spread + recoil
        val speed = hypot(shooter.vx, shooter.vz)
        val airPenalty = if (shooter.y > 0.1f) 4.5f else 0f
        val crouchMult = if (shooter.isCrouching) 0.65f else 1f
        val scopePenalty = if (def.hasScope && !shooter.isScoped) 4.5f else 1f
        var spreadDeg = (def.baseSpreadDeg + (speed / 5f) * def.moveSpreadDeg + airPenalty) * crouchMult * scopePenalty
        if (shooter.isBot) {
            spreadDeg += lobbyState.botDifficulty.aimInaccuracyDeg
        }

        val spreadYaw = (Random.nextFloat() * 2f - 1f) * spreadDeg
        val spreadPitch = (Random.nextFloat() * 2f - 1f) * spreadDeg

        val effYaw = shooter.yaw + shooter.recoilKickYaw + spreadYaw
        val effPitch = shooter.pitch + shooter.recoilKickPitch + spreadPitch

        // Apply recoil kick to shooter
        val sprayHorizontal = if (shooter.sprayShots > 4) (Random.nextFloat() * 2f - 1f) * def.recoilYawJitter else 0f
        shooter.recoilKickPitch = (shooter.recoilKickPitch + def.recoilPitch).coerceAtMost(9.5f)
        shooter.recoilKickYaw = (shooter.recoilKickYaw + sprayHorizontal).coerceIn(-4.5f, 4.5f)

        val yawRad = Math.toRadians(effYaw.toDouble())
        val pitchRad = Math.toRadians(effPitch.toDouble())
        val dx = (-sin(yawRad) * cos(pitchRad)).toFloat()
        val dy = sin(pitchRad).toFloat()
        val dz = (cos(yawRad) * cos(pitchRad)).toFloat()

        val ox = shooter.x
        val oy = shooter.y + shooter.eyeHeight()
        val oz = shooter.z

        val wallHit = map.raycastWalls(ox, oy, oz, dx, dy, dz, 100f)
        var maxRayDist = wallHit.distance

        // Check ray against enemy hitboxes
        var hitTarget: CombatEntity? = null
        var hitIsHead = false
        var bestEntityDist = maxRayDist

        for (target in entities) {
            if (!target.alive || target.team == shooter.team || target.id == shooter.id) continue
            val tHit = intersectRayPlayer(ox, oy, oz, dx, dy, dz, target)
            if (tHit != null && tHit.first < bestEntityDist) {
                bestEntityDist = tHit.first
                hitTarget = target
                hitIsHead = tHit.second || (shooter.isBot && forceHeadshotBias && Random.nextFloat() < 0.65f)
            }
        }

        val endX = ox + dx * bestEntityDist
        val endY = oy + dy * bestEntityDist
        val endZ = oz + dz * bestEntityDist

        tracers.add(
            BulletTracer(
                x1 = ox + dx * 0.6f,
                y1 = oy - 0.12f,
                z1 = oz + dz * 0.6f,
                x2 = endX,
                y2 = endY,
                z2 = endZ,
                colorRgb = if (shooter.team == TeamSide.CT) 0x80D8FF else 0xFFD180,
                expiresAtMs = nowMs + 95L
            )
        )
        sparks.add(
            ImpactSpark(
                x = endX - dx * 0.06f,
                y = endY - dy * 0.06f,
                z = endZ - dz * 0.06f,
                colorRgb = if (hitTarget != null) 0xFF3D57 else 0xFFE082,
                expiresAtMs = nowMs + 140L
            )
        )

        if (hitTarget != null) {
            val dmg = computeDamage(def, hitIsHead, hitTarget, bestEntityDist)
            applyDamage(shooter, hitTarget, dmg, hitIsHead, def.name, nowMs)
        }
    }

    private fun intersectRayPlayer(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        target: CombatEntity
    ): Pair<Float, Boolean>? {
        val totalHeight = if (target.isCrouching) 1.25f else 1.82f
        val radius = 0.42f
        // Ray-cylinder intersection in XZ
        val rx = ox - target.x
        val rz = oz - target.z
        val a = dx * dx + dz * dz
        if (a < 1e-6f) return null
        val b = 2f * (rx * dx + rz * dz)
        val c = rx * rx + rz * rz - radius * radius
        val disc = b * b - 4f * a * c
        if (disc < 0f) return null
        val t = (-b - sqrt(disc)) / (2f * a)
        if (t < 0.2f) return null
        val hitY = oy + dy * t
        if (hitY < target.y || hitY > target.y + totalHeight) return null
        val isHead = hitY >= target.y + totalHeight - 0.36f
        return t to isHead
    }

    private fun computeDamage(def: WeaponDef, isHead: Boolean, victim: CombatEntity, dist: Float): Float {
        val falloff = (1f - (dist / 85f) * 0.25f).coerceIn(0.65f, 1f)
        var raw = def.baseDamage * falloff * (if (isHead) def.headshotMult else 1f)
        val hasArmorProtection = if (isHead) victim.hasHelmet else victim.armor > 0f
        if (hasArmorProtection) {
            raw *= def.armorPenetration
            victim.armor = max(0f, victim.armor - raw * 0.35f)
        }
        return raw
    }

    private fun applyDamage(
        attacker: CombatEntity,
        victim: CombatEntity,
        damage: Float,
        isHead: Boolean,
        weaponName: String,
        nowMs: Long
    ) {
        victim.hp -= damage
        victim.hurtFlashUntilMs = nowMs + 220L
        if (attacker.isLocal) {
            hitMarkerAtMs = nowMs
            hitMarkerWasHs = isHead
            soundEngine.playHitMarker(isHead)
        }
        if (victim.hp <= 0f && victim.alive) {
            victim.hp = 0f
            victim.alive = false
            victim.deaths++
            victim.respawnAtMs = nowMs + 3000L
            attacker.kills++
            if (isHead) attacker.headshots++
            val def = WeaponCatalog.weaponById(attacker.currentWeaponId())
            attacker.money = (attacker.money + def.killReward).coerceAtMost(16000)

            if (victim.hasBomb && bombState == BombState.CARRIED) {
                victim.hasBomb = false
                bombState = BombState.DROPPED
                bombX = victim.x
                bombZ = victim.z
            }

            if (lobbyState.mode.respawnOnDeath) {
                if (attacker.team == TeamSide.CT) scoreCt++ else scoreT++
            }

            killFeed.add(
                0,
                KillFeedEntry(
                    id = killSeq++,
                    killerName = attacker.nickname,
                    killerTeam = attacker.team,
                    victimName = victim.nickname,
                    victimTeam = victim.team,
                    weaponName = weaponName,
                    headshot = isHead,
                    createdAtMs = nowMs
                )
            )
            if (killFeed.size > 5) killFeed.removeAt(killFeed.lastIndex)
        }
    }

    private fun advancePlant(planter: CombatEntity, dt: Float, nowMs: Long) {
        val prevStep = (planter.plantProgress * 5f).toInt()
        planter.plantProgress += dt / 3.2f
        val newStep = (planter.plantProgress * 5f).toInt()
        if (newStep > prevStep && planter.isLocal) {
            soundEngine.playPlantTick()
        }
        if (planter.plantProgress >= 1f) {
            planter.plantProgress = 0f
            planter.hasBomb = false
            bombState = BombState.PLANTED
            bombX = planter.x
            bombZ = planter.z
            bombExplodeAtMs = nowMs + 40_000L
            phaseEndMs = bombExplodeAtMs
            planter.money = (planter.money + 300).coerceAtMost(16000)
            if (planter.isLocal) localPlantsCount++
            bannerText = "БОМБА УСТАНОВЛЕНА!"
            soundEngine.playBombBeep(urgent = false)
        }
    }

    private fun advanceDefuse(defuser: CombatEntity, dt: Float, nowMs: Long) {
        val duration = if (defuser.hasDefuseKit) 3.2f else 5.0f
        defuser.defuseProgress += dt / duration
        if (defuser.defuseProgress >= 1f) {
            defuser.defuseProgress = 0f
            bombState = BombState.DEFUSED
            defuser.money = (defuser.money + 300).coerceAtMost(16000)
            if (defuser.isLocal) localDefusesCount++
            endRound(TeamSide.CT, "БОМБА ОБЕЗВРЕЖЕНА • ПОБЕДА CT", nowMs)
        }
    }

    private fun endRound(winner: TeamSide, reason: String, nowMs: Long) {
        if (roundPhase != RoundPhase.LIVE) return
        roundPhase = RoundPhase.ROUND_END
        phaseEndMs = nowMs + 3800L
        bannerText = reason

        if (winner == TeamSide.CT) {
            scoreCt++
            lossStreakCt = 0
            lossStreakT = (lossStreakT + 1).coerceAtMost(4)
        } else {
            scoreT++
            lossStreakT = 0
            lossStreakCt = (lossStreakCt + 1).coerceAtMost(4)
        }

        val ctReward = if (winner == TeamSide.CT) 3250 else 1400 + lossStreakCt * 500
        val tReward = if (winner == TeamSide.T) 3250 else 1400 + lossStreakT * 500 + if (bombState == BombState.PLANTED) 800 else 0

        entities.forEach { e ->
            val add = if (e.team == TeamSide.CT) ctReward else tReward
            e.money = (e.money + add).coerceAtMost(16000)
        }
    }

    private fun finishMatch(winner: TeamSide) {
        if (matchResultReported) return
        matchResultReported = true
        roundPhase = RoundPhase.MATCH_OVER
        bannerText = if (winner == localEntity.team) "ПОБЕДА!" else "ПОРАЖЕНИЕ"
        onMatchFinished(buildHudSnapshot(winner))
    }

    fun isLocalSpectating(): Boolean = localEntity.team == TeamSide.SPECTATOR || !localEntity.alive

    fun getSpectatableEntities(): List<CombatEntity> {
        val aliveFighters = entities.filter {
            it.alive && (it.team == TeamSide.CT || it.team == TeamSide.T) && !it.isLocal
        }
        val sameTeam = aliveFighters.filter { it.team == localEntity.team }
        return if (sameTeam.isNotEmpty()) sameTeam else aliveFighters
    }

    fun getSpectatedEntity(): CombatEntity? {
        val candidates = getSpectatableEntities()
        if (candidates.isEmpty()) return null
        val cur = candidates.firstOrNull { it.id == spectatedEntityId }
        if (cur != null) return cur
        spectatedEntityId = candidates.first().id
        return candidates.first()
    }

    fun cycleSpectatorTarget(delta: Int) {
        val candidates = getSpectatableEntities()
        if (candidates.isEmpty()) return
        val curIdx = candidates.indexOfFirst { it.id == spectatedEntityId }.let { if (it < 0) 0 else it }
        val nextIdx = (curIdx + delta + candidates.size) % candidates.size
        spectatedEntityId = candidates[nextIdx].id
    }

    fun cycleSpectatorMode() {
        val modes = SpectatorCameraMode.entries
        val next = modes[(spectatorMode.ordinal + 1) % modes.size]
        if (next == SpectatorCameraMode.FREE_CAM) {
            val target = getSpectatedEntity()
            if (target != null) {
                freeCamX = target.x
                freeCamY = target.y + 3.2f
                freeCamZ = target.z
                freeCamYaw = target.yaw
                freeCamPitch = -18f
            } else {
                freeCamX = 0f
                freeCamY = 8f
                freeCamZ = -14f
                freeCamYaw = 0f
                freeCamPitch = -22f
            }
        }
        spectatorMode = next
    }

    fun rotateLocalCamera(deltaYaw: Float, deltaPitch: Float, scopeSensMult: Float = 0.55f) {
        val p = localEntity
        if (!p.alive) {
            when (spectatorMode) {
                SpectatorCameraMode.FREE_CAM -> {
                    freeCamYaw = (freeCamYaw + deltaYaw) % 360f
                    freeCamPitch = (freeCamPitch + deltaPitch).coerceIn(-80f, 80f)
                }
                SpectatorCameraMode.THIRD_PERSON -> {
                    orbitYawOffset = (orbitYawOffset + deltaYaw) % 360f
                    orbitPitchOffset = (orbitPitchOffset - deltaPitch).coerceIn(-10f, 55f)
                }
                SpectatorCameraMode.FIRST_PERSON -> Unit
            }
            return
        }
        val sensMult = if (p.isScoped) scopeSensMult else 1f
        p.yaw = (p.yaw + deltaYaw * sensMult) % 360f
        p.pitch = (p.pitch + deltaPitch * sensMult).coerceIn(-75f, 75f)
    }

    fun jumpLocal() {
        val p = localEntity
        val floorY = map.groundHeightAt(p.x, p.z, p.y)
        if (p.alive && p.y <= floorY + 0.05f) {
            p.vy = 6.2f
            p.isCrouching = false
        }
    }

    fun toggleCrouchLocal() {
        localEntity.isCrouching = !localEntity.isCrouching
    }

    fun setCrouchLocal(crouch: Boolean) {
        localEntity.isCrouching = crouch
    }

    fun toggleScopeLocal() {
        val p = localEntity
        if (p.currentWeaponDef().hasScope && !p.isReloading) {
            p.isScoped = !p.isScoped
        }
    }

    fun reloadLocal() {
        localEntity.startReload(System.currentTimeMillis())
    }

    fun triggerInspectLocal() {
        localEntity.inspectUntilMs = System.currentTimeMillis() + 1800L
    }

    fun buyWeapon(weaponId: String): Boolean {
        val p = localEntity
        if (!canOpenBuyMenu()) return false
        val def = WeaponCatalog.weaponById(weaponId)
        if (def.side != TeamSide.BOTH && def.side != p.team) return false
        if (p.money < def.price) return false
        p.money -= def.price
        if (def.category == WeaponCategory.PISTOL) {
            p.secondaryWeaponId = def.id
            p.secondaryMag = def.magSize
            p.secondaryReserve = def.reserveAmmo
            p.switchSlot(1)
        } else if (def.category != WeaponCategory.KNIFE) {
            p.primaryWeaponId = def.id
            p.primaryMag = def.magSize
            p.primaryReserve = def.reserveAmmo
            p.switchSlot(0)
        }
        return true
    }

    fun buyArmor(withHelmet: Boolean): Boolean {
        val p = localEntity
        if (!canOpenBuyMenu()) return false
        val cost = if (withHelmet) 1000 else 650
        if (p.money < cost) return false
        p.money -= cost
        p.armor = 100f
        if (withHelmet) p.hasHelmet = true
        return true
    }

    fun buyDefuseKit(): Boolean {
        val p = localEntity
        if (!canOpenBuyMenu() || p.team != TeamSide.CT || p.hasDefuseKit) return false
        if (p.money < 400) return false
        p.money -= 400
        p.hasDefuseKit = true
        return true
    }

    fun canOpenBuyMenu(): Boolean {
        return lobbyState.mode.respawnOnDeath || roundPhase == RoundPhase.FREEZE_BUY
    }

    fun canLocalPlant(): Boolean {
        val p = localEntity
        if (!lobbyState.mode.hasBomb || !p.alive || !p.hasBomb || bombState != BombState.CARRIED || roundPhase != RoundPhase.LIVE) return false
        val inA = hypot(p.x - map.siteA.x, p.z - map.siteA.z) < map.siteA.radius
        val inB = hypot(p.x - map.siteB.x, p.z - map.siteB.z) < map.siteB.radius
        return inA || inB
    }

    fun canLocalDefuse(): Boolean {
        val p = localEntity
        if (!lobbyState.mode.hasBomb || !p.alive || p.team != TeamSide.CT || bombState != BombState.PLANTED) return false
        return hypot(p.x - bombX, p.z - bombZ) < 2.6f
    }

    fun buildHudSnapshot(winnerOverride: TeamSide? = null): HudSnapshot {
        val nowMs = System.currentTimeMillis()
        val p = localEntity
        val def = p.currentWeaponDef()
        val skin = p.currentSkin()
        val speed = hypot(p.vx, p.vz)
        val spread = 8f + (speed * 2.5f) + (p.recoilKickPitch * 3.5f)
        val spectating = isLocalSpectating()
        val specTarget = if (spectating) getSpectatedEntity() else null
        val specCount = entities.count { it.team == TeamSide.SPECTATOR || !it.alive }
        val recentShooters = entities.filter { it.alive && (nowMs - it.lastShotMs) < 1200L }.map { it.id }.toSet()

        return HudSnapshot(
            roundNumber = roundNumber,
            scoreCt = scoreCt,
            scoreT = scoreT,
            roundPhase = roundPhase,
            phaseTimeLeftSec = ((phaseEndMs - nowMs) / 1000L).toInt().coerceAtLeast(0),
            bannerText = bannerText,
            hp = p.hp.toInt(),
            armor = p.armor.toInt(),
            hasHelmet = p.hasHelmet,
            hasDefuseKit = p.hasDefuseKit,
            money = p.money,
            weaponName = def.name,
            skinName = skin.name,
            activeSlot = p.activeSlot,
            primaryWeaponName = p.primaryWeaponId?.let { WeaponCatalog.weaponById(it).name },
            secondaryWeaponName = WeaponCatalog.weaponById(p.secondaryWeaponId).name,
            magAmmo = p.magAmmo,
            reserveAmmo = p.reserveAmmo,
            isReloading = p.isReloading,
            isScoped = p.isScoped,
            isCrouching = p.isCrouching,
            hasBomb = p.hasBomb,
            canPlantBomb = canLocalPlant(),
            canDefuseBomb = canLocalDefuse(),
            canOpenBuyMenu = canOpenBuyMenu() && p.team != TeamSide.SPECTATOR,
            bombState = bombState,
            bombTimerSec = ((bombExplodeAtMs - nowMs) / 1000L).toInt().coerceAtLeast(0),
            plantProgress = p.plantProgress,
            defuseProgress = p.defuseProgress,
            crosshairSpreadPx = spread,
            hitMarkerTimeMs = hitMarkerAtMs,
            hitMarkerHeadshot = hitMarkerWasHs,
            killFeed = killFeed.toList(),
            scoreboard = entities.map {
                CombatEntitySnapshot(
                    id = it.id,
                    nickname = it.nickname,
                    team = it.team,
                    isBot = it.isBot,
                    alive = it.alive,
                    kills = it.kills,
                    deaths = it.deaths,
                    hp = it.hp.toInt(),
                    money = it.money
                )
            },
            localTeam = p.team,
            localAlive = p.alive,
            localYaw = p.yaw,
            localKills = p.kills,
            localDeaths = p.deaths,
            localHeadshots = p.headshots,
            plantsByLocal = localPlantsCount,
            defusesByLocal = localDefusesCount,
            isSpectating = spectating,
            spectatorMode = spectatorMode,
            spectatedId = specTarget?.id,
            spectatedName = specTarget?.nickname ?: "Свободная камера",
            spectatedTeam = specTarget?.team ?: TeamSide.SPECTATOR,
            spectatedHp = specTarget?.hp?.toInt() ?: 0,
            spectatedArmor = specTarget?.armor?.toInt() ?: 0,
            spectatedWeapon = specTarget?.currentWeaponDef()?.name ?: "",
            spectatedAmmo = if (specTarget != null && specTarget.activeSlot != 2) "${specTarget.magAmmo}/${specTarget.reserveAmmo}" else "",
            spectatedKills = specTarget?.kills ?: 0,
            spectatedDeaths = specTarget?.deaths ?: 0,
            spectatorCount = specCount,
            recentShooterIds = recentShooters,
            matchWon = if (p.team == TeamSide.SPECTATOR) null else winnerOverride?.let { it == p.team }
        )
    }

    private fun encodeSnapshot(): JSONObject {
        val nowMs = System.currentTimeMillis()
        val arr = JSONArray()
        entities.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("x", e.x.toDouble())
                put("y", e.y.toDouble())
                put("z", e.z.toDouble())
                put("yaw", e.yaw.toDouble())
                put("pitch", e.pitch.toDouble())
                put("hp", e.hp.toDouble())
                put("alive", e.alive)
                put("crouch", e.isCrouching)
                put("kills", e.kills)
                put("deaths", e.deaths)
                put("hasBomb", e.hasBomb)
            })
        }
        return JSONObject().apply {
            put("type", "GAME_SNAPSHOT")
            put("round", roundNumber)
            put("scoreCt", scoreCt)
            put("scoreT", scoreT)
            put("phase", roundPhase.name)
            put("remMs", max(0L, phaseEndMs - nowMs))
            put("banner", bannerText)
            put("bombState", bombState.name)
            put("bombX", bombX.toDouble())
            put("bombZ", bombZ.toDouble())
            put("bombLeftMs", max(0L, bombExplodeAtMs - nowMs))
            put("entities", arr)
        }
    }
}
