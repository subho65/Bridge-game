package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.example.physics.Ball
import com.example.physics.BridgePhysicsEngine
import com.example.physics.JarDef
import com.example.ui.theme.BumperWall
import com.example.ui.theme.JarGlassTint
import com.example.ui.theme.JarHighlight
import com.example.ui.theme.JarOutline
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RailBase
import com.example.ui.theme.RailHighlight
import com.example.ui.theme.RailShadow
import kotlin.math.min
import kotlin.math.sin

/**
 * High-DPI 60fps Jetpack Compose Canvas renderer for the "DROP THE BRIDGE!" physics world.
 * Scales logical world coordinates (450 x 650) uniformly into any viewport size.
 */
@Composable
fun BridgeCanvas(
    engine: BridgePhysicsEngine,
    onStepFrame: (Float) -> Unit,
    onTapDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val canvasDescription = stringResource(R.string.cd_game_canvas)
    var frameCounter by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableLongStateOf(0L) }

    // Synchronized 60fps frame loop tied directly to Android Choreographer VSYNC
    LaunchedEffect(engine) {
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val dt = (frameNanos - lastFrameNanos) / 1_000_000_000f
                    onStepFrame(dt)
                }
                lastFrameNanos = frameNanos
                elapsedSec = frameNanos / 1_000_000L
                frameCounter++
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("game_canvas")
            .semantics { contentDescription = canvasDescription }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTapDrop()
                    }
                )
            }
    ) {
        // Read frameCounter inside DrawScope so only Canvas redraws at 60fps
        val tick = frameCounter
        val pulseTime = (elapsedSec % 100_000L) / 1000f

        val scale = min(
            size.width / BridgePhysicsEngine.WORLD_WIDTH,
            size.height / BridgePhysicsEngine.WORLD_HEIGHT
        )
        val offsetX = (size.width - BridgePhysicsEngine.WORLD_WIDTH * scale) * 0.5f
        val offsetY = (size.height - BridgePhysicsEngine.WORLD_HEIGHT * scale) * 0.5f

        withTransform({
            translate(left = offsetX, top = offsetY)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            drawSubtlePlayfieldAura()
            drawSpawnCue(
                pulseTime = pulseTime,
                spawnY = (engine.ramps[0].startY - 34f).coerceAtLeast(18f),
                isEmpty = engine.balls.isEmpty()
            )
            drawJarBackGlass(engine.jar, engine.currentLevel.jarOnLeft)
            drawBumperWalls(engine)
            drawMetallicRamps(engine)
            drawBreakableSlats(engine, tick)
            drawShatteredDebris(engine)
            drawImpactRings(engine)
            drawGlowingBalls(engine)
            drawJarFrontOutline(engine.jar, engine.currentLevel.jarOnLeft)
            drawConfettiParticles(engine)
        }
    }
}

private fun DrawScope.drawSubtlePlayfieldAura() {
    // Very restrained ambient radial depth so matte #08080A stays rich and high-contrast
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF10131C),
                Color(0x0008080A)
            ),
            center = Offset(BridgePhysicsEngine.WORLD_WIDTH * 0.5f, BridgePhysicsEngine.WORLD_HEIGHT * 0.44f),
            radius = BridgePhysicsEngine.WORLD_WIDTH * 0.85f
        ),
        topLeft = Offset.Zero,
        size = Size(BridgePhysicsEngine.WORLD_WIDTH, BridgePhysicsEngine.WORLD_HEIGHT)
    )
}

private fun DrawScope.drawSpawnCue(pulseTime: Float, spawnY: Float, isEmpty: Boolean) {
    val pulse = 0.5f + 0.5f * sin(pulseTime * 4.2f)
    val baseAlpha = if (isEmpty) 0.48f else 0.16f
    val center = Offset(34f, spawnY)

    drawCircle(
        color = PureWhite.copy(alpha = baseAlpha * (0.5f + 0.5f * pulse)),
        radius = 10f + pulse * 4f,
        center = center,
        style = Stroke(width = 1.2f)
    )
    drawCircle(
        color = PureWhite.copy(alpha = baseAlpha * 0.65f),
        radius = 2.4f,
        center = center
    )
}

