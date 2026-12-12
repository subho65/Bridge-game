package com.example.physics

import androidx.compose.ui.graphics.Color

/**
 * Defines a single sloped metallic rail in logical world coordinates (450 x 650).
 */
data class RampDef(
    val index: Int,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val slopeRight: Boolean
) {
    val dx: Float = endX - startX
    val dy: Float = endY - startY
    val length: Float = kotlin.math.hypot(dx, dy)
    // Unit vector pointing down the ramp in the direction of ball travel
    val dirX: Float = dx / length
    val dirY: Float = dy / length
    // Outward upward-pointing unit normal (always points toward -Y, above the rail)
    val normalX: Float
    val normalY: Float

    init {
        val rawNx = -dirY
        val rawNy = dirX
        if (rawNy < 0f) {
            normalX = rawNx
            normalY = rawNy
        } else {
            normalX = -rawNx
            normalY = -rawNy
        }
    }

    fun pointAt(t: Float): Pair<Float, Float> =
        (startX + dx * t) to (startY + dy * t)
}

/**
 * Vertical turning bumper wall segment that guides balls cleanly onto the ramp below.
 */
data class WallDef(
    val x: Float,
    val topY: Float,
    val bottomY: Float,
    val normalX: Float // -1f for right-side wall pushing left, +1f for left-side wall pushing right
)

/**
 * Open-top glass jar at bottom-right catching all balls after Ramp 5.
 */
data class JarDef(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    val lipFlare: Float = 9f,
    val lipHeight: Float = 10f
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) * 0.5f
}

/**
 * One of 500 breakable vertical neon slats standing upright along the 5 ramps.
 * Deeper bridges have higher [maxHealth] so each bridge feels progressively tougher.
 */
class Slat(
    val id: Int,
    val rampIndex: Int,
    val indexOnRamp: Int,
    val baseX: Float,
    val baseY: Float,
    val height: Float,
    val width: Float,
    val color: Color,
    val maxHealth: Float = 1f,
    var health: Float = maxHealth,
    var intact: Boolean = true,
    var stress: Float = 0f // 0..1 visual wobble/glow when pressed by stalled balls
) {
    val damageFraction: Float
        get() = if (maxHealth <= 0f) 0f else (1f - health / maxHealth).coerceIn(0f, 1f)
}

/**
 * Glowing physics ball rolling down the zig-zag ramps and forming momentum trains.
 */
class Ball(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val color: Color,
    var inJar: Boolean = false,
    var currentRamp: Int = 0,
    var bounceCooldown: Float = 0f,
    val trailX: FloatArray = FloatArray(TRAIL_LENGTH) { x },
    val trailY: FloatArray = FloatArray(TRAIL_LENGTH) { y },
    var trailHead: Int = 0
) {
    fun pushTrail() {
        trailHead = (trailHead + 1) % TRAIL_LENGTH
        trailX[trailHead] = x
        trailY[trailHead] = y
    }

    companion object {
        const val TRAIL_LENGTH = 7
    }
}

/**
 * Shattered neon slat fragment falling with gravity and fading out.
 */
class Debris(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var angularVel: Float,
    var width: Float,
    var height: Float,
    val color: Color,
    var alpha: Float = 1f,
    var life: Float = 0f,
    val maxLife: Float = 1.0f
)

/**
 * Celebratory confetti / spark particle bursting around the jar upon winning.
 */
class ConfettiParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var angularVel: Float,
    val size: Float,
    val isSpark: Boolean,
    val color: Color,
    var life: Float = 0f,
    val maxLife: Float = 2.4f
)

/**
 * Subtle expanding impact pulse ring when balls collide hard or splash into the jar.
 */
class ImpactRing(
    val x: Float,
    val y: Float,
    val color: Color,
    var radius: Float = 6f,
    val maxRadius: Float = 32f,
    var life: Float = 0f,
    val maxLife: Float = 0.28f
)

/**
 * Audio/haptic events emitted during a physics step.
 */
interface PhysicsEventListener {
    fun onBallSpawned()
    fun onWallBounce(intensity: Float)
    fun onSlatChipped(rampIndex: Int)
    fun onSlatSmashed(rampIndex: Int, comboStep: Int)
    fun onWinJarReached()
}

/**
 * Immutable HUD state exposed via StateFlow to Compose.
 */
data class GameHudState(
    val levelNumber: Int = 1,
    val totalLevels: Int = LevelCatalog.levels.size,
    val levelName: String = LevelCatalog.levels.first().name,
    val slatsSmashed: Int = 0,
    val totalSlats: Int = 500,
    val activeBridge: Int = 1,
    val totalBridges: Int = 5,
    val bridgeToughness: Float = 1.0f,
    val completedLevels: Set<Int> = emptySet(),
    val ballsInPlay: Int = 0,
    val ballsInJar: Int = 0,
    val autoWaveEnabled: Boolean = false,
    val isMuted: Boolean = false,
    val hasWon: Boolean = false,
    val hasInteracted: Boolean = false
) {
    val hasNextLevel: Boolean get() = levelNumber < totalLevels
}
