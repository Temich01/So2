package com.example.game

import com.example.model.*
import kotlin.math.*
import kotlin.random.Random

class BotAiState(
    var targetWaypointId: Int = 8,
    var path: List<WaypointNode> = emptyList(),
    var pathIndex: Int = 0,
    var targetEnemyId: String? = null,
    var enemySpottedAtMs: Long = 0L,
    var lastDecisionMs: Long = 0L,
    var strafeDir: Float = 1f,
    var nextStrafeFlipMs: Long = 0L,
    var isHoldingAngle: Boolean = false,
    var assignedSiteId: String = if (Random.nextBoolean()) "A" else "B"
)

object BotAiSystem {

    fun performBotBuy(bot: CombatEntity, difficulty: BotDifficulty, roundNumber: Int) {
        if (roundNumber == 1) {
            // Pistol round: Kevlar or Deagle
            if (bot.money >= 650 && Random.nextBoolean()) {
                bot.armor = 100f
                bot.money -= 650
            }
            return
        }

        // Smart economy management
        val saveThreshold = if (difficulty.smartTactics) 2400 else 1500
        if (bot.money < saveThreshold && difficulty.smartTactics) {
            // Eco round - maybe Deagle
            if (bot.money >= 1700) {
                bot.secondaryWeaponId = "deagle"
                bot.activeSlot = 1
                bot.money -= 700
            }
            return
        }

        if (bot.armor < 80f && bot.money >= 1000) {
            bot.armor = 100f
            bot.hasHelmet = true
            bot.money -= 1000
        }

        if (bot.team == TeamSide.CT && !bot.hasDefuseKit && bot.money >= 3200) {
            bot.hasDefuseKit = true
            bot.money -= 400
        }

        val desiredPrimary = when {
            bot.money >= 4750 && difficulty.smartTactics && Random.nextFloat() < 0.22f -> "awm"
            bot.team == TeamSide.T && bot.money >= 2700 -> "akr"
            bot.team == TeamSide.CT && bot.money >= 2900 -> "m4"
            bot.team == TeamSide.CT && bot.money >= 2050 -> "famas"
            bot.money >= 2350 -> "p90"
            bot.money >= 1200 -> "ump45"
            else -> null
        }

        if (desiredPrimary != null) {
            val def = WeaponCatalog.weaponById(desiredPrimary)
            if (bot.money >= def.price && bot.primaryWeaponId != desiredPrimary) {
                bot.money -= def.price
                bot.primaryWeaponId = desiredPrimary
                bot.activeSlot = 0
                bot.magAmmo = def.magSize
                bot.reserveAmmo = def.reserveAmmo
            }
        }
    }

    fun updateBot(
        bot: CombatEntity,
        allEntities: List<CombatEntity>,
        map: TacticalMap,
        bombState: BombState,
        bombX: Float,
        bombZ: Float,
        mode: GameMode,
        difficulty: BotDifficulty,
        dt: Float,
        nowMs: Long,
        aiState: BotAiState,
        onBotShoot: (CombatEntity, Boolean) -> Unit,
        onBotPlantProgress: (CombatEntity, Float) -> Unit,
        onBotDefuseProgress: (CombatEntity, Float) -> Unit
    ) {
        if (!bot.alive) return

        // 1. Perception: Find closest visible enemy
        val enemies = allEntities.filter { it.alive && it.team != bot.team }
        var bestTarget: CombatEntity? = null
        var bestDist = Float.MAX_VALUE
        for (e in enemies) {
            val dx = e.x - bot.x
            val dz = e.z - bot.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 42f && map.hasLineOfSight(bot.x, 1.5f, bot.z, e.x, 1.4f, e.z)) {
                if (dist < bestDist) {
                    bestDist = dist
                    bestTarget = e
                }
            }
        }

        if (bestTarget != null) {
            if (aiState.targetEnemyId != bestTarget.id) {
                aiState.targetEnemyId = bestTarget.id
                aiState.enemySpottedAtMs = nowMs
            }
        } else {
            aiState.targetEnemyId = null
        }

