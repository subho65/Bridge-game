package com.example.physics

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.Ramp1End
import com.example.ui.theme.Ramp1Start
import com.example.ui.theme.Ramp2End
import com.example.ui.theme.Ramp2Start
import com.example.ui.theme.Ramp3End
import com.example.ui.theme.Ramp3Start
import com.example.ui.theme.Ramp4End
import com.example.ui.theme.Ramp4Start
import com.example.ui.theme.Ramp5End
import com.example.ui.theme.Ramp5Start

/**
 * Complete handcrafted level specification controlling ramp layout, jar placement,
 * neon bridge palettes, slat counts, and bridge-by-bridge escalating difficulty.
 */
data class LevelConfig(
    val number: Int,
    val name: String,
    val subtitle: String,
    val ramps: List<RampDef>,
    val walls: List<WallDef>,
    val jar: JarDef,
    val jarOnLeft: Boolean,
    val slatsPerRamp: Int,
    val rampGradients: List<Pair<Color, Color>>,
    val bridgeToughness: FloatArray,
    val bridgeSlatHealth: FloatArray,
    val bridgeBreakSpeed: FloatArray,
    val bridgeSlatDrag: FloatArray,
    val bridgeSlatHeight: FloatArray,
    val bridgeSlatWidth: FloatArray,
    val gravity: Float = 780f,
    val maxBalls: Int = 95,
    val ballRadius: Float = 8.0f
) {
    val rampCount: Int get() = ramps.size
    val totalSlats: Int get() = rampCount * slatsPerRamp
    val maxToughness: Float get() = bridgeToughness.lastOrNull() ?: 1.0f
}

object LevelCatalog {

    val levels: List<LevelConfig> by lazy {
        listOf(
            buildLevel1NeonCascade(),
            buildLevel2SolarForge(),
            buildLevel3CyberLabyrinth(),
            buildLevel4TitanArmor(),
            buildLevel5PrismOverdrive()
        )
    }

    fun getLevel(levelNumber: Int): LevelConfig =
        levels[(levelNumber - 1).coerceIn(0, levels.lastIndex)]

    private fun fiveRampLayout(
        slopeDrop: Float,
        jarBottom: Float = 638f
    ): Triple<List<RampDef>, List<WallDef>, JarDef> {
        val y0 = 60f
        val step = 104f
        val ramps = listOf(
            RampDef(0, 22f, y0, 386f, y0 + slopeDrop, slopeRight = true),
            RampDef(1, 428f, y0 + step, 64f, y0 + step + slopeDrop, slopeRight = false),
            RampDef(2, 22f, y0 + step * 2f, 386f, y0 + step * 2f + slopeDrop, slopeRight = true),
            RampDef(3, 428f, y0 + step * 3f, 64f, y0 + step * 3f + slopeDrop, slopeRight = false),
            RampDef(4, 22f, y0 + step * 4f, 354f, y0 + step * 4f + slopeDrop * 0.9f, slopeRight = true)
        )
        val walls = listOf(
            WallDef(x = 18f, topY = 10f, bottomY = y0 + 16f, normalX = 1f),
            WallDef(x = 432f, topY = y0 - 8f, bottomY = y0 + step + 28f, normalX = -1f),
            WallDef(x = 18f, topY = y0 + step - 8f, bottomY = y0 + step * 2f + 28f, normalX = 1f),
            WallDef(x = 432f, topY = y0 + step * 2f - 8f, bottomY = y0 + step * 3f + 28f, normalX = -1f),
            WallDef(x = 18f, topY = y0 + step * 3f - 8f, bottomY = y0 + step * 4f + 28f, normalX = 1f),
            WallDef(x = 432f, topY = y0 + step * 4f - 10f, bottomY = 542f, normalX = -1f)
        )
        val jar = JarDef(
            left = 294f,
            right = 432f,
            top = 538f,
            bottom = jarBottom,
            lipFlare = 8f,
            lipHeight = 9f
        )
        return Triple(ramps, walls, jar)
    }

