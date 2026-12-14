package com.example.game

import com.example.model.GameMapId
import kotlin.math.*

enum class MaterialKind {
    WALL,
    CRATE,
    METAL_CONTAINER,
    PILLAR,
    SITE_MARKER
}

data class MapBox(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
    val material: MaterialKind,
    val colorRgb: Int
) {
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
    val centerZ: Float get() = (minZ + maxZ) * 0.5f
    val width: Float get() = maxX - minX
    val height: Float get() = maxY - minY
    val depth: Float get() = maxZ - minZ
}

data class BombSiteZone(
    val id: String,
    val x: Float,
    val z: Float,
    val radius: Float
)

data class SpawnLocation(
    val x: Float,
    val z: Float,
    val yawDeg: Float
)

data class WaypointNode(
    val id: Int,
    val x: Float,
    val z: Float,
    val tag: String, // "CT", "T", "A", "B", "MID"
    val neighbors: List<Int>
)

data class RayHitResult(
    val hit: Boolean,
    val distance: Float,
    val hitX: Float,
    val hitY: Float,
    val hitZ: Float
)

class TacticalMap(
    val id: GameMapId,
    val halfSize: Float,
    val boxes: List<MapBox>,
    val skylineBoxes: List<MapBox>,
    val siteA: BombSiteZone,
    val siteB: BombSiteZone,
    val ctSpawns: List<SpawnLocation>,
    val tSpawns: List<SpawnLocation>,
    val waypoints: List<WaypointNode>
) {
    fun groundHeightAt(x: Float, z: Float, currentY: Float, radius: Float = 0.35f): Float {
        var highest = 0f
        for (b in boxes) {
            if (b.material == MaterialKind.SITE_MARKER) continue
            if (b.maxY <= currentY + 0.32f &&
                x + radius > b.minX && x - radius < b.maxX &&
                z + radius > b.minZ && z - radius < b.maxZ
            ) {
                if (b.maxY > highest) highest = b.maxY
            }
        }
        return highest
    }

    fun resolveMovement(
        curX: Float,
        curZ: Float,
        nextX: Float,
        nextZ: Float,
        currentY: Float = 0f,
        radius: Float = 0.42f
    ): Pair<Float, Float> {
        var rx = nextX.coerceIn(-halfSize + radius + 0.6f, halfSize - radius - 0.6f)
        var rz = curZ.coerceIn(-halfSize + radius + 0.6f, halfSize - radius - 0.6f)

        // Slide X first (ignore boxes beneath our feet or high overhead)
        for (b in boxes) {
            if (b.minY > currentY + 1.7f || b.maxY <= currentY + 0.25f || b.material == MaterialKind.SITE_MARKER) continue
            if (rx + radius > b.minX && rx - radius < b.maxX && rz + radius > b.minZ && rz - radius < b.maxZ) {
                rx = curX
                break
            }
        }

        // Slide Z next
        var candidateZ = nextZ.coerceIn(-halfSize + radius + 0.6f, halfSize - radius - 0.6f)
        for (b in boxes) {
            if (b.minY > currentY + 1.7f || b.maxY <= currentY + 0.25f || b.material == MaterialKind.SITE_MARKER) continue
            if (rx + radius > b.minX && rx - radius < b.maxX && candidateZ + radius > b.minZ && candidateZ - radius < b.maxZ) {
                candidateZ = curZ
                break
            }
        }
        return rx to candidateZ
    }

    fun raycastWalls(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float = 120f
    ): RayHitResult {
        var closest = maxDist
        var didHit = false

        // Floor hit check
        if (dy < -0.0001f) {
            val tFloor = -oy / dy
            if (tFloor in 0.05f..closest) {
                closest = tFloor
                didHit = true
            }
        }

        for (b in boxes) {
            if (b.material == MaterialKind.SITE_MARKER) continue
            val t = intersectRayBox(ox, oy, oz, dx, dy, dz, b)
            if (t != null && t > 0.02f && t < closest) {
                closest = t
                didHit = true
            }
        }

        return RayHitResult(
            hit = didHit,
            distance = closest,
            hitX = ox + dx * closest,
            hitY = oy + dy * closest,
            hitZ = oz + dz * closest
        )
    }

    fun hasLineOfSight(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float): Boolean {
        val vx = x2 - x1
        val vy = y2 - y1
        val vz = z2 - z1
        val dist = sqrt(vx * vx + vy * vy + vz * vz)
        if (dist < 0.05f) return true
        val res = raycastWalls(x1, y1, z1, vx / dist, vy / dist, vz / dist, dist)
        return !res.hit || res.distance >= dist - 0.15f
    }

    fun findShortestPath(startX: Float, startZ: Float, targetNodeId: Int): List<WaypointNode> {
        val startNode = waypoints.minByOrNull { (it.x - startX).pow(2) + (it.z - startZ).pow(2) } ?: return emptyList()
        if (startNode.id == targetNodeId) return listOf(startNode)

        val queue = ArrayDeque<Int>()
        val parent = mutableMapOf<Int, Int>()
        val visited = mutableSetOf<Int>()
        queue.add(startNode.id)
        visited.add(startNode.id)

        var found = false
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == targetNodeId) {
                found = true
                break
            }
            val node = waypoints.firstOrNull { it.id == cur } ?: continue
            for (nb in node.neighbors) {
                if (nb !in visited) {
                    visited.add(nb)
                    parent[nb] = cur
                    queue.add(nb)
                }
            }
        }
        if (!found) return listOf(startNode)
        val path = mutableListOf<WaypointNode>()
        var trace: Int? = targetNodeId
        while (trace != null) {
            waypoints.firstOrNull { it.id == trace }?.let { path.add(it) }
            trace = parent[trace]
        }
        return path.reversed()
    }

    private fun intersectRayBox(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        b: MapBox
    ): Float? {
        var tMin = 0.0f
        var tMax = Float.MAX_VALUE

        val invDx = if (abs(dx) < 1e-6f) 1e6f else 1f / dx
        val t1x = (b.minX - ox) * invDx
        val t2x = (b.maxX - ox) * invDx
        tMin = max(tMin, min(t1x, t2x))
        tMax = min(tMax, max(t1x, t2x))
        if (tMax < tMin) return null

        val invDy = if (abs(dy) < 1e-6f) 1e6f else 1f / dy
        val t1y = (b.minY - oy) * invDy
        val t2y = (b.maxY - oy) * invDy
        tMin = max(tMin, min(t1y, t2y))
        tMax = min(tMax, max(t1y, t2y))
        if (tMax < tMin) return null

        val invDz = if (abs(dz) < 1e-6f) 1e6f else 1f / dz
        val t1z = (b.minZ - oz) * invDz
        val t2z = (b.maxZ - oz) * invDz
        tMin = max(tMin, min(t1z, t2z))
        tMax = min(tMax, max(t1z, t2z))
        if (tMax < tMin) return null

        return tMin
    }
}