private fun DrawScope.drawMetallicRamps(engine: BridgePhysicsEngine) {
    for (ramp in engine.ramps) {
        val start = Offset(ramp.startX, ramp.startY)
        val end = Offset(ramp.endX, ramp.endY)

        // Subtle metallic glow underside
        drawLine(
            color = RailShadow.copy(alpha = 0.45f),
            start = start.copy(y = start.y + 2.2f),
            end = end.copy(y = end.y + 2.2f),
            strokeWidth = 6.2f,
            cap = StrokeCap.Round
        )

        // Main pale-blue metallic rail body
        drawLine(
            color = RailBase,
            start = start,
            end = end,
            strokeWidth = 4.4f,
            cap = StrokeCap.Round
        )

        // Specular top sheen line
        drawLine(
            color = RailHighlight.copy(alpha = 0.88f),
            start = start.copy(y = start.y - 1.0f),
            end = end.copy(y = end.y - 1.0f),
            strokeWidth = 1.35f,
            cap = StrokeCap.Round
        )

        // Crisp metallic end-cap rivets
        drawCircle(color = RailHighlight, radius = 2.4f, center = start)
        drawCircle(color = RailHighlight, radius = 2.4f, center = end)
    }
}

private fun DrawScope.drawBumperWalls(engine: BridgePhysicsEngine) {
    for (wall in engine.walls) {
        val top = Offset(wall.x, wall.topY)
        val bottom = Offset(wall.x, wall.bottomY)

        // Subtle outer glow
        drawLine(
            color = RailShadow.copy(alpha = 0.4f),
            start = top,
            end = bottom,
            strokeWidth = 5.6f,
            cap = StrokeCap.Round
        )

        // Pale-blue metallic bumper rail
        drawLine(
            color = BumperWall,
            start = top,
            end = bottom,
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )

        // Inner highlight facing the playfield
        val highlightOffset = wall.normalX * 0.9f
        drawLine(
            color = RailHighlight.copy(alpha = 0.65f),
            start = Offset(wall.x + highlightOffset, wall.topY + 2f),
            end = Offset(wall.x + highlightOffset, wall.bottomY - 2f),
            strokeWidth = 1.0f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawBreakableSlats(engine: BridgePhysicsEngine, tick: Long) {
    val slats = engine.slats
    for (i in 0 until slats.size) {
        val slat = slats[i]
        if (!slat.intact) continue

        val damage = slat.damageFraction
        val ramp = engine.ramps[slat.rampIndex]

        // Chipped slats lean slightly forward in direction of impact + micro-shiver under load
        val leanX = damage * 3.6f * ramp.dirX
        val wobbleX = if (slat.stress > 0.05f) {
            sin((tick * 0.9f + slat.id).toDouble()).toFloat() * slat.stress * 1.4f
        } else {
            0f
        }

        val topOffsetX = leanX + wobbleX
        val base = Offset(slat.baseX, slat.baseY)
        val top = Offset(slat.baseX + topOffsetX, slat.baseY - slat.height)

        // Neon glow aura (brightens when damaged or under heavy ball-train stress)
        drawLine(
            color = slat.color.copy(alpha = 0.22f + slat.stress * 0.24f + damage * 0.30f),
            start = base,
            end = top,
            strokeWidth = slat.width * 2.5f,
            cap = StrokeCap.Round
        )

        // Crisp vertical neon slat blade
        drawLine(
            color = slat.color,
            start = base,
            end = top,
            strokeWidth = slat.width,
            cap = StrokeCap.Round
        )

        // Subtle metallic base reinforcement glint on tougher deeper bridges (Bridges 2..5)
        if (slat.rampIndex >= 1) {
            val bandRatio = 0.16f + slat.rampIndex * 0.055f
            drawLine(
                color = RailHighlight.copy(alpha = 0.18f + slat.rampIndex * 0.07f),
                start = base,
                end = Offset(
                    slat.baseX + topOffsetX * bandRatio,
                    slat.baseY - slat.height * bandRatio
                ),
                strokeWidth = slat.width * 0.72f,
                cap = StrokeCap.Round
            )
        }

        // Bright upper tip highlight (turns white-hot when chipped/cracked)
        val tipAlpha = (0.40f + slat.stress * 0.35f + damage * 0.55f).coerceAtMost(1f)
        val tipStartFraction = if (damage > 0.05f) 0.42f else 0.68f
        drawLine(
            color = PureWhite.copy(alpha = tipAlpha),
            start = Offset(
                slat.baseX + topOffsetX * tipStartFraction,
                slat.baseY - slat.height * tipStartFraction
            ),
            end = top,
            strokeWidth = slat.width * (if (damage > 0.05f) 0.65f else 0.48f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawShatteredDebris(engine: BridgePhysicsEngine) {
    val debrisList = engine.debris
    for (i in 0 until debrisList.size) {
        val d = debrisList[i]
        if (d.alpha <= 0.02f) continue

        rotate(degrees = d.angle * 57.2958f, pivot = Offset(d.x, d.y)) {
            // Luminous shard glow
            drawRoundRect(
                color = d.color.copy(alpha = d.alpha * 0.32f),
                topLeft = Offset(d.x - d.width * 1.1f, d.y - d.height * 0.7f),
                size = Size(d.width * 2.2f, d.height * 1.4f),
                cornerRadius = CornerRadius(1.5f, 1.5f)
            )
            // Crisp shard core
            drawRoundRect(
                color = d.color.copy(alpha = d.alpha),
                topLeft = Offset(d.x - d.width * 0.55f, d.y - d.height * 0.5f),
                size = Size(d.width * 1.1f, d.height),
                cornerRadius = CornerRadius(1f, 1f)
            )
        }
    }
}

private fun DrawScope.drawImpactRings(engine: BridgePhysicsEngine) {
    val rings = engine.impactRings
    for (i in 0 until rings.size) {
        val ring = rings[i]
        val alpha = (1f - ring.life / ring.maxLife).coerceIn(0f, 1f)
        drawCircle(
            color = ring.color.copy(alpha = alpha * 0.55f),
            radius = ring.radius,
            center = Offset(ring.x, ring.y),
            style = Stroke(width = 1.6f * alpha + 0.6f)
        )
    }
}

private fun DrawScope.drawGlowingBalls(engine: BridgePhysicsEngine) {
    val balls = engine.balls
    for (i in 0 until balls.size) {
        val ball = balls[i]
        val center = Offset(ball.x, ball.y)

        // Subtle luminous motion trail
        if (!ball.inJar) {
            val len = Ball.TRAIL_LENGTH
            for (k in 1 until len) {
                val idx = (ball.trailHead - k + len) % len
                val tx = ball.trailX[idx]
                val ty = ball.trailY[idx]
                val fade = (1f - k.toFloat() / len)
                drawCircle(
                    color = ball.color.copy(alpha = fade * 0.16f),
                    radius = ball.radius * (0.45f + 0.4f * fade),
                    center = Offset(tx, ty)
                )
            }
        }

        // Wide radial neon bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ball.color.copy(alpha = 0.55f),
                    ball.color.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = center,
                radius = ball.radius * 2.45f
            ),
            radius = ball.radius * 2.45f,
            center = center
        )

        // Vibrant marble core with radial depth
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    PureWhite.copy(alpha = 0.92f),
                    ball.color,
                    ball.color.copy(alpha = 0.85f)
                ),
                center = Offset(ball.x - ball.radius * 0.28f, ball.y - ball.radius * 0.28f),
                radius = ball.radius * 1.18f
            ),
            radius = ball.radius,
            center = center
        )

        // Crisp rim highlight
        drawCircle(
            color = PureWhite.copy(alpha = 0.55f),
            radius = ball.radius - 0.6f,
            center = center,
            style = Stroke(width = 0.9f)
        )
    }
}

private fun DrawScope.drawJarBackGlass(jar: JarDef, jarOnLeft: Boolean) {
    val corner = 16f
    val leftFlare = if (jarOnLeft) jar.lipFlare * 0.35f else jar.lipFlare
    val rightFlare = if (jarOnLeft) jar.lipFlare else jar.lipFlare * 0.35f

    val glassPath = Path().apply {
        moveTo(jar.left - leftFlare, jar.top - jar.lipHeight)
        lineTo(jar.left, jar.top)
        lineTo(jar.left, jar.bottom - corner)
        quadraticTo(jar.left, jar.bottom, jar.left + corner, jar.bottom)
        lineTo(jar.right - corner, jar.bottom)
        quadraticTo(jar.right, jar.bottom, jar.right, jar.bottom - corner)
        lineTo(jar.right, jar.top)
        lineTo(jar.right + rightFlare, jar.top - jar.lipHeight)
        close()
    }

    drawPath(
        path = glassPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                JarGlassTint.copy(alpha = 0.08f),
                JarGlassTint.copy(alpha = 0.18f)
            ),
            startY = jar.top,
            endY = jar.bottom
        )
    )
}

