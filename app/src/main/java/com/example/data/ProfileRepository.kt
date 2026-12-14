package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(name = "strikeops_profile_v1")

class ProfileRepository(private val context: Context) {
    private val KEY_PROFILE_JSON = stringPreferencesKey("profile_json")

    val profileFlow: Flow<PlayerProfile> = context.profileDataStore.data.map { prefs ->
        val raw = prefs[KEY_PROFILE_JSON]
        if (raw.isNullOrBlank()) {
            createStarterProfile()
        } else {
            runCatching { decodeProfile(raw) }.getOrElse { createStarterProfile() }
        }
    }

    suspend fun ensureInitialized() {
        context.profileDataStore.edit { prefs ->
            if (prefs[KEY_PROFILE_JSON].isNullOrBlank()) {
                prefs[KEY_PROFILE_JSON] = encodeProfile(createStarterProfile())
            }
        }
    }

    suspend fun updateProfile(transform: (PlayerProfile) -> PlayerProfile) {
        context.profileDataStore.edit { prefs ->
            val current = prefs[KEY_PROFILE_JSON]?.let {
                runCatching { decodeProfile(it) }.getOrNull()
            } ?: createStarterProfile()
            val updated = transform(current)
            prefs[KEY_PROFILE_JSON] = encodeProfile(updated)
        }
    }

    private fun createStarterProfile(): PlayerProfile {
        val starterSkins = listOf(
            OwnedSkin("start_akr", "akr_default"),
            OwnedSkin("start_m4", "m4_default"),
            OwnedSkin("start_awm", "awm_default"),
            OwnedSkin("start_deagle", "deagle_default"),
            OwnedSkin("start_usp", "usp_default"),
            OwnedSkin("start_g22", "g22_default"),
            OwnedSkin("start_p90", "p90_default"),
            OwnedSkin("start_ump", "ump45_default"),
            OwnedSkin("start_famas", "famas_default"),
            OwnedSkin("start_knife", "knife_default"),
            OwnedSkin("bonus_akr_tiger", "akr_tiger"),
            OwnedSkin("bonus_deagle_pred", "deagle_predator")
        )
        val equipped = mapOf(
            "akr" to "akr_tiger",
            "m4" to "m4_default",
            "awm" to "awm_default",
            "deagle" to "deagle_predator",
            "usp" to "usp_default",
            "g22" to "g22_default",
            "p90" to "p90_default",
            "ump45" to "ump45_default",
            "famas" to "famas_default",
            "knife" to "knife_default"
        )
        return PlayerProfile(
            playerId = UUID.randomUUID().toString().take(8),
            nickname = "Operative_${(100..999).random()}",
            level = 1,
            xp = 120,
            silver = 2800,
            gold = 350,
            mmMmr = 650,
            alliesMmr = 650,
            ownedSkins = starterSkins,
            equippedSkins = equipped
        )
    }

    private fun encodeProfile(p: PlayerProfile): String {
        val root = JSONObject()
        root.put("playerId", p.playerId)
        root.put("nickname", p.nickname)
        root.put("level", p.level)
        root.put("xp", p.xp)
        root.put("silver", p.silver)
        root.put("gold", p.gold)
        root.put("mmMmr", p.mmMmr)
        root.put("alliesMmr", p.alliesMmr)
        root.put("matchesPlayed", p.matchesPlayed)
        root.put("matchesWon", p.matchesWon)
        root.put("totalKills", p.totalKills)
        root.put("totalDeaths", p.totalDeaths)
        root.put("totalHeadshots", p.totalHeadshots)
        root.put("bombsPlanted", p.bombsPlanted)
        root.put("bombsDefused", p.bombsDefused)
        root.put("controls", encodeControls(p.controls))

        val skinsArr = JSONArray()
        p.ownedSkins.forEach { s ->
            val obj = JSONObject()
            obj.put("instanceId", s.instanceId)
            obj.put("skinId", s.skinId)
            obj.put("statTrackKills", s.statTrackKills)
            obj.put("obtainedAt", s.obtainedAt)
            skinsArr.put(obj)
        }
        root.put("ownedSkins", skinsArr)

        val eqObj = JSONObject()
        p.equippedSkins.forEach { (wId, sId) -> eqObj.put(wId, sId) }
        root.put("equippedSkins", eqObj)

        val histArr = JSONArray()
        p.history.take(25).forEach { h ->
            val obj = JSONObject()
            obj.put("id", h.id)
            obj.put("modeName", h.modeName)
            obj.put("mapName", h.mapName)
            obj.put("scoreCt", h.scoreCt)
            obj.put("scoreT", h.scoreT)
            obj.put("playerSide", h.playerSide.name)
            obj.put("won", h.won)
            obj.put("kills", h.kills)
            obj.put("deaths", h.deaths)
            obj.put("mmrDelta", h.mmrDelta)
            obj.put("timestamp", h.timestamp)
            histArr.put(obj)
        }
        root.put("history", histArr)
        return root.toString()
    }