object MapFactory {
    fun buildMap(mapId: GameMapId): TacticalMap {
        val half = 24f
        val wallRgb = mapId.wallColor
        val trimRgb = mapId.trimColor
        val crateRgb = when (mapId) {
            GameMapId.SANDSTONE -> 0xA8763E
            GameMapId.PROVINCE -> 0x8D633A
            GameMapId.RUST -> 0xB85D3B
        }
        val metalRgb = when (mapId) {
            GameMapId.SANDSTONE -> 0x62727B
            GameMapId.PROVINCE -> 0x546E7A
            GameMapId.RUST -> 0x375A7F
        }

        val boxes = mutableListOf<MapBox>()

        // Outer Arena Perimeter Walls
        boxes.add(MapBox(-half, 0f, -half, half, 4.5f, -half + 1f, MaterialKind.WALL, trimRgb))
        boxes.add(MapBox(-half, 0f, half - 1f, half, 4.5f, half, MaterialKind.WALL, trimRgb))
        boxes.add(MapBox(-half, 0f, -half, -half + 1f, 4.5f, half, MaterialKind.WALL, trimRgb))
        boxes.add(MapBox(half - 1f, 0f, -half, half, 4.5f, half, MaterialKind.WALL, trimRgb))

        // Mid Lane Architecture (Asymmetrical competitive 3-lane tactical layout)
        // Left separator wall (Separates Site A & Mid, with A-Short gap)
        boxes.add(MapBox(-9f, 0f, -15f, -7f, 3.6f, -3f, MaterialKind.WALL, wallRgb))
        boxes.add(MapBox(-9f, 0f, 3f, -7f, 3.6f, 14f, MaterialKind.WALL, wallRgb))
        // Right separator wall (Separates Site B & Mid, with B-connector gap)
        boxes.add(MapBox(7f, 0f, -14f, 9f, 3.6f, -2f, MaterialKind.WALL, wallRgb))
        boxes.add(MapBox(7f, 0f, 4f, 9f, 3.6f, 15f, MaterialKind.WALL, wallRgb))

        // Mid Center Pillar / Box Cover
        boxes.add(MapBox(-2.2f, 0f, -2.2f, 2.2f, 2.4f, 2.2f, MaterialKind.METAL_CONTAINER, metalRgb))
        boxes.add(MapBox(-4.8f, 0f, 5.5f, -2.5f, 1.4f, 7.5f, MaterialKind.CRATE, crateRgb))
        boxes.add(MapBox(2.5f, 0f, -7.5f, 4.8f, 1.4f, -5.5f, MaterialKind.CRATE, crateRgb))

        // Bombsite A (West side, x ~ -16, z ~ -2)
        boxes.add(MapBox(-17.5f, 0f, -4.5f, -14.5f, 1.8f, -1.5f, MaterialKind.CRATE, crateRgb))
        boxes.add(MapBox(-17.0f, 1.8f, -4.0f, -15.0f, 3.2f, -2.0f, MaterialKind.CRATE, crateRgb)) // double stack
        boxes.add(MapBox(-13.5f, 0f, 2.5f, -11.5f, 1.5f, 4.5f, MaterialKind.CRATE, crateRgb))
        boxes.add(MapBox(-20.0f, 0f, -10.0f, -15.0f, 3.2f, -8.5f, MaterialKind.WALL, wallRgb))

        // Bombsite B (East side, x ~ 16, z ~ 0)
        boxes.add(MapBox(14.5f, 0f, -1.5f, 17.8f, 2.1f, 2.0f, MaterialKind.METAL_CONTAINER, metalRgb))
        boxes.add(MapBox(12.0f, 0f, -5.5f, 14.0f, 1.4f, -3.5f, MaterialKind.CRATE, crateRgb))
        boxes.add(MapBox(18.0f, 0f, 6.0f, 21.0f, 2.6f, 8.0f, MaterialKind.WALL, wallRgb))
        boxes.add(MapBox(12.5f, 0f, 7.5f, 15.0f, 1.5f, 9.5f, MaterialKind.CRATE, crateRgb))

        // Spawn cover walls
        boxes.add(MapBox(-4.0f, 0f, -16.5f, 4.0f, 2.2f, -14.8f, MaterialKind.WALL, trimRgb))
        boxes.add(MapBox(-4.0f, 0f, 14.8f, 4.0f, 2.2f, 16.5f, MaterialKind.WALL, trimRgb))

        // Extra map-specific flavor structures
        if (mapId == GameMapId.RUST) {
            boxes.add(MapBox(-6.0f, 0f, -11.0f, -2.5f, 2.6f, -9.0f, MaterialKind.METAL_CONTAINER, 0x8D3B2E))
            boxes.add(MapBox(2.5f, 0f, 9.0f, 6.0f, 2.6f, 11.0f, MaterialKind.METAL_CONTAINER, 0x2E5D73))
        } else if (mapId == GameMapId.PROVINCE) {
            boxes.add(MapBox(-13f, 0f, -14f, -11f, 3.0f, -11.5f, MaterialKind.PILLAR, trimRgb))
            boxes.add(MapBox(11f, 0f, 11.5f, 13f, 3.0f, 14f, MaterialKind.PILLAR, trimRgb))
        }

        // Visual floor pads for Site A and Site B
        boxes.add(MapBox(-19.5f, 0.01f, -5.5f, -11.5f, 0.05f, 3.5f, MaterialKind.SITE_MARKER, 0xD32F2F))
        boxes.add(MapBox(11.5f, 0.01f, -4.5f, 19.5f, 0.05f, 4.5f, MaterialKind.SITE_MARKER, 0xE65100))

        val siteA = BombSiteZone("A", -15.5f, -0.5f, 4.6f)
        val siteB = BombSiteZone("B", 15.5f, 0.0f, 4.6f)

        // CT spawns North (negative Z), facing South (+Z -> yaw = 0f)
        val ctSpawns = listOf(
            SpawnLocation(-3.5f, -19.5f, 0f),
            SpawnLocation(0.0f, -20.0f, 0f),
            SpawnLocation(3.5f, -19.5f, 0f),
            SpawnLocation(-6.0f, -19.0f, 15f),
            SpawnLocation(6.0f, -19.0f, -15f)
        )
        // T spawns South (positive Z), facing North (-Z -> yaw = 180f)
        val tSpawns = listOf(
            SpawnLocation(-3.5f, 19.5f, 180f),
            SpawnLocation(0.0f, 20.0f, 180f),
            SpawnLocation(3.5f, 19.5f, 180f),
            SpawnLocation(-6.0f, 19.0f, 165f),
            SpawnLocation(6.0f, 19.0f, 195f)
        )

        // 13-node tactical waypoint graph for reliable bot pathfinding
        val waypoints = listOf(
            WaypointNode(0, 0f, -19f, "CT", listOf(1, 2, 3)),
            WaypointNode(1, -13f, -17f, "CT", listOf(0, 4)),
            WaypointNode(2, 0f, -10f, "MID", listOf(0, 6, 7)),
            WaypointNode(3, 13f, -17f, "CT", listOf(0, 5)),
            WaypointNode(4, -15f, -6f, "A", listOf(1, 8)),
            WaypointNode(5, 15f, -6f, "B", listOf(3, 10)),
            WaypointNode(6, -5f, 0f, "MID", listOf(2, 8, 9)),
            WaypointNode(7, 5f, 0f, "MID", listOf(2, 10, 9)),
            WaypointNode(8, -15f, 1f, "A", listOf(4, 6, 11)), // Site A center
            WaypointNode(9, 0f, 10f, "MID", listOf(6, 7, 12)),
            WaypointNode(10, 15f, 1f, "B", listOf(5, 7, 12)), // Site B center
            WaypointNode(11, -14f, 16f, "T", listOf(8, 12)),
            WaypointNode(12, 0f, 19f, "T", listOf(9, 11, 13)),
            WaypointNode(13, 14f, 16f, "T", listOf(10, 12))
        )

        // Distant Skyline Silhouettes outside arena walls for depth
        val skyline = mutableListOf<MapBox>()
        val farCol1 = when (mapId) {
            GameMapId.SANDSTONE -> 0xB8986E
            GameMapId.PROVINCE -> 0x8C7E6A
            GameMapId.RUST -> 0x454D57
        }
        val farCol2 = when (mapId) {
            GameMapId.SANDSTONE -> 0x9C7D56
            GameMapId.PROVINCE -> 0x6D6355
            GameMapId.RUST -> 0x353C45
        }
        skyline.add(MapBox(-34f, 0f, -38f, -26f, 14f, -30f, MaterialKind.WALL, farCol1))
        skyline.add(MapBox(-12f, 0f, -42f, -4f, 18f, -34f, MaterialKind.PILLAR, farCol2))
        skyline.add(MapBox(16f, 0f, -40f, 26f, 12f, -31f, MaterialKind.WALL, farCol1))
        skyline.add(MapBox(32f, 0f, -12f, 40f, 16f, -2f, MaterialKind.WALL, farCol2))
        skyline.add(MapBox(30f, 0f, 22f, 39f, 11f, 31f, MaterialKind.WALL, farCol1))
        skyline.add(MapBox(-24f, 0f, 32f, -14f, 15f, 40f, MaterialKind.WALL, farCol2))
        skyline.add(MapBox(4f, 0f, 34f, 13f, 19f, 42f, MaterialKind.PILLAR, farCol1))
        skyline.add(MapBox(-40f, 0f, 6f, -32f, 13f, 16f, MaterialKind.WALL, farCol2))

        return TacticalMap(
            id = mapId,
            halfSize = half,
            boxes = boxes,
            skylineBoxes = skyline,
            siteA = siteA,
            siteB = siteB,
            ctSpawns = ctSpawns,
            tSpawns = tSpawns,
            waypoints = waypoints
        )
    }
}
