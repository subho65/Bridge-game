package com.example.physics

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.ui.theme.BallWavePalette
import com.example.ui.theme.ConfettiPalette
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * 60fps substepped 2D physics simulation for "DROP THE BRIDGE!".
 *
 * Supports multi-level configurations with dynamic ramp counts (5 or 6 bridges),
 * bottom-left or bottom-right glass jars, bridge-by-bridge escalating toughness,
 * Newton's cradle ball-train impulse transfer, shattering debris, and win confetti.
 */
class BridgePhysicsEngine(
    initialLevel: LevelConfig = LevelCatalog.getLevel(1),
    private val listener: PhysicsEventListener? = null
) {
    companion object {
        const val WORLD_WIDTH = 450f
        const val WORLD_HEIGHT = 650f

        private const val RAIL_THICKNESS = 4.5f
        private const val MAX_DEBRIS = 420
        private const val MAX_CONFETTI = 180

        private const val SUBSTEPS = 6
        private const val SOLVER_ITERATIONS = 5
        private const val MAX_BALL_SPEED = 470f

        private const val RAMP_ROLL_DAMPING = 0.9994f
        private const val JAR_DAMPING = 0.992f
    }

    var currentLevel: LevelConfig = initialLevel
        private set

    val ramps: List<RampDef> get() = currentLevel.ramps
    val walls: List<WallDef> get() = currentLevel.walls
    val jar: JarDef get() = currentLevel.jar
    val rampCount: Int get() = currentLevel.rampCount
    val slatsPerRamp: Int get() = currentLevel.slatsPerRamp
    val totalSlats: Int get() = currentLevel.totalSlats

    val slats: MutableList<Slat> = ArrayList(600)
    private var slatsByRamp: Array<ArrayList<Slat>> = emptyArray()
    private var firstIntactOnRamp: IntArray = IntArray(0)

    val balls: MutableList<Ball> = ArrayList(128)
    val debris: MutableList<Debris> = ArrayList(MAX_DEBRIS)
    val confetti: MutableList<ConfettiParticle> = ArrayList(MAX_CONFETTI)
    val impactRings: MutableList<ImpactRing> = ArrayList(32)

    var slatsSmashed: Int = 0
        private set
    var ballsInJar: Int = 0
        private set
    var hasWon: Boolean = false
        private set
    var winElapsedTime: Float = 0f
        private set

    /**
     * 1-based index of the current leading bridge (1..rampCount) that still has intact slats.
     */
    val activeBridgeIndex: Int
        get() {
            for (r in 0 until rampCount) {
                if (firstIntactOnRamp[r] < slatsPerRamp) return r + 1
            }
            return rampCount
        }

    val activeBridgeToughness: Float
        get() {
            val idx = (activeBridgeIndex - 1).coerceIn(0, currentLevel.bridgeToughness.lastIndex)
            return currentLevel.bridgeToughness[idx]
        }

    private var nextBallId = 1
    private var waveColorIndex = 0
    private var ballsSpawnedInCurrentWave = 0
    private var comboStep = 0
    private var timeSinceLastSmash = 10f
    private var trailTickCounter = 0

    private val random = Random(System.nanoTime())

    init {
        loadLevel(initialLevel)
    }

    fun loadLevel(level: LevelConfig) {
        currentLevel = level
        reset()
    }

    fun reset() {
        val count = currentLevel.rampCount
        val perRamp = currentLevel.slatsPerRamp

        slats.clear()
        slatsByRamp = Array(count) { ArrayList(perRamp) }
        firstIntactOnRamp = IntArray(count)

        balls.clear()
        debris.clear()
        confetti.clear()
        impactRings.clear()

        slatsSmashed = 0
        ballsInJar = 0
        hasWon = false
        winElapsedTime = 0f
        nextBallId = 1
        waveColorIndex = 0
        ballsSpawnedInCurrentWave = 0
        comboStep = 0
        timeSinceLastSmash = 10f
        trailTickCounter = 0

        buildSlats()
    }

    private fun buildSlats() {
        val level = currentLevel
        var slatId = 0

        for (rampIndex in 0 until level.rampCount) {
            val ramp = level.ramps[rampIndex]
            val (startColor, endColor) = level.rampGradients[rampIndex]

            // Keep slats strictly downstream of the incoming drop zone so no ball
            // can ever land behind an intact slat and leave it stranded.
            val isLastRamp = rampIndex == level.rampCount - 1
            val startT = when {
                rampIndex == 0 -> 0.135f
                isLastRamp && level.jarOnLeft -> 0.172f
                else -> 0.155f
            }
            val endT = if (isLastRamp) 0.974f else 0.968f
            val slatWidth = level.bridgeSlatWidth[rampIndex]
            val slatHeight = level.bridgeSlatHeight[rampIndex]
            val slatHealth = level.bridgeSlatHealth[rampIndex]

            for (i in 0 until level.slatsPerRamp) {
                val frac = i / (level.slatsPerRamp - 1f)
                val t = startT + (endT - startT) * frac
                val (bx, by) = ramp.pointAt(t)
                val color = lerp(startColor, endColor, frac)

                val slat = Slat(
                    id = slatId++,
                    rampIndex = rampIndex,
                    indexOnRamp = i,
                    baseX = bx,
                    baseY = by - RAIL_THICKNESS * 0.5f,
                    height = slatHeight,
                    width = slatWidth,
                    color = color,
                    maxHealth = slatHealth,
                    health = slatHealth
                )
                slats.add(slat)
                slatsByRamp[rampIndex].add(slat)
            }
        }
    }

    fun advanceWaveColor() {
        waveColorIndex = (waveColorIndex + 1) % BallWavePalette.size
        ballsSpawnedInCurrentWave = 0
    }

    fun spawnBall(): Boolean {
        val level = currentLevel
        if (balls.size >= level.maxBalls) {
            return false
        }

        val radius = level.ballRadius
        val spawnX = 34f + (random.nextFloat() - 0.5f) * 3.5f
        val spawnY = (level.ramps[0].startY - 34f).coerceAtLeast(18f)

        for (b in balls) {
            if (hypot(b.x - spawnX, b.y - spawnY) < radius * 1.85f) {
                return false
            }
        }

        val color = BallWavePalette[waveColorIndex]
        ballsSpawnedInCurrentWave++
        if (ballsSpawnedInCurrentWave >= 4) {
            ballsSpawnedInCurrentWave = 0
            waveColorIndex = (waveColorIndex + 1) % BallWavePalette.size
        }

        val ball = Ball(
            id = nextBallId++,
            x = spawnX,
            y = spawnY,
            vx = 48f + random.nextFloat() * 14f,
            vy = 18f,
            radius = radius,
            color = color
        )
        balls.add(ball)
        addImpactRing(spawnX, spawnY, color, maxRadius = 22f, maxLife = 0.22f)
        listener?.onBallSpawned()
        return true
    }

    fun step(frameDt: Float) {
        val clampedDt = frameDt.coerceIn(0.001f, 0.033f)
        val subDt = clampedDt / SUBSTEPS

        timeSinceLastSmash += clampedDt
        if (timeSinceLastSmash > 0.38f) {
            comboStep = 0
        }
        if (hasWon) {
            winElapsedTime += clampedDt
        }

        for (r in 0 until rampCount) {
            val idx = firstIntactOnRamp[r]
            if (idx < slatsPerRamp) {
                val leadSlat = slatsByRamp[r][idx]
                leadSlat.stress = max(0f, leadSlat.stress - clampedDt * 2.4f)
            }
        }

        for (sub in 0 until SUBSTEPS) {
            stepPhysicsSubstep(subDt, reversePairOrder = (sub % 2 == 1))
        }

        trailTickCounter++
        if (trailTickCounter % 2 == 0) {
            for (b in balls) {
                b.pushTrail()
            }
        }

        updateDebris(clampedDt)
        updateConfetti(clampedDt)
        updateImpactRings(clampedDt)
        checkWinCondition()
    }

    private fun stepPhysicsSubstep(dt: Float, reversePairOrder: Boolean) {
        val ballCount = balls.size
        if (ballCount == 0) return

        val gravity = currentLevel.gravity

        for (i in 0 until ballCount) {
            val b = balls[i]
            if (b.bounceCooldown > 0f) {
                b.bounceCooldown = max(0f, b.bounceCooldown - dt)
            }

            b.vy += gravity * dt

            val speedSq = b.vx * b.vx + b.vy * b.vy
            if (speedSq > MAX_BALL_SPEED * MAX_BALL_SPEED) {
                val scale = MAX_BALL_SPEED / kotlin.math.sqrt(speedSq)
                b.vx *= scale
                b.vy *= scale
            }

            b.x += b.vx * dt
            b.y += b.vy * dt

            val damping = if (b.inJar) JAR_DAMPING else RAMP_ROLL_DAMPING
            b.vx *= damping
            b.vy *= damping
        }

        for (i in 0 until ballCount) {
            val b = balls[i]
            solveRampCollisions(b)
            solveWallCollisions(b)
            solveJarCollisions(b)
            solveSlatCollisions(b, dt)
        }

        for (iter in 0 until SOLVER_ITERATIONS) {
            val sweepReverse = if (iter % 2 == 0) reversePairOrder else !reversePairOrder
            solveBallBallCollisions(sweepReverse)

            for (i in 0 until ballCount) {
                val b = balls[i]
                solveRampCollisions(b)
                solveJarCollisions(b)
                solveSlatCollisions(b, dt * 0.25f)
            }
        }
    }

    private fun solveRampCollisions(ball: Ball) {
        val r = ball.radius + RAIL_THICKNESS * 0.5f

        for (ramp in ramps) {
            val relX = ball.x - ramp.startX
            val relY = ball.y - ramp.startY
            val proj = relX * ramp.dirX + relY * ramp.dirY

            if (proj < -ball.radius || proj > ramp.length + ball.radius) continue

            val clampedProj = proj.coerceIn(0f, ramp.length)
            val closestX = ramp.startX + ramp.dirX * clampedProj
            val closestY = ramp.startY + ramp.dirY * clampedProj

            val dx = ball.x - closestX
            val dy = ball.y - closestY
            val distSq = dx * dx + dy * dy

            if (distSq < r * r && distSq > 0.00001f) {
                val dist = kotlin.math.sqrt(distSq)
                val nx = dx / dist
                val ny = dy / dist
                val penetration = r - dist

                ball.x += nx * penetration
                ball.y += ny * penetration

                val vn = ball.vx * nx + ball.vy * ny
                if (vn < 0f) {
                    val restitution = if (abs(vn) > 150f) 0.22f else 0.04f
                    ball.vx -= (1f + restitution) * vn * nx
                    ball.vy -= (1f + restitution) * vn * ny

                    if (ball.currentRamp != ramp.index && proj in 0f..ramp.length) {
                        ball.currentRamp = ramp.index
                        val vAlong = ball.vx * ramp.dirX + ball.vy * ramp.dirY
                        if (vAlong < 72f) {
                            ball.vx += ramp.dirX * (72f - vAlong) * 0.45f
                            ball.vy += ramp.dirY * (72f - vAlong) * 0.45f
                        }
                    }
                }
            }
        }
    }

    private fun solveWallCollisions(ball: Ball) {
        for (wall in walls) {
            if (ball.y + ball.radius < wall.topY || ball.y - ball.radius > wall.bottomY) continue

            val signedDist = (ball.x - wall.x) * wall.normalX
            if (signedDist < ball.radius && signedDist > -ball.radius * 1.4f) {
                val penetration = ball.radius - signedDist
                ball.x += wall.normalX * penetration

                val vn = ball.vx * wall.normalX
                if (vn < 0f) {
                    val impactSpeed = -vn
                    val restitution = 0.42f
                    ball.vx -= (1f + restitution) * vn * wall.normalX

                    if (impactSpeed > 75f && ball.bounceCooldown <= 0f) {
                        ball.bounceCooldown = 0.14f
                        val intensity = ((impactSpeed - 75f) / 220f).coerceIn(0.2f, 1.0f)
                        listener?.onWallBounce(intensity)
                        addImpactRing(wall.x, ball.y, ball.color, maxRadius = 18f, maxLife = 0.2f)
                    }
                }
            }
        }

        val minX = 18f + ball.radius
        val maxX = WORLD_WIDTH - 18f - ball.radius
        if (ball.x < minX) {
            ball.x = minX
            if (ball.vx < 0f) ball.vx = -ball.vx * 0.35f
        } else if (ball.x > maxX) {
            ball.x = maxX
            if (ball.vx > 0f) ball.vx = -ball.vx * 0.35f
        }
        if (ball.y > WORLD_HEIGHT - ball.radius) {
            ball.y = WORLD_HEIGHT - ball.radius
            if (ball.vy > 0f) ball.vy = -ball.vy * 0.35f
        }
    }

    private fun solveJarCollisions(ball: Ball) {
        val j = jar
        val r = ball.radius

        val insideHorizontal = ball.x > j.left + r * 0.5f && ball.x < j.right - r * 0.5f
        if (!ball.inJar && insideHorizontal && ball.y > j.top + 4f) {
            ball.inJar = true
            ballsInJar++
            addImpactRing(ball.x, j.top + 6f, ball.color, maxRadius = 24f, maxLife = 0.26f)
            if (hasWon && ballsInJar <= 22) {
                spawnMiniJarSparks(ball.x, j.top + 8f, ball.color)
            }
        }

        // Open-side catching funnel lip (left lip when jar is on right, right lip when jar is on left)
        if (currentLevel.jarOnLeft) {
            solveSegmentCollision(
                ball,
                j.right + j.lipFlare,
                j.top - j.lipHeight,
                j.right,
                j.top,
                restitution = 0.35f
            )
        } else {
            solveSegmentCollision(
                ball,
                j.left - j.lipFlare,
                j.top - j.lipHeight,
                j.left,
                j.top,
                restitution = 0.35f
            )
        }

        solveSegmentCollision(ball, j.left, j.top, j.left, j.bottom, restitution = 0.36f)
        solveSegmentCollision(ball, j.right, j.top, j.right, j.bottom, restitution = 0.36f)
        solveSegmentCollision(ball, j.left, j.bottom, j.right, j.bottom, restitution = 0.32f)
    }

    private fun solveSegmentCollision(
        ball: Ball,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        restitution: Float
    ) {
        val abx = bx - ax
        val aby = by - ay
        val abLenSq = abx * abx + aby * aby
        if (abLenSq < 0.0001f) return

        val t = (((ball.x - ax) * abx + (ball.y - ay) * aby) / abLenSq).coerceIn(0f, 1f)
        val cx = ax + abx * t
        val cy = ay + aby * t

        val dx = ball.x - cx
        val dy = ball.y - cy
        val distSq = dx * dx + dy * dy
        val r = ball.radius + 1.5f

        if (distSq < r * r && distSq > 0.00001f) {
            val dist = kotlin.math.sqrt(distSq)
            val nx = dx / dist
            val ny = dy / dist
            val pen = r - dist

            ball.x += nx * pen
            ball.y += ny * pen

            val vn = ball.vx * nx + ball.vy * ny
            if (vn < 0f) {
                val impact = -vn
                val effRest = if (impact > 40f) restitution else 0.04f
                ball.vx -= (1f + effRest) * vn * nx
                ball.vy -= (1f + effRest) * vn * ny

                if (impact > 110f && ball.bounceCooldown <= 0f) {
                    ball.bounceCooldown = 0.16f
                    listener?.onWallBounce(((impact - 110f) / 240f).coerceIn(0.15f, 0.7f))
                }
            }
        }
    }

    private fun solveSlatCollisions(ball: Ball, dt: Float) {
        if (ball.inJar) return

        val level = currentLevel
        for (rampIndex in 0 until level.rampCount) {
            var leadIdx = firstIntactOnRamp[rampIndex]
            if (leadIdx >= level.slatsPerRamp) continue

            val ramp = level.ramps[rampIndex]
            val rampSlatHeight = level.bridgeSlatHeight[rampIndex]
            val rampBreakSpeed = level.bridgeBreakSpeed[rampIndex]
            val rampDrag = level.bridgeSlatDrag[rampIndex]

            val relX = ball.x - ramp.startX
            val relY = ball.y - ramp.startY
            val perpDist = relX * ramp.normalX + relY * ramp.normalY
            if (perpDist < -ball.radius || perpDist > rampSlatHeight + ball.radius) continue

            val ballS = relX * ramp.dirX + relY * ramp.dirY
            if (ballS < 0f || ballS > ramp.length + ball.radius) continue

            var checks = 0
            while (leadIdx < level.slatsPerRamp && checks < 3) {
                val slat = slatsByRamp[rampIndex][leadIdx]
                if (!slat.intact) {
                    leadIdx++
                    firstIntactOnRamp[rampIndex] = leadIdx
                    continue
                }

                val slatS = (slat.baseX - ramp.startX) * ramp.dirX +
                    (slat.baseY - ramp.startY) * ramp.dirY
                val contactThreshold = slatS - slat.width * 0.5f - ball.radius

                if (ballS < contactThreshold) {
                    break
                }

                val vForward = ball.vx * ramp.dirX + ball.vy * ramp.dirY
                val trainSupport = countRearTrainBalls(ball, ramp, ballS, rampSlatHeight)

                val effectiveBreakSpeed = max(26f + rampIndex * 6f, rampBreakSpeed - trainSupport * 4.4f)
                val staticCrushThreshold = 6 + rampIndex
                if (trainSupport >= staticCrushThreshold) {
                    slat.health -= dt * (trainSupport - staticCrushThreshold + 1.8f) * 1.75f
                    slat.stress = max(slat.stress, 0.72f)
                }

                if (vForward >= effectiveBreakSpeed || slat.health <= 0f) {
                    if (vForward >= effectiveBreakSpeed) {
                        val impactDamage = 1.0f +
                            ((vForward - effectiveBreakSpeed) / 70f) +
                            trainSupport * 0.16f
                        slat.health -= impactDamage
                    }

                    val dragMultiplier = (1f - trainSupport * 0.055f).coerceAtLeast(0.46f)

                    if (slat.health <= 0f) {
                        shatterSlat(slat, ball, ramp)
                        leadIdx++
                        firstIntactOnRamp[rampIndex] = leadIdx

                        val drag = rampDrag * dragMultiplier
                        val newVForward = max(0f, vForward - drag)
                        val deltaV = newVForward - vForward
                        ball.vx += ramp.dirX * deltaV
                        ball.vy += ramp.dirY * deltaV
                        checks++
                    } else {
                        val pushBack = ballS - contactThreshold
                        ball.x -= ramp.dirX * pushBack
                        ball.y -= ramp.dirY * pushBack

                        val chipDrain = (rampDrag * 0.82f * dragMultiplier).coerceAtLeast(vForward * 0.7f)
                        val newVForward = max(0f, vForward - chipDrain)
                        val deltaV = newVForward - vForward
                        ball.vx += ramp.dirX * deltaV
                        ball.vy += ramp.dirY * deltaV

                        slat.stress = 1.0f
                        spawnChipSparks(slat, ramp)
                        listener?.onSlatChipped(rampIndex)
                        break
                    }
                } else {
                    val pushBack = ballS - contactThreshold
                    ball.x -= ramp.dirX * pushBack
                    ball.y -= ramp.dirY * pushBack

                    if (vForward > 0f) {
                        ball.vx -= ramp.dirX * vForward * 1.04f
                        ball.vy -= ramp.dirY * vForward * 1.04f
                    }
                    slat.stress = max(slat.stress, (0.28f + trainSupport * 0.09f).coerceAtMost(0.95f))
                    break
                }
            }
        }
    }

    private fun countRearTrainBalls(
        leadBall: Ball,
        ramp: RampDef,
        leadS: Float,
        rampSlatHeight: Float
    ): Int {
        var count = 0
        val ballRadius = currentLevel.ballRadius
        val maxChainDist = ballRadius * 2.4f * 14f
        for (other in balls) {
            if (other.id == leadBall.id || other.inJar) continue
            val rx = other.x - ramp.startX
            val ry = other.y - ramp.startY
            val perp = rx * ramp.normalX + ry * ramp.normalY
            if (perp < -ballRadius || perp > rampSlatHeight + ballRadius) continue

            val otherS = rx * ramp.dirX + ry * ramp.dirY
            val gapBehind = leadS - otherS
            if (gapBehind > 0f && gapBehind < maxChainDist) {
                count++
            }
        }
        return count
    }

    private fun spawnChipSparks(slat: Slat, ramp: RampDef) {
        for (k in 0 until 2) {
            if (debris.size >= MAX_DEBRIS) {
                debris.removeAt(0)
            }
            debris.add(
                Debris(
                    x = slat.baseX,
                    y = slat.baseY - slat.height * (0.35f + random.nextFloat() * 0.45f),
                    vx = -ramp.dirX * (35f + random.nextFloat() * 65f) + (random.nextFloat() - 0.5f) * 40f,
                    vy = -85f - random.nextFloat() * 80f,
                    angle = random.nextFloat() * 3.14f,
                    angularVel = (random.nextFloat() - 0.5f) * 20f,
                    width = slat.width * 0.7f,
                    height = 3.2f,
                    color = Color.White,
                    alpha = 0.95f,
                    life = 0f,
                    maxLife = 0.32f + random.nextFloat() * 0.16f
                )
            )
        }
    }

    private fun shatterSlat(slat: Slat, ball: Ball, ramp: RampDef) {
        slat.intact = false
        slatsSmashed++

        if (timeSinceLastSmash < 0.34f) {
            comboStep = (comboStep + 1).coerceAtMost(32)
        } else {
            comboStep = 0
        }
        timeSinceLastSmash = 0f

        listener?.onSlatSmashed(slat.rampIndex, comboStep)

        val shardCount = if (debris.size > MAX_DEBRIS - 20) 2 else 4
        val topY = slat.baseY - slat.height

        for (k in 0 until shardCount) {
            if (debris.size >= MAX_DEBRIS) {
                debris.removeAt(0)
            }
            val frac = (k + 0.5f) / shardCount
            val sx = slat.baseX + (random.nextFloat() - 0.5f) * 2f
            val sy = topY + slat.height * frac

            val ejectForward = (55f + random.nextFloat() * 110f) * ramp.dirX
            val ejectUp = -65f - random.nextFloat() * 120f

            debris.add(
                Debris(
                    x = sx,
                    y = sy,
                    vx = ejectForward + ball.vx * 0.22f + (random.nextFloat() - 0.5f) * 65f,
                    vy = ejectUp,
                    angle = (random.nextFloat() - 0.5f) * 0.6f,
                    angularVel = (random.nextFloat() - 0.5f) * 16f,
                    width = slat.width * (0.9f + random.nextFloat() * 0.4f),
                    height = (slat.height / shardCount) * (0.85f + random.nextFloat() * 0.45f),
                    color = slat.color,
                    alpha = 1f,
                    life = 0f,
                    maxLife = 0.65f + random.nextFloat() * 0.45f
                )
            )
        }
    }

    private fun solveBallBallCollisions(reverseOrder: Boolean) {
        val n = balls.size
        if (n < 2) return

        val outerRange = if (reverseOrder) (n - 1) downTo 1 else 0 until (n - 1)
        for (i in outerRange) {
            val a = balls[i]
            val innerRange = if (reverseOrder) (i - 1) downTo 0 else (i + 1) until n
            for (j in innerRange) {
                val b = balls[j]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val minDist = a.radius + b.radius
                val distSq = dx * dx + dy * dy

                if (distSq < minDist * minDist && distSq > 0.00001f) {
                    val dist = kotlin.math.sqrt(distSq)
                    val nx = dx / dist
                    val ny = dy / dist
                    val overlap = minDist - dist

                    val halfOverlap = overlap * 0.5f
                    a.x -= nx * halfOverlap
                    a.y -= ny * halfOverlap
                    b.x += nx * halfOverlap
                    b.y += ny * halfOverlap

                    val rvx = b.vx - a.vx
                    val rvy = b.vy - a.vy
                    val velAlongNormal = rvx * nx + rvy * ny

                    if (velAlongNormal < 0f) {
                        val bothInJar = a.inJar && b.inJar
                        val restitution = if (bothInJar) 0.34f else 0.86f
                        val impulse = -(1f + restitution) * velAlongNormal * 0.5f

                        a.vx -= impulse * nx
                        a.vy -= impulse * ny
                        b.vx += impulse * nx
                        b.vy += impulse * ny

                        val impactSpeed = -velAlongNormal
                        if (!bothInJar && impactSpeed > 155f && a.bounceCooldown <= 0f && b.bounceCooldown <= 0f) {
                            a.bounceCooldown = 0.14f
                            b.bounceCooldown = 0.14f
                            addImpactRing(
                                (a.x + b.x) * 0.5f,
                                (a.y + b.y) * 0.5f,
                                b.color,
                                maxRadius = 20f,
                                maxLife = 0.22f
                            )
                            listener?.onWallBounce(((impactSpeed - 155f) / 240f).coerceIn(0.18f, 0.65f))
                        }
                    }
                }
            }
        }
    }

    private fun checkWinCondition() {
        if (!hasWon && slatsSmashed >= totalSlats && ballsInJar > 0) {
            hasWon = true
            winElapsedTime = 0f
            spawnWinConfettiBurst()
            listener?.onWinJarReached()
        }
    }

    private fun spawnWinConfettiBurst() {
        val j = jar
        val originX = j.centerX
        val originY = j.top + 8f
        val burstCount = if (currentLevel.number == LevelCatalog.levels.size) 150 else 115

        for (i in 0 until burstCount) {
            val angle = -Math.PI.toFloat() * (0.08f + random.nextFloat() * 0.84f)
            val speed = 135f + random.nextFloat() * 345f
            val color = ConfettiPalette[i % ConfettiPalette.size]
            val isSpark = i % 3 == 0

            confetti.add(
                ConfettiParticle(
                    x = originX + (random.nextFloat() - 0.5f) * j.width * 0.7f,
                    y = originY + (random.nextFloat() - 0.5f) * 14f,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 60f,
                    angle = random.nextFloat() * 6.28f,
                    angularVel = (random.nextFloat() - 0.5f) * 14f,
                    size = if (isSpark) 3.2f + random.nextFloat() * 2.5f else 5f + random.nextFloat() * 4f,
                    isSpark = isSpark,
                    color = color,
                    life = 0f,
                    maxLife = 1.8f + random.nextFloat() * 1.4f
                )
            )
        }
        addImpactRing(originX, originY, Color.White, maxRadius = 92f, maxLife = 0.55f)
    }

    private fun spawnMiniJarSparks(x: Float, y: Float, color: Color) {
        for (i in 0 until 8) {
            if (confetti.size >= MAX_CONFETTI) break
            val angle = -Math.PI.toFloat() * (0.15f + random.nextFloat() * 0.7f)
            val speed = 70f + random.nextFloat() * 130f
            confetti.add(
                ConfettiParticle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    angle = 0f,
                    angularVel = 8f,
                    size = 2.8f + random.nextFloat() * 2f,
                    isSpark = true,
                    color = color,
                    life = 0f,
                    maxLife = 0.8f + random.nextFloat() * 0.45f
                )
            )
        }
    }

    private fun addImpactRing(x: Float, y: Float, color: Color, maxRadius: Float, maxLife: Float) {
        if (impactRings.size >= 32) {
            impactRings.removeAt(0)
        }
        impactRings.add(
            ImpactRing(
                x = x,
                y = y,
                color = color,
                radius = 5f,
                maxRadius = maxRadius,
                life = 0f,
                maxLife = maxLife
            )
        )
    }

    private fun updateDebris(dt: Float) {
        val gravity = currentLevel.gravity
        var i = debris.size - 1
        while (i >= 0) {
            val d = debris[i]
            d.life += dt
            if (d.life >= d.maxLife || d.y > WORLD_HEIGHT + 30f) {
                debris.removeAt(i)
            } else {
                d.vy += gravity * 0.85f * dt
                d.vx *= 0.992f
                d.x += d.vx * dt
                d.y += d.vy * dt
                d.angle += d.angularVel * dt
                d.alpha = (1f - d.life / d.maxLife).coerceIn(0f, 1f)
            }
            i--
        }
    }

    private fun updateConfetti(dt: Float) {
        val gravity = currentLevel.gravity
        var i = confetti.size - 1
        while (i >= 0) {
            val c = confetti[i]
            c.life += dt
            if (c.life >= c.maxLife) {
                confetti.removeAt(i)
            } else {
                c.vy += gravity * (if (c.isSpark) 0.45f else 0.28f) * dt
                c.vx *= 0.985f
                c.x += c.vx * dt
                c.y += c.vy * dt
                c.angle += c.angularVel * dt
            }
            i--
        }
    }

    private fun updateImpactRings(dt: Float) {
        var i = impactRings.size - 1
        while (i >= 0) {
            val ring = impactRings[i]
            ring.life += dt
            if (ring.life >= ring.maxLife) {
                impactRings.removeAt(i)
            } else {
                val p = ring.life / ring.maxLife
                ring.radius = 5f + (ring.maxRadius - 5f) * (1f - (1f - p) * (1f - p))
            }
            i--
        }
    }
}