private fun DrawScope.drawJarFrontOutline(jar: JarDef, jarOnLeft: Boolean) {
    val corner = 16f
    val leftFlare = if (jarOnLeft) jar.lipFlare * 0.35f else jar.lipFlare
    val rightFlare = if (jarOnLeft) jar.lipFlare else jar.lipFlare * 0.35f

    // Open-top sleek glass jar silhouette (no top lid!)
    val outlinePath = Path().apply {
        moveTo(jar.left - leftFlare, jar.top - jar.lipHeight)
        lineTo(jar.left, jar.top)
        lineTo(jar.left, jar.bottom - corner)
        quadraticTo(jar.left, jar.bottom, jar.left + corner, jar.bottom)
        lineTo(jar.right - corner, jar.bottom)
        quadraticTo(jar.right, jar.bottom, jar.right, jar.bottom - corner)
        lineTo(jar.right, jar.top)
        lineTo(jar.right + rightFlare, jar.top - jar.lipHeight)
    }

    // Soft glass glow halo
    drawPath(
        path = outlinePath,
        color = JarOutline.copy(alpha = 0.22f),
        style = Stroke(width = 6.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Crisp sleek white jar outline
    drawPath(
        path = outlinePath,
        color = JarOutline,
        style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Subtle glass vertical reflection streak on left wall
    drawLine(
        color = JarHighlight,
        start = Offset(jar.left + 9f, jar.top + 14f),
        end = Offset(jar.left + 9f, jar.bottom - 22f),
        strokeWidth = 2.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = JarHighlight.copy(alpha = 0.24f),
        start = Offset(jar.right - 9f, jar.top + 22f),
        end = Offset(jar.right - 9f, jar.bottom - 26f),
        strokeWidth = 1.4f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawConfettiParticles(engine: BridgePhysicsEngine) {
    val list = engine.confetti
    for (i in 0 until list.size) {
        val c = list[i]
        val alpha = (1f - (c.life / c.maxLife) * (c.life / c.maxLife)).coerceIn(0f, 1f)
        if (alpha <= 0.02f) continue

        if (c.isSpark) {
            // Glowing spark streak
            drawCircle(
                color = c.color.copy(alpha = alpha * 0.4f),
                radius = c.size * 1.9f,
                center = Offset(c.x, c.y)
            )
            drawCircle(
                color = PureWhite.copy(alpha = alpha),
                radius = c.size * 0.65f,
                center = Offset(c.x, c.y)
            )
        } else {
            // Tumbling confetti ribbon
            val tumbleScale = (0.35f + 0.65f * kotlin.math.abs(sin(c.angle.toDouble()).toFloat()))
            rotate(degrees = c.angle * 57.2958f, pivot = Offset(c.x, c.y)) {
                drawRoundRect(
                    color = c.color.copy(alpha = alpha),
                    topLeft = Offset(c.x - c.size * 0.6f, c.y - c.size * 0.35f * tumbleScale),
                    size = Size(c.size * 1.2f, c.size * 0.7f * tumbleScale),
                    cornerRadius = CornerRadius(1.2f, 1.2f)
                )
            }
        }
    }
}