    private fun encodeBtn(b: HudButtonConfig): JSONObject = JSONObject().apply {
        put("ox", b.offsetX.toDouble())
        put("oy", b.offsetY.toDouble())
        put("sc", b.scale.toDouble())
        put("al", b.alpha.toDouble())
    }

    private fun decodeBtn(o: JSONObject?): HudButtonConfig {
        if (o == null) return HudButtonConfig()
        return HudButtonConfig(
            offsetX = o.optDouble("ox", 0.0).toFloat(),
            offsetY = o.optDouble("oy", 0.0).toFloat(),
            scale = o.optDouble("sc", 1.0).toFloat(),
            alpha = o.optDouble("al", 0.85).toFloat()
        )
    }

    private fun encodeControls(c: ControlSettings): JSONObject = JSONObject().apply {
        put("sensitivity", c.sensitivity.toDouble())
        put("scopeSensitivity", c.scopeSensitivity.toDouble())
        put("aimAcceleration", c.aimAcceleration)
        put("invertY", c.invertY)
        put("leftFireButton", c.leftFireButton)
        put("crouchHoldMode", c.crouchHoldMode)
        put("combatLandscapeLock", c.combatLandscapeLock)
        put("showFps", c.showFps)
        put("crosshairColor", c.crosshairColor.name)
        put("crosshairSize", c.crosshairSize.toDouble())
        put("crosshairThickness", c.crosshairThickness.toDouble())
        put("crosshairDot", c.crosshairDot)
        put("dynamicCrosshair", c.dynamicCrosshair)
        put("soundEnabled", c.soundEnabled)
        put("hapticsEnabled", c.hapticsEnabled)
        put("hudLayout", JSONObject().apply {
            put("joystick", encodeBtn(c.hudLayout.joystick))
            put("fireRight", encodeBtn(c.hudLayout.fireRight))
            put("fireLeft", encodeBtn(c.hudLayout.fireLeft))
            put("jump", encodeBtn(c.hudLayout.jump))
            put("crouch", encodeBtn(c.hudLayout.crouch))
            put("reload", encodeBtn(c.hudLayout.reload))
            put("scope", encodeBtn(c.hudLayout.scope))
        })
    }