    private fun sixRampLayout(): Triple<List<RampDef>, List<WallDef>, JarDef> {
        val y0 = 50f
        val step = 86f
        val drop = 34f
        val ramps = listOf(
            RampDef(0, 22f, y0, 386f, y0 + drop, slopeRight = true),
            RampDef(1, 428f, y0 + step, 64f, y0 + step + drop, slopeRight = false),
            RampDef(2, 22f, y0 + step * 2f, 386f, y0 + step * 2f + drop, slopeRight = true),
            RampDef(3, 428f, y0 + step * 3f, 64f, y0 + step * 3f + drop, slopeRight = false),
            RampDef(4, 22f, y0 + step * 4f, 386f, y0 + step * 4f + drop, slopeRight = true),
            RampDef(5, 428f, y0 + step * 5f, 96f, y0 + step * 5f + drop, slopeRight = false)
        )
        val walls = listOf(
            WallDef(x = 18f, topY = 8f, bottomY = y0 + 16f, normalX = 1f),
            WallDef(x = 432f, topY = y0 - 8f, bottomY = y0 + step + 22f, normalX = -1f),
            WallDef(x = 18f, topY = y0 + step - 8f, bottomY = y0 + step * 2f + 22f, normalX = 1f),
            WallDef(x = 432f, topY = y0 + step * 2f - 8f, bottomY = y0 + step * 3f + 22f, normalX = -1f),
            WallDef(x = 18f, topY = y0 + step * 3f - 8f, bottomY = y0 + step * 4f + 22f, normalX = 1f),
            WallDef(x = 432f, topY = y0 + step * 4f - 8f, bottomY = y0 + step * 5f + 22f, normalX = -1f),
            // Left guide wall seamlessly feeding balls into the bottom-left jar
            WallDef(x = 18f, topY = y0 + step * 5f - 8f, bottomY = 548f, normalX = 1f)
        )
        val jar = JarDef(
            left = 18f,
            right = 160f,
            top = 544f,
            bottom = 640f,
            lipFlare = 8f,
            lipHeight = 9f
        )
        return Triple(ramps, walls, jar)
    }

    private fun buildLevel1NeonCascade(): LevelConfig {
        val (ramps, walls, jar) = fiveRampLayout(slopeDrop = 42f)
        return LevelConfig(
            number = 1,
            name = "NEON CASCADE",
            subtitle = "Classic 5-bridge run",
            ramps = ramps,
            walls = walls,
            jar = jar,
            jarOnLeft = false,
            slatsPerRamp = 100,
            rampGradients = listOf(
                Ramp1Start to Ramp1End,
                Ramp2Start to Ramp2End,
                Ramp3Start to Ramp3End,
                Ramp4Start to Ramp4End,
                Ramp5Start to Ramp5End
            ),
            bridgeToughness = floatArrayOf(1.0f, 1.5f, 2.1f, 2.8f, 3.6f),
            bridgeSlatHealth = floatArrayOf(1.0f, 1.45f, 2.0f, 2.65f, 3.4f),
            bridgeBreakSpeed = floatArrayOf(50f, 64f, 80f, 96f, 114f),
            bridgeSlatDrag = floatArrayOf(10.0f, 14.5f, 19.5f, 25.0f, 31.0f),
            bridgeSlatHeight = floatArrayOf(19.0f, 20.2f, 21.5f, 22.8f, 24.2f),
            bridgeSlatWidth = floatArrayOf(1.85f, 2.05f, 2.25f, 2.45f, 2.65f),
            gravity = 780f,
            maxBalls = 90,
            ballRadius = 8.0f
        )
    }

    private fun buildLevel2SolarForge(): LevelConfig {
        val (ramps, walls, jar) = fiveRampLayout(slopeDrop = 47f)
        return LevelConfig(
            number = 2,
            name = "SOLAR FORGE",
            subtitle = "Steeper drops, hotter armor",
            ramps = ramps,
            walls = walls,
            jar = jar,
            jarOnLeft = false,
            slatsPerRamp = 100,
            rampGradients = listOf(
                Color(0xFFFFEE58) to Color(0xFFFFB300), // Gold
                Color(0xFFFF9100) to Color(0xFFFF5722), // Molten Amber
                Color(0xFFFF1744) to Color(0xFFF50057), // Crimson
                Color(0xFFE040FB) to Color(0xFFD500F9), // Plasma Rose
                Color(0xFF7C4DFF) to Color(0xFFFF4081)  // Ultraviolet Ember
            ),
            bridgeToughness = floatArrayOf(1.2f, 1.8f, 2.5f, 3.4f, 4.4f),
            bridgeSlatHealth = floatArrayOf(1.2f, 1.75f, 2.35f, 3.1f, 3.9f),
            bridgeBreakSpeed = floatArrayOf(56f, 72f, 88f, 106f, 124f),
            bridgeSlatDrag = floatArrayOf(11.5f, 16.5f, 22.0f, 27.5f, 33.5f),
            bridgeSlatHeight = floatArrayOf(19.5f, 20.8f, 22.0f, 23.4f, 24.8f),
            bridgeSlatWidth = floatArrayOf(1.95f, 2.15f, 2.35f, 2.55f, 2.75f),
            gravity = 820f,
            maxBalls = 96,
            ballRadius = 7.9f
        )
    }