        // 2. Combat Handling
        if (bestTarget != null) {
            val dx = bestTarget.x - bot.x
            val dz = bestTarget.z - bot.z
            val targetYaw = Math.toDegrees(atan2(-dx.toDouble(), dz.toDouble())).toFloat()
            val eyeDiff = (if (bestTarget.isCrouching) 1.0f else 1.45f) - (if (bot.isCrouching) 1.05f else 1.55f)
            val horizDist = max(0.5f, sqrt(dx * dx + dz * dz))
            val targetPitch = Math.toDegrees(atan2(eyeDiff.toDouble(), horizDist.toDouble())).toFloat()

            // Smooth turn rate based on difficulty
            val turnSpeed = when (difficulty) {
                BotDifficulty.WEAK -> 180f
                BotDifficulty.MEDIUM -> 300f
                BotDifficulty.STRONG -> 480f
                BotDifficulty.SMART -> 680f
            }
            bot.yaw = moveAngleTowards(bot.yaw, targetYaw, turnSpeed * dt)
            bot.pitch = moveAngleTowards(bot.pitch, targetPitch, turnSpeed * 0.7f * dt)

            // Tactical Crouch / Strafe
            if (nowMs > aiState.nextStrafeFlipMs) {
                aiState.strafeDir = if (Random.nextBoolean()) 1f else -1f
                aiState.nextStrafeFlipMs = nowMs + Random.nextLong(350L, 900L)
            }
            val shouldStrafe = Random.nextFloat() < difficulty.strafeChance
            bot.isCrouching = difficulty.smartTactics && bestDist in 6f..18f && Random.nextFloat() < 0.35f

            if (shouldStrafe && bestDist > 3.5f) {
                val rad = Math.toRadians(bot.yaw.toDouble())
                val rightX = cos(rad).toFloat() * aiState.strafeDir
                val rightZ = sin(rad).toFloat() * aiState.strafeDir
                val speed = 3.2f * bot.currentWeaponDef().moveSpeedMult
                val (nx, nz) = map.resolveMovement(bot.x, bot.z, bot.x + rightX * speed * dt, bot.z + rightZ * speed * dt)
                bot.vx = (nx - bot.x) / max(0.001f, dt)
                bot.vz = (nz - bot.z) / max(0.001f, dt)
                bot.x = nx
                bot.z = nz
            } else {
                bot.vx = 0f
                bot.vz = 0f
            }

            // Fire once reaction timer elapsed
            val angleError = abs(shortestAngleDiff(bot.yaw, targetYaw))
            if (nowMs - aiState.enemySpottedAtMs >= difficulty.reactionMs && angleError < 18f) {
                if (bot.magAmmo <= 0 && !bot.isReloading) {
                    bot.startReload(nowMs)
                } else if (!bot.isReloading && nowMs >= bot.fireCooldownUntilMs) {
                    val wantHeadshot = Random.nextFloat() < difficulty.headshotChance
                    onBotShoot(bot, wantHeadshot)
                }
            }
            return
        }

        // 3. Reload when safe
        val wDef = bot.currentWeaponDef()
        if (bot.magAmmo < wDef.magSize / 3 && bot.reserveAmmo > 0 && !bot.isReloading) {
            bot.startReload(nowMs)
        }
        bot.isCrouching = false

        // 4. Objective & Bomb AI
        if (mode.hasBomb) {
            // T with bomb inside site -> Plant!
            if (bot.team == TeamSide.T && bot.hasBomb && bombState == BombState.CARRIED) {
                val inA = hypot(bot.x - map.siteA.x, bot.z - map.siteA.z) < map.siteA.radius - 0.6f
                val inB = hypot(bot.x - map.siteB.x, bot.z - map.siteB.z) < map.siteB.radius - 0.6f
                if (inA || inB) {
                    bot.vx = 0f
                    bot.vz = 0f
                    onBotPlantProgress(bot, dt)
                    return
                }
            }

            // CT near planted bomb -> Defuse!
            if (bot.team == TeamSide.CT && bombState == BombState.PLANTED) {
                val dBomb = hypot(bot.x - bombX, bot.z - bombZ)
                if (dBomb < 2.3f) {
                    bot.vx = 0f
                    bot.vz = 0f
                    onBotDefuseProgress(bot, dt)
                    return
                }
            }
        }