    private fun decodeControls(root: JSONObject): ControlSettings {
        val c = root.optJSONObject("controls") ?: return ControlSettings(
            sensitivity = root.optDouble("sensitivity", 1.0).toFloat(),
            soundEnabled = root.optBoolean("soundEnabled", true),
            hapticsEnabled = root.optBoolean("hapticsEnabled", true),
            dynamicCrosshair = root.optBoolean("dynamicCrosshair", true)
        )
        val hl = c.optJSONObject("hudLayout")
        return ControlSettings(
            sensitivity = c.optDouble("sensitivity", 1.0).toFloat(),
            scopeSensitivity = c.optDouble("scopeSensitivity", 0.55).toFloat(),
            aimAcceleration = c.optBoolean("aimAcceleration", true),
            invertY = c.optBoolean("invertY", false),
            leftFireButton = c.optBoolean("leftFireButton", false),
            crouchHoldMode = c.optBoolean("crouchHoldMode", false),
            combatLandscapeLock = c.optBoolean("combatLandscapeLock", false),
            showFps = c.optBoolean("showFps", true),
            crosshairColor = runCatching {
                CrosshairColorPreset.valueOf(c.optString("crosshairColor", CrosshairColorPreset.GREEN.name))
            }.getOrDefault(CrosshairColorPreset.GREEN),
            crosshairSize = c.optDouble("crosshairSize", 14.0).toFloat(),
            crosshairThickness = c.optDouble("crosshairThickness", 3.0).toFloat(),
            crosshairDot = c.optBoolean("crosshairDot", true),
            dynamicCrosshair = c.optBoolean("dynamicCrosshair", true),
            soundEnabled = c.optBoolean("soundEnabled", true),
            hapticsEnabled = c.optBoolean("hapticsEnabled", true),
            hudLayout = HudLayoutConfig(
                joystick = decodeBtn(hl?.optJSONObject("joystick")),
                fireRight = decodeBtn(hl?.optJSONObject("fireRight")),
                fireLeft = decodeBtn(hl?.optJSONObject("fireLeft")),
                jump = decodeBtn(hl?.optJSONObject("jump")),
                crouch = decodeBtn(hl?.optJSONObject("crouch")),
                reload = decodeBtn(hl?.optJSONObject("reload")),
                scope = decodeBtn(hl?.optJSONObject("scope"))
            )
        )
    }

    private fun decodeProfile(raw: String): PlayerProfile {
        val root = JSONObject(raw)
        val skinsList = mutableListOf<OwnedSkin>()
        val skinsArr = root.optJSONArray("ownedSkins") ?: JSONArray()
        for (i in 0 until skinsArr.length()) {
            val o = skinsArr.getJSONObject(i)
            skinsList.add(
                OwnedSkin(
                    instanceId = o.getString("instanceId"),
                    skinId = o.getString("skinId"),
                    statTrackKills = o.optInt("statTrackKills", 0),
                    obtainedAt = o.optLong("obtainedAt", 0L)
                )
            )
        }

        val eqMap = mutableMapOf<String, String>()
        val eqObj = root.optJSONObject("equippedSkins") ?: JSONObject()
        val keys = eqObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            eqMap[k] = eqObj.getString(k)
        }

        val histList = mutableListOf<MatchHistoryEntry>()
        val histArr = root.optJSONArray("history") ?: JSONArray()
        for (i in 0 until histArr.length()) {
            val o = histArr.getJSONObject(i)
            histList.add(
                MatchHistoryEntry(
                    id = o.getString("id"),
                    modeName = o.getString("modeName"),
                    mapName = o.getString("mapName"),
                    scoreCt = o.getInt("scoreCt"),
                    scoreT = o.getInt("scoreT"),
                    playerSide = runCatching { TeamSide.valueOf(o.getString("playerSide")) }.getOrDefault(TeamSide.CT),
                    won = o.getBoolean("won"),
                    kills = o.getInt("kills"),
                    deaths = o.getInt("deaths"),
                    mmrDelta = o.getInt("mmrDelta"),
                    timestamp = o.getLong("timestamp")
                )
            )
        }

        return PlayerProfile(
            playerId = root.optString("playerId", "local_player"),
            nickname = root.optString("nickname", "Operative"),
            level = root.optInt("level", 1),
            xp = root.optInt("xp", 0),
            silver = root.optInt("silver", 1000),
            gold = root.optInt("gold", 100),
            mmMmr = root.optInt("mmMmr", 650),
            alliesMmr = root.optInt("alliesMmr", 650),
            matchesPlayed = root.optInt("matchesPlayed", 0),
            matchesWon = root.optInt("matchesWon", 0),
            totalKills = root.optInt("totalKills", 0),
            totalDeaths = root.optInt("totalDeaths", 0),
            totalHeadshots = root.optInt("totalHeadshots", 0),
            bombsPlanted = root.optInt("bombsPlanted", 0),
            bombsDefused = root.optInt("bombsDefused", 0),
            ownedSkins = skinsList,
            equippedSkins = eqMap,
            history = histList,
            controls = decodeControls(root)
        )
    }
}
