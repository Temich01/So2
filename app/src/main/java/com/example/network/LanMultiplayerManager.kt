package com.example.network

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.example.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.*
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class LobbyRoomState(
    val lobbyId: String = "",
    val isHost: Boolean = false,
    val hostIp: String = "",
    val mode: GameMode = GameMode.COMPETITIVE_MM,
    val map: GameMapId = GameMapId.SANDSTONE,
    val botDifficulty: BotDifficulty = BotDifficulty.SMART,
    val members: List<LobbyMember> = emptyList(),
    val isConnected: Boolean = false,
    val statusMessage: String = ""
)

data class RemotePlayerInput(
    val playerId: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val pitch: Float,
    val isCrouching: Boolean,
    val isFiring: Boolean,
    val weaponId: String,
    val skinId: String,
    val isPlanting: Boolean,
    val isDefusing: Boolean,
    val shotEventSeq: Int = 0
)

class LanMultiplayerManager(private val context: Context) {

    companion object {
        const val DISCOVERY_PORT = 41235
        const val GAME_PORT = 41236
        private const val TAG = "LanMultiplayer"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _discoveredLobbies = MutableStateFlow<List<DiscoveredLobby>>(emptyList())
    val discoveredLobbies: StateFlow<List<DiscoveredLobby>> = _discoveredLobbies.asStateFlow()

    private val _lobbyState = MutableStateFlow(LobbyRoomState())
    val lobbyState: StateFlow<LobbyRoomState> = _lobbyState.asStateFlow()

    private val _incomingSnapshots = MutableSharedFlow<JSONObject>(extraBufferCapacity = 32)
    val incomingSnapshots = _incomingSnapshots.asSharedFlow()

    private val _matchStartSignal = MutableSharedFlow<LobbyRoomState>(extraBufferCapacity = 4)
    val matchStartSignal = _matchStartSignal.asSharedFlow()

    val remoteInputs = ConcurrentHashMap<String, RemotePlayerInput>()
    private val pendingClientShots = ConcurrentHashMap<String, Int>()

    private var serverSocket: ServerSocket? = null
    private val clientHandlers = ConcurrentHashMap<String, ClientConnection>()
    private var clientSocket: Socket? = null
    private var clientWriter: PrintWriter? = null

    private var discoveryListenJob: Job? = null
    private var broadcastJob: Job? = null
    private var acceptJob: Job? = null
    private var clientReadJob: Job? = null

    private var multicastLock: WifiManager.MulticastLock? = null

    private inner class ClientConnection(
        val id: String,
        val socket: Socket,
        val writer: PrintWriter,
        val reader: BufferedReader
    )

    fun getLocalIpAddress(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "IP lookup failed", e)
        }
        return "127.0.0.1"
    }

    fun startDiscovery() {
        if (discoveryListenJob?.isActive == true) return
        acquireMulticastLock()
        discoveryListenJob = scope.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(DISCOVERY_PORT))
                    soTimeout = 1500
                }
                val buf = ByteArray(2048)
                while (isActive) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        val json = JSONObject(String(packet.data, 0, packet.length))
                        if (json.optString("magic") == "STRIKEOPS2_LAN") {
                            val lobby = DiscoveredLobby(
                                lobbyId = json.getString("lobbyId"),
                                hostName = json.getString("hostName"),
                                hostIp = packet.address.hostAddress ?: json.optString("hostIp"),
                                port = json.optInt("port", GAME_PORT),
                                mode = runCatching { GameMode.valueOf(json.getString("mode")) }.getOrDefault(GameMode.COMPETITIVE_MM),
                                map = runCatching { GameMapId.valueOf(json.getString("map")) }.getOrDefault(GameMapId.SANDSTONE),
                                botDifficulty = runCatching { BotDifficulty.valueOf(json.getString("botDifficulty")) }.getOrDefault(BotDifficulty.SMART),
                                playerCount = json.optInt("playerCount", 1),
                                maxPlayers = json.optInt("maxPlayers", 10),
                                lastSeenMs = System.currentTimeMillis()
                            )
                            val myId = _lobbyState.value.lobbyId
                            if (lobby.lobbyId != myId) {
                                val now = System.currentTimeMillis()
                                val current = _discoveredLobbies.value.filter {
                                    it.lobbyId != lobby.lobbyId && (now - it.lastSeenMs) < 5000L
                                } + lobby
                                _discoveredLobbies.value = current
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        val now = System.currentTimeMillis()
                        _discoveredLobbies.value = _discoveredLobbies.value.filter { (now - it.lastSeenMs) < 5000L }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Discovery listener stopped: ${e.message}")
            } finally {
                socket?.close()
            }
        }
    }

    fun stopDiscovery() {
        discoveryListenJob?.cancel()
        discoveryListenJob = null
    }

    fun hostLobby(
        profile: PlayerProfile,
        mode: GameMode,
        map: GameMapId,
        botDifficulty: BotDifficulty
    ) {
        leaveLobby()
        acquireMulticastLock()
        val lobbyId = UUID.randomUUID().toString().take(8)
        val localIp = getLocalIpAddress()

        val hostMember = LobbyMember(
            id = profile.playerId,
            nickname = profile.nickname,
            team = TeamSide.CT,
            isHost = true,
            isBot = false,
            rankName = profile.mmRank.shortName
        )

        _lobbyState.value = LobbyRoomState(
            lobbyId = lobbyId,
            isHost = true,
            hostIp = localIp,
            mode = mode,
            map = map,
            botDifficulty = botDifficulty,
            members = listOf(hostMember),
            isConnected = true,
            statusMessage = "Лобби создано ($localIp)"
        )

        startTcpServer(profile.nickname)
        startUdpBeacon(profile.nickname)
    }

    fun updateHostConfig(mode: GameMode, map: GameMapId, botDifficulty: BotDifficulty) {
        if (!_lobbyState.value.isHost) return
        _lobbyState.value = _lobbyState.value.copy(
            mode = mode,
            map = map,
            botDifficulty = botDifficulty
        )
        broadcastLobbyState()
    }

    fun switchMyTeam(playerId: String, newTeam: TeamSide) {
        val state = _lobbyState.value
        if (state.isHost) {
            val updated = state.members.map {
                if (it.id == playerId) it.copy(team = newTeam) else it
            }
            _lobbyState.value = state.copy(members = updated)
            broadcastLobbyState()
        } else {
            sendToHost(JSONObject().apply {
                put("type", "SWITCH_TEAM")
                put("playerId", playerId)
                put("team", newTeam.name)
            })
        }
    }

    fun joinLobby(
        hostIp: String,
        port: Int = GAME_PORT,
        profile: PlayerProfile,
        preferredTeam: TeamSide = TeamSide.T
    ) {
        leaveLobby()
        _lobbyState.value = LobbyRoomState(
            isHost = false,
            hostIp = hostIp,
            isConnected = false,
            statusMessage = "Подключение к $hostIp..."
        )
        clientReadJob = scope.launch {
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(hostIp, port), 4000)
                sock.tcpNoDelay = true
                clientSocket = sock
                val writer = PrintWriter(sock.getOutputStream(), true)
                clientWriter = writer
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))

                // Send hello
                writer.println(JSONObject().apply {
                    put("type", "HELLO")
                    put("playerId", profile.playerId)
                    put("nickname", profile.nickname)
                    put("rankName", profile.mmRank.shortName)
                    put("preferredTeam", preferredTeam.name)
                }.toString())

                while (isActive) {
                    val line = reader.readLine() ?: break
                    val msg = JSONObject(line)
                    when (msg.optString("type")) {
                        "LOBBY_STATE" -> {
                            val parsed = parseLobbyState(msg, hostIp)
                            _lobbyState.value = parsed
                        }
                        "START_MATCH" -> {
                            val parsed = parseLobbyState(msg, hostIp)
                            _lobbyState.value = parsed
                            _matchStartSignal.tryEmit(parsed)
                        }
                        "GAME_SNAPSHOT" -> {
                            _incomingSnapshots.tryEmit(msg)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Client error: ${e.message}")
                _lobbyState.value = _lobbyState.value.copy(
                    isConnected = false,
                    statusMessage = "Не удалось подключиться: ${e.localizedMessage}"
                )
            }
        }
    }

    fun startMatchFromHost() {
        val state = _lobbyState.value
        if (!state.isHost) return
        val filled = buildFullRoster(state)
        val finalState = state.copy(members = filled)
        _lobbyState.value = finalState
        val payload = encodeLobbyState("START_MATCH", finalState)
        broadcastRawToClients(payload.toString())
        _matchStartSignal.tryEmit(finalState)
    }

    fun buildFullRoster(state: LobbyRoomState): List<LobbyMember> {
        val humans = state.members.filter { !it.isBot }
        val maxPerTeam = state.mode.maxPerTeam
        val ctHumans = humans.filter { it.team == TeamSide.CT }.take(maxPerTeam)
        val tHumans = humans.filter { it.team == TeamSide.T }.take(maxPerTeam)
        val specHumans = humans.filter { it.team == TeamSide.SPECTATOR }

        val botNamesCt = listOf("Alpha_AI", "Vanguard_AI", "Specter_AI", "Frost_AI", "Falcon_AI")
        val botNamesT = listOf("Viper_AI", "Kobra_AI", "Nomad_AI", "Phantom_AI", "Razor_AI")

        val result = mutableListOf<LobbyMember>()
        result.addAll(ctHumans)
        for (i in ctHumans.size until maxPerTeam) {
            result.add(
                LobbyMember(
                    id = "bot_ct_$i",
                    nickname = botNamesCt.getOrElse(i) { "CT_Bot_$i" },
                    team = TeamSide.CT,
                    isHost = false,
                    isBot = true,
                    rankName = state.botDifficulty.titleRu
                )
            )
        }
        result.addAll(tHumans)
        for (i in tHumans.size until maxPerTeam) {
            result.add(
                LobbyMember(
                    id = "bot_t_$i",
                    nickname = botNamesT.getOrElse(i) { "T_Bot_$i" },
                    team = TeamSide.T,
                    isHost = false,
                    isBot = true,
                    rankName = state.botDifficulty.titleRu
                )
            )
        }
        result.addAll(specHumans)
        return result
    }

    fun sendClientInput(input: RemotePlayerInput) {
        if (_lobbyState.value.isHost) return
        val json = JSONObject().apply {
            put("type", "INPUT")
            put("playerId", input.playerId)
            put("x", input.x.toDouble())
            put("y", input.y.toDouble())
            put("z", input.z.toDouble())
            put("yaw", input.yaw.toDouble())
            put("pitch", input.pitch.toDouble())
            put("crouch", input.isCrouching)
            put("fire", input.isFiring)
            put("weaponId", input.weaponId)
            put("skinId", input.skinId)
            put("plant", input.isPlanting)
            put("defuse", input.isDefusing)
            put("shotSeq", input.shotEventSeq)
        }
        sendToHost(json)
    }

    fun broadcastGameSnapshot(snapshot: JSONObject) {
        if (!_lobbyState.value.isHost || clientHandlers.isEmpty()) return
        broadcastRawToClients(snapshot.toString())
    }

    fun consumeClientShot(playerId: String, seq: Int): Boolean {
        val prev = pendingClientShots[playerId] ?: 0
        if (seq > prev) {
            pendingClientShots[playerId] = seq
            return true
        }
        return false
    }

    private fun startTcpServer(hostName: String) {
        acceptJob = scope.launch {
            try {
                val ss = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(GAME_PORT))
                }
                serverSocket = ss
                while (isActive) {
                    val sock = ss.accept()
                    sock.tcpNoDelay = true
                    launch { handleConnectedClient(sock) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "TCP server closed: ${e.message}")
            }
        }
    }

    private suspend fun handleConnectedClient(sock: Socket) {
        var memberId = ""
        try {
            val writer = PrintWriter(sock.getOutputStream(), true)
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            while (currentCoroutineContext().isActive) {
                val line = reader.readLine() ?: break
                val msg = JSONObject(line)
                when (msg.optString("type")) {
                    "HELLO" -> {
                        memberId = msg.getString("playerId")
                        val nickname = msg.getString("nickname")
                        val rankName = msg.optString("rankName", "S1")
                        val prefTeam = runCatching { TeamSide.valueOf(msg.optString("preferredTeam", "T")) }
                            .getOrDefault(TeamSide.T)
                        clientHandlers[memberId] = ClientConnection(memberId, sock, writer, reader)
                        val st = _lobbyState.value
                        val humanCtCount = st.members.count { !it.isBot && it.team == TeamSide.CT }
                        val humanTCount = st.members.count { !it.isBot && it.team == TeamSide.T }
                        val assignedTeam = when {
                            prefTeam == TeamSide.SPECTATOR -> TeamSide.SPECTATOR
                            prefTeam == TeamSide.CT && humanCtCount < st.mode.maxPerTeam -> TeamSide.CT
                            prefTeam == TeamSide.T && humanTCount < st.mode.maxPerTeam -> TeamSide.T
                            humanTCount < st.mode.maxPerTeam -> TeamSide.T
                            humanCtCount < st.mode.maxPerTeam -> TeamSide.CT
                            else -> TeamSide.SPECTATOR
                        }
                        val newMember = LobbyMember(
                            id = memberId,
                            nickname = nickname,
                            team = assignedTeam,
                            isHost = false,
                            isBot = false,
                            rankName = rankName
                        )
                        val updatedMembers = st.members.filter { it.id != memberId } + newMember
                        _lobbyState.value = st.copy(members = updatedMembers)
                        broadcastLobbyState()
                    }
                    "SWITCH_TEAM" -> {
                        val pid = msg.getString("playerId")
                        val team = runCatching { TeamSide.valueOf(msg.getString("team")) }.getOrDefault(TeamSide.CT)
                        val st = _lobbyState.value
                        val updated = st.members.map {
                            if (it.id == pid) it.copy(team = team) else it
                        }
                        _lobbyState.value = st.copy(members = updated)
                        broadcastLobbyState()
                    }
                    "INPUT" -> {
                        val pid = msg.getString("playerId")
                        remoteInputs[pid] = RemotePlayerInput(
                            playerId = pid,
                            x = msg.optDouble("x", 0.0).toFloat(),
                            y = msg.optDouble("y", 0.0).toFloat(),
                            z = msg.optDouble("z", 0.0).toFloat(),
                            yaw = msg.optDouble("yaw", 0.0).toFloat(),
                            pitch = msg.optDouble("pitch", 0.0).toFloat(),
                            isCrouching = msg.optBoolean("crouch", false),
                            isFiring = msg.optBoolean("fire", false),
                            weaponId = msg.optString("weaponId", "akr"),
                            skinId = msg.optString("skinId", "akr_default"),
                            isPlanting = msg.optBoolean("plant", false),
                            isDefusing = msg.optBoolean("defuse", false),
                            shotEventSeq = msg.optInt("shotSeq", 0)
                        )
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            if (memberId.isNotEmpty()) {
                clientHandlers.remove(memberId)
                remoteInputs.remove(memberId)
                val st = _lobbyState.value
                _lobbyState.value = st.copy(members = st.members.filter { it.id != memberId })
                broadcastLobbyState()
            }
            runCatching { sock.close() }
        }
    }

    private fun startUdpBeacon(hostName: String) {
        broadcastJob = scope.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket().apply { broadcast = true }
                while (isActive) {
                    val st = _lobbyState.value
                    val payload = JSONObject().apply {
                        put("magic", "STRIKEOPS2_LAN")
                        put("lobbyId", st.lobbyId)
                        put("hostName", hostName)
                        put("hostIp", st.hostIp)
                        put("port", GAME_PORT)
                        put("mode", st.mode.name)
                        put("map", st.map.name)
                        put("botDifficulty", st.botDifficulty.name)
                        put("playerCount", st.members.count { !it.isBot })
                        put("maxPlayers", st.mode.maxPerTeam * 2)
                    }.toString().toByteArray()

                    val targets = getBroadcastAddresses()
                    for (addr in targets) {
                        runCatching {
                            socket.send(DatagramPacket(payload, payload.size, addr, DISCOVERY_PORT))
                        }
                    }
                    delay(1000L)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Beacon stopped: ${e.message}")
            } finally {
                socket?.close()
            }
        }
    }

    private fun getBroadcastAddresses(): List<InetAddress> {
        val list = mutableListOf<InetAddress>()
        runCatching { list.add(InetAddress.getByName("255.255.255.255")) }
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                if (intf.isLoopback || !intf.isUp) continue
                for (ia in intf.interfaceAddresses) {
                    ia.broadcast?.let { list.add(it) }
                }
            }
        }
        return list.distinct()
    }

    private fun broadcastLobbyState() {
        val json = encodeLobbyState("LOBBY_STATE", _lobbyState.value)
        broadcastRawToClients(json.toString())
    }

    private fun broadcastRawToClients(raw: String) {
        scope.launch {
            clientHandlers.values.forEach { conn ->
                runCatching { conn.writer.println(raw) }
            }
        }
    }

    private fun sendToHost(json: JSONObject) {
        scope.launch {
            runCatching { clientWriter?.println(json.toString()) }
        }
    }

    private fun encodeLobbyState(type: String, state: LobbyRoomState): JSONObject {
        return JSONObject().apply {
            put("type", type)
            put("lobbyId", state.lobbyId)
            put("mode", state.mode.name)
            put("map", state.map.name)
            put("botDifficulty", state.botDifficulty.name)
            val arr = JSONArray()
            state.members.forEach { m ->
                arr.put(JSONObject().apply {
                    put("id", m.id)
                    put("nickname", m.nickname)
                    put("team", m.team.name)
                    put("isHost", m.isHost)
                    put("isBot", m.isBot)
                    put("rankName", m.rankName)
                })
            }
            put("members", arr)
        }
    }

    private fun parseLobbyState(msg: JSONObject, hostIp: String): LobbyRoomState {
        val arr = msg.optJSONArray("members") ?: JSONArray()
        val list = mutableListOf<LobbyMember>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                LobbyMember(
                    id = o.getString("id"),
                    nickname = o.getString("nickname"),
                    team = runCatching { TeamSide.valueOf(o.getString("team")) }.getOrDefault(TeamSide.CT),
                    isHost = o.optBoolean("isHost", false),
                    isBot = o.optBoolean("isBot", false),
                    rankName = o.optString("rankName", "S1")
                )
            )
        }
        return LobbyRoomState(
            lobbyId = msg.optString("lobbyId"),
            isHost = false,
            hostIp = hostIp,
            mode = runCatching { GameMode.valueOf(msg.getString("mode")) }.getOrDefault(GameMode.COMPETITIVE_MM),
            map = runCatching { GameMapId.valueOf(msg.getString("map")) }.getOrDefault(GameMapId.SANDSTONE),
            botDifficulty = runCatching { BotDifficulty.valueOf(msg.getString("botDifficulty")) }.getOrDefault(BotDifficulty.SMART),
            members = list,
            isConnected = true,
            statusMessage = "Подключено к $hostIp"
        )
    }

    fun leaveLobby() {
        broadcastJob?.cancel()
        acceptJob?.cancel()
        clientReadJob?.cancel()
        runCatching { serverSocket?.close() }
        runCatching { clientSocket?.close() }
        clientHandlers.values.forEach { runCatching { it.socket.close() } }
        clientHandlers.clear()
        remoteInputs.clear()
        pendingClientShots.clear()
        serverSocket = null
        clientSocket = null
        clientWriter = null
        _lobbyState.value = LobbyRoomState()
        releaseMulticastLock()
    }

    private fun acquireMulticastLock() {
        runCatching {
            if (multicastLock == null) {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                multicastLock = wm?.createMulticastLock("StrikeOpsLanLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
    }
}
