package com.example

import com.example.physics.BridgePhysicsEngine
import com.example.physics.LevelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgePhysicsEngineTest {

    @Test
    fun allLevelsHaveStrictlyEscalatingBridgeDifficulty() {
        assertEquals(5, LevelCatalog.levels.size)

        for (level in LevelCatalog.levels) {
            val engine = BridgePhysicsEngine(initialLevel = level)
            assertEquals(level.totalSlats, engine.slats.size)
            assertEquals(0, engine.slatsSmashed)
            assertEquals(1, engine.activeBridgeIndex)
            assertFalse(engine.hasWon)

            for (rampIndex in 1 until level.rampCount) {
                val prevSlat = engine.slats[(rampIndex - 1) * level.slatsPerRamp]
                val currSlat = engine.slats[rampIndex * level.slatsPerRamp]
                assertTrue(
                    "Level ${level.number} Bridge ${rampIndex + 1} health must exceed Bridge $rampIndex",
                    currSlat.maxHealth > prevSlat.maxHealth
                )
                assertTrue(
                    "Level ${level.number} Bridge ${rampIndex + 1} toughness must exceed Bridge $rampIndex",
                    level.bridgeToughness[rampIndex] > level.bridgeToughness[rampIndex - 1]
                )
            }
        }
    }

    @Test
    fun singleBallSmashesFewSlatsAndStallsOnLevel1() {
        val engine = BridgePhysicsEngine(LevelCatalog.getLevel(1))
        assertTrue(engine.spawnBall())

        repeat(240) {
            engine.step(1f / 60f)
        }

        assertTrue(
            "Expected single ball to smash between 1 and 25 slats, got ${engine.slatsSmashed}",
            engine.slatsSmashed in 1..25
        )
        assertFalse(engine.hasWon)
    }

    @Test
    fun allFiveLevelsCanBeClearedIntoTheJar() {
        for (level in LevelCatalog.levels) {
            val engine = BridgePhysicsEngine(initialLevel = level)

            // Simulate steady ball waves up to ~95 simulated seconds for heavy boss levels
            for (frame in 0 until 5700) {
                if (frame % 16 == 0 && engine.slatsSmashed < level.totalSlats) {
                    engine.spawnBall()
                }
                engine.step(1f / 60f)
                if (engine.hasWon) break
            }

            assertEquals(
                "Level ${level.number} (${level.name}) expected ${level.totalSlats} slats smashed, got ${engine.slatsSmashed} (balls=${engine.balls.size}, activeBridge=${engine.activeBridgeIndex})",
                level.totalSlats,
                engine.slatsSmashed
            )
            assertTrue(
                "Level ${level.number} (${level.name}) expected balls in jar > 0, got ${engine.ballsInJar}",
                engine.ballsInJar > 0
            )
            assertTrue("Level ${level.number} (${level.name}) expected win state", engine.hasWon)
            assertTrue("Level ${level.number} expected confetti particles", engine.confetti.isNotEmpty())
        }
    }

    @Test
    fun switchingAndResettingLevelsRestoresCleanState() {
        val engine = BridgePhysicsEngine(LevelCatalog.getLevel(1))
        engine.spawnBall()
        repeat(60) { engine.step(1f / 60f) }

        engine.loadLevel(LevelCatalog.getLevel(3))
        assertEquals(3, engine.currentLevel.number)
        assertEquals(6, engine.rampCount)
        assertEquals(540, engine.totalSlats)
        assertEquals(0, engine.slatsSmashed)
        assertEquals(0, engine.balls.size)
        assertTrue(engine.currentLevel.jarOnLeft)
    }
}