    private fun buildLevel3CyberLabyrinth(): LevelConfig {
        val (ramps, walls, jar) = sixRampLayout()
        return LevelConfig(
            number = 3,
            name = "CYBER LABYRINTH",
            subtitle = "6 tight bridges, left jar",
            ramps = ramps,
            walls = walls,
            jar = jar,
            jarOnLeft = true,
            slatsPerRamp = 90,
            rampGradients = listOf(
                Color(0xFF64FFDA) to Color(0xFF00E5FF), // Ice Mint
                Color(0xFF00B0FF) to Color(0xFF2979FF), // Glacier Blue
                Color(0xFF3D5AFE) to Color(0xFF651FFF), // Cobalt Pulse
                Color(0xFFAA00FF) to Color(0xFFE040FB), // Hyper Orchid
                Color(0xFFFF2E93) to Color(0xFFFF1744), // Laser Pink
                Color(0xFFFF4081) to Color(0xFFFFD740)  // Core Gold
            ),
            bridgeToughness = floatArrayOf(1.1f, 1.6f, 2.2f, 2.9f, 3.7f, 4.6f),
            bridgeSlatHealth = floatArrayOf(1.1f, 1.55f, 2.05f, 2.65f, 3.3f, 4.0f),
            bridgeBreakSpeed = floatArrayOf(52f, 66f, 80f, 94f, 108f, 124f),
            bridgeSlatDrag = floatArrayOf(10.5f, 14.5f, 18.5f, 23.0f, 28.0f, 33.0f),
            bridgeSlatHeight = floatArrayOf(15.5f, 16.4f, 17.3f, 18.2f, 19.1f, 20.0f),
            bridgeSlatWidth = floatArrayOf(1.9f, 2.05f, 2.2f, 2.35f, 2.5f, 2.68f),
            gravity = 800f,
            maxBalls = 104,
            ballRadius = 7.4f
        )
    }

    private fun buildLevel4TitanArmor(): LevelConfig {
        val (ramps, walls, jar) = fiveRampLayout(slopeDrop = 38f)
        return LevelConfig(
            number = 4,
            name = "TITAN ARMOR",
            subtitle = "Heavy fortified barriers",
            ramps = ramps,
            walls = walls,
            jar = jar,
            jarOnLeft = false,
            slatsPerRamp = 100,
            rampGradients = listOf(
                Color(0xFFAEEA00) to Color(0xFF00E676), // Acid Chartreuse
                Color(0xFF00BFA5) to Color(0xFF00B8D4), // Jade Steel
                Color(0xFF0091EA) to Color(0xFF304FFE), // Deep Sapphire
                Color(0xFF6200EA) to Color(0xFFC51162), // Royal Obsidian
                Color(0xFFFFAB00) to Color(0xFFFF3D00)  // Molten Titan Gold
            ),
            bridgeToughness = floatArrayOf(1.5f, 2.2f, 3.1f, 4.1f, 5.2f),
            bridgeSlatHealth = floatArrayOf(1.45f, 2.1f, 2.85f, 3.65f, 4.55f),
            bridgeBreakSpeed = floatArrayOf(60f, 76f, 92f, 110f, 128f),
            bridgeSlatDrag = floatArrayOf(13.0f, 18.5f, 24.5f, 30.5f, 36.5f),
            bridgeSlatHeight = floatArrayOf(20.5f, 21.8f, 23.0f, 24.2f, 25.5f),
            bridgeSlatWidth = floatArrayOf(2.1f, 2.3f, 2.5f, 2.7f, 2.9f),
            gravity = 840f,
            maxBalls = 112,
            ballRadius = 7.7f
        )
    }

    private fun buildLevel5PrismOverdrive(): LevelConfig {
        val (ramps, walls, jar) = sixRampLayout()
        return LevelConfig(
            number = 5,
            name = "PRISM OVERDRIVE",
            subtitle = "600 slats · Ultimate gauntlet",
            ramps = ramps,
            walls = walls,
            jar = jar,
            jarOnLeft = true,
            slatsPerRamp = 100,
            rampGradients = listOf(
                Color(0xFFD4FF00) to Color(0xFF00E676),
                Color(0xFF00E676) to Color(0xFF00E5FF),
                Color(0xFF00E5FF) to Color(0xFF2979FF),
                Color(0xFF2979FF) to Color(0xFFAA00FF),
                Color(0xFFAA00FF) to Color(0xFFFF2E93),
                Color(0xFFFF2E93) to Color(0xFFFFD54F)
            ),
            bridgeToughness = floatArrayOf(1.4f, 2.1f, 2.9f, 3.8f, 4.9f, 6.0f),
            bridgeSlatHealth = floatArrayOf(1.35f, 1.95f, 2.65f, 3.4f, 4.2f, 5.1f),
            bridgeBreakSpeed = floatArrayOf(58f, 74f, 90f, 106f, 122f, 138f),
            bridgeSlatDrag = floatArrayOf(12.0f, 16.5f, 21.5f, 26.5f, 32.0f, 37.5f),
            bridgeSlatHeight = floatArrayOf(16.0f, 17.0f, 18.0f, 19.0f, 20.0f, 21.0f),
            bridgeSlatWidth = floatArrayOf(1.9f, 2.08f, 2.25f, 2.42f, 2.6f, 2.78f),
            gravity = 860f,
            maxBalls = 124,
            ballRadius = 7.2f
        )
    }
}
