package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ProceduralAudioEngine
import com.example.physics.BridgePhysicsEngine
import com.example.physics.GameHudState
import com.example.physics.LevelCatalog
import com.example.physics.PhysicsEventListener
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Coordinates the 60fps 2D physics simulation, multi-level switching, procedural ASMR audio,
 * Auto Wave bursts, and immutable HUD state for "DROP THE BRIDGE!".
 */
class GameViewModel : ViewModel() {

    private val audioEngine = ProceduralAudioEngine()

    private val physicsListener = object : PhysicsEventListener {
        override fun onBallSpawned() {
            audioEngine.playSpawnPop()
        }

        override fun onWallBounce(intensity: Float) {
            audioEngine.playWallBounce(intensity)
        }

        override fun onSlatChipped(rampIndex: Int) {
            audioEngine.playSlatChip(rampIndex)
        }

        override fun onSlatSmashed(rampIndex: Int, comboStep: Int) {
            audioEngine.playSlatSmash(rampIndex, comboStep)
        }

        override fun onWinJarReached() {
            audioEngine.playWinChime()
            stopAutoWave()
            val cleared = engine.currentLevel.number
            _hudState.update { it.copy(completedLevels = it.completedLevels + cleared) }
        }
    }

    val engine: BridgePhysicsEngine = BridgePhysicsEngine(
        initialLevel = LevelCatalog.getLevel(1),
        listener = physicsListener
    )

    private val _hudState = MutableStateFlow(buildInitialHudState())
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    private var autoWaveJob: Job? = null

    private fun buildInitialHudState(): GameHudState {
        val level = engine.currentLevel
        return GameHudState(
            levelNumber = level.number,
            totalLevels = LevelCatalog.levels.size,
            levelName = level.name,
            slatsSmashed = 0,
            totalSlats = level.totalSlats,
            activeBridge = 1,
            totalBridges = level.rampCount,
            bridgeToughness = level.bridgeToughness[0]
        )
    }

    fun dropBall() {
        audioEngine.unlock()
        engine.spawnBall()
        syncHudState(interacted = true)
    }

    fun selectLevel(levelNumber: Int) {
        stopAutoWave()
        val level = LevelCatalog.getLevel(levelNumber)
        engine.loadLevel(level)
        _hudState.update {
            it.copy(
                levelNumber = level.number,
                levelName = level.name,
                slatsSmashed = 0,
                totalSlats = level.totalSlats,
                activeBridge = 1,
                totalBridges = level.rampCount,
                bridgeToughness = level.bridgeToughness[0],
                ballsInPlay = 0,
                ballsInJar = 0,
                hasWon = false,
                autoWaveEnabled = false
            )
        }
    }

    fun nextLevel() {
        val next = if (engine.currentLevel.number < LevelCatalog.levels.size) {
            engine.currentLevel.number + 1
        } else {
            1
        }
        selectLevel(next)
    }

    fun toggleAutoWave() {
        audioEngine.unlock()
        if (_hudState.value.autoWaveEnabled) {
            stopAutoWave()
        } else {
            startAutoWave()
        }
    }

    private fun startAutoWave() {
        if (engine.hasWon) {
            resetGame()
        }
        autoWaveJob?.cancel()
        _hudState.update { it.copy(autoWaveEnabled = true, hasInteracted = true) }

        autoWaveJob = viewModelScope.launch {
            while (isActive) {
                if (engine.hasWon || engine.slatsSmashed >= engine.totalSlats) {
                    if (engine.hasWon) {
                        stopAutoWave()
                        break
                    }
                    delay(350L)
                    continue
                }

                // Drop a crisp wave burst of 4 matching neon balls
                repeat(4) {
                    if (!isActive || engine.hasWon || engine.slatsSmashed >= engine.totalSlats) {
                        return@repeat
                    }
                    engine.spawnBall()
                    syncHudState(interacted = true)
                    delay(200L)
                }

                engine.advanceWaveColor()
                delay(660L)
            }
        }
    }

    private fun stopAutoWave() {
        autoWaveJob?.cancel()
        autoWaveJob = null
        _hudState.update { it.copy(autoWaveEnabled = false) }
    }

    fun toggleMute() {
        val nextMuted = !_hudState.value.isMuted
        audioEngine.setMuted(nextMuted)
        _hudState.update { it.copy(isMuted = nextMuted) }
    }

    fun resetGame() {
        stopAutoWave()
        engine.reset()
        val level = engine.currentLevel
        _hudState.update {
            it.copy(
                slatsSmashed = 0,
                totalSlats = level.totalSlats,
                activeBridge = 1,
                totalBridges = level.rampCount,
                bridgeToughness = level.bridgeToughness[0],
                ballsInPlay = 0,
                ballsInJar = 0,
                hasWon = false,
                autoWaveEnabled = false
            )
        }
    }

    fun stepFrame(deltaSeconds: Float) {
        engine.step(deltaSeconds)
        syncHudState(interacted = false)
    }

    private fun syncHudState(interacted: Boolean) {
        val current = _hudState.value
        val smashed = engine.slatsSmashed
        val bridge = engine.activeBridgeIndex
        val toughness = engine.activeBridgeToughness
        val balls = engine.balls.size
        val inJar = engine.ballsInJar
        val won = engine.hasWon
        val hasInteracted = current.hasInteracted || interacted

        if (
            current.slatsSmashed != smashed ||
            current.activeBridge != bridge ||
            current.bridgeToughness != toughness ||
            current.ballsInPlay != balls ||
            current.ballsInJar != inJar ||
            current.hasWon != won ||
            current.hasInteracted != hasInteracted
        ) {
            _hudState.value = current.copy(
                slatsSmashed = smashed,
                activeBridge = bridge,
                bridgeToughness = toughness,
                ballsInPlay = balls,
                ballsInJar = inJar,
                hasWon = won,
                hasInteracted = hasInteracted
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoWaveJob?.cancel()
        audioEngine.release()
    }
}