        // 5. Strategic Navigation
        if (nowMs - aiState.lastDecisionMs > 1800L || aiState.path.isEmpty()) {
            aiState.lastDecisionMs = nowMs
            val targetNodeId = chooseTacticalTargetNode(bot, map, bombState, bombX, bombZ, mode, difficulty, aiState)
            if (targetNodeId != aiState.targetWaypointId || aiState.path.isEmpty()) {
                aiState.targetWaypointId = targetNodeId
                aiState.path = map.findShortestPath(bot.x, bot.z, targetNodeId)
                aiState.pathIndex = 0
            }
        }

        val wp = aiState.path.getOrNull(aiState.pathIndex)
        if (wp != null) {
            val dx = wp.x - bot.x
            val dz = wp.z - bot.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 1.3f) {
                if (aiState.pathIndex < aiState.path.lastIndex) {
                    aiState.pathIndex++
                } else {
                    aiState.path = emptyList()
                }
            } else {
                val moveYaw = Math.toDegrees(atan2(-dx.toDouble(), dz.toDouble())).toFloat()
                bot.yaw = moveAngleTowards(bot.yaw, moveYaw, 260f * dt)
                bot.pitch = moveAngleTowards(bot.pitch, 0f, 180f * dt)
                val speed = 4.6f * bot.currentWeaponDef().moveSpeedMult
                val (nx, nz) = map.resolveMovement(bot.x, bot.z, bot.x + (dx / dist) * speed * dt, bot.z + (dz / dist) * speed * dt)
                bot.vx = (nx - bot.x) / max(0.001f, dt)
                bot.vz = (nz - bot.z) / max(0.001f, dt)
                bot.x = nx
                bot.z = nz
                bot.walkBobPhase += dt * 9f
            }
        }
    }

    private fun chooseTacticalTargetNode(
        bot: CombatEntity,
        map: TacticalMap,
        bombState: BombState,
        bombX: Float,
        bombZ: Float,
        mode: GameMode,
        difficulty: BotDifficulty,
        aiState: BotAiState
    ): Int {
        if (!mode.hasBomb) {
            // TDM: roam toward Mid or opposite spawn
            val roamNodes = listOf(2, 6, 7, 8, 9, 10)
            return roamNodes.random()
        }

        if (bombState == BombState.PLANTED) {
            val plantedAtA = hypot(bombX - map.siteA.x, bombZ - map.siteA.z) < hypot(bombX - map.siteB.x, bombZ - map.siteB.z)
            return if (bot.team == TeamSide.CT) {
                if (plantedAtA) 8 else 10
            } else {
                // T guards planted site from nearby node
                if (plantedAtA) listOf(4, 6, 8).random() else listOf(5, 7, 10).random()
            }
        }

        if (bot.team == TeamSide.T) {
            return if (bot.hasBomb || difficulty.smartTactics) {
                if (aiState.assignedSiteId == "A") 8 else 10
            } else {
                listOf(6, 7, 8, 10).random()
            }
        } else {
            // CT splits defense across A, Mid, B
            return when {
                aiState.assignedSiteId == "A" -> listOf(4, 8, 6).random()
                aiState.assignedSiteId == "B" -> listOf(5, 10, 7).random()
                else -> 2
            }
        }
    }

    private fun shortestAngleDiff(current: Float, target: Float): Float {
        var diff = (target - current) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    private fun moveAngleTowards(current: Float, target: Float, maxDelta: Float): Float {
        val diff = shortestAngleDiff(current, target)
        return if (abs(diff) <= maxDelta) target else current + sign(diff) * maxDelta
    }
}
