package com.example.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.physics.LevelCatalog
import com.example.ui.theme.BallCyan
import com.example.ui.theme.DimGrey
import com.example.ui.theme.MatteObsidian
import com.example.ui.theme.MutedGrey
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Ramp1Start
import com.example.ui.theme.SubtleBorder

/**
 * Main screen for "DROP THE BRIDGE!" with a centered 9:16 mobile-friendly playfield,
 * level selector chip, bold header, interactive 60fps canvas, win banner with next-level flow,
 * monospace counter, and unobtrusive controls.
 */
@Composable
fun DropTheBridgeScreen(
    viewModel: GameViewModel = viewModel()
) {
    val hudState by viewModel.hudState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    var showLevelSheet by remember { mutableStateOf(false) }

    val currentLevelConfig = remember(hudState.levelNumber) {
        LevelCatalog.getLevel(hudState.levelNumber)
    }
    val levelGradientColors = remember(currentLevelConfig) {
        currentLevelConfig.rampGradients.map { it.first } + currentLevelConfig.rampGradients.last().second
    }
    val activeBridgeAccent = remember(currentLevelConfig, hudState.activeBridge) {
        val idx = (hudState.activeBridge - 1).coerceIn(0, currentLevelConfig.rampGradients.lastIndex)
        currentLevelConfig.rampGradients[idx].first
    }

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Throwable) {
            // Focus request may be skipped on some configurations
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MatteObsidian)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    (keyEvent.key == Key.Spacebar || keyEvent.key == Key.Enter)
                ) {
                    viewModel.dropBall()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            val targetAspect = 9f / 16f
            val viewportWidth = if (maxWidth / maxHeight > targetAspect) {
                (maxHeight * targetAspect).coerceAtMost(540.dp)
            } else {
                maxWidth
            }

            Column(
                modifier = Modifier
                    .width(viewportWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header: Level chip | "DROP THE BRIDGE!" | Mute toggle
                GameHeaderBar(
                    levelNumber = hudState.levelNumber,
                    levelAccent = currentLevelConfig.rampGradients.first().first,
                    isMuted = hudState.isMuted,
                    onOpenLevels = { showLevelSheet = true },
                    onToggleMute = viewModel::toggleMute
                )

                // Center Playfield Canvas + Win Overlay + Subtle First-Tap Hint
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    BridgeCanvas(
                        engine = viewModel.engine,
                        onStepFrame = viewModel::stepFrame,
                        onTapDrop = viewModel::dropBall,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Subtle first-launch prompt that fades away immediately on first drop
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !hudState.hasInteracted && hudState.ballsInPlay == 0,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 18.dp, bottom = 26.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.tap_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = DimGrey.copy(alpha = 0.85f),
                            letterSpacing = 1.4.sp
                        )
                    }

                    // Celebratory center banner with Next Level CTA when jar is reached
                    androidx.compose.animation.AnimatedVisibility(
                        visible = hudState.hasWon,
                        enter = scaleIn(
                            initialScale = 0.72f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) + fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        WinJarBanner(
                            levelNumber = hudState.levelNumber,
                            totalSlats = hudState.totalSlats,
                            hasNextLevel = hudState.hasNextLevel,
                            accentColors = levelGradientColors,
                            onAdvance = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.nextLevel()
                            }
                        )
                    }
                }

                // Bottom HUD: Live level/bridge toughness + monospace counter + controls
                BottomHudSection(
                    levelNumber = hudState.levelNumber,
                    levelName = hudState.levelName,
                    slatsSmashed = hudState.slatsSmashed,
                    totalSlats = hudState.totalSlats,
                    activeBridge = hudState.activeBridge,
                    totalBridges = hudState.totalBridges,
                    bridgeToughness = hudState.bridgeToughness,
                    bridgeAccent = activeBridgeAccent,
                    progressGradient = levelGradientColors,
                    autoWaveEnabled = hudState.autoWaveEnabled,
                    onDropBall = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.dropBall()
                    },
                    onToggleAutoWave = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.toggleAutoWave()
                    },
                    onReset = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.resetGame()
                    }
                )
            }
        }
    }

    if (showLevelSheet) {
        LevelSelectSheet(
            currentLevelNumber = hudState.levelNumber,
            completedLevels = hudState.completedLevels,
            onSelectLevel = { levelNum ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.selectLevel(levelNum)
            },
            onDismiss = { showLevelSheet = false }
        )
    }
}

@Composable
private fun GameHeaderBar(
    levelNumber: Int,
    levelAccent: Color,
    isMuted: Boolean,
    onOpenLevels: () -> Unit,
    onToggleMute: () -> Unit
) {
    val levelSelectorCd = stringResource(R.string.cd_level_selector)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        // Left compact Level Selector pill (>= 48dp accessible touch height)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenLevels)
                .semantics { contentDescription = levelSelectorCd }
                .testTag("level_selector_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, SubtleBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(levelAccent)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.level_chip_format, levelNumber),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = PureWhite
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MutedGrey,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Center Bold Title
        Text(
            text = stringResource(R.string.game_title),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 20.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    color = PureWhite.copy(alpha = 0.25f),
                    offset = Offset.Zero,
                    blurRadius = 14f
                )
            ),
            color = PureWhite,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .padding(horizontal = 66.dp)
                .testTag("game_title_text")
        )

        // Right Sound Mute Toggle
        IconButton(
            onClick = onToggleMute,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .minimumInteractiveComponentSize()
                .testTag("mute_toggle_button")
        ) {
            Icon(
                imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                contentDescription = stringResource(
                    if (isMuted) R.string.cd_sound_off else R.string.cd_sound_on
                ),
                tint = if (isMuted) DimGrey else MutedGrey,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun WinJarBanner(
    levelNumber: Int,
    totalSlats: Int,
    hasNextLevel: Boolean,
    accentColors: List<Color>,
    onAdvance: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MatteObsidian.copy(alpha = 0.84f))
            .border(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(accentColors),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(horizontal = 28.dp, vertical = 20.dp)
            .testTag("win_banner")
    ) {
        Text(
            text = stringResource(R.string.win_banner_title),
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    color = BallCyan.copy(alpha = 0.65f),
                    offset = Offset.Zero,
                    blurRadius = 24f
                )
            ),
            color = PureWhite,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.win_level_cleared_format, levelNumber, totalSlats),
            style = MaterialTheme.typography.labelSmall,
            color = MutedGrey,
            letterSpacing = 1.4.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onAdvance,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PureWhite,
                contentColor = MatteObsidian
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("next_level_button")
        ) {
            Text(
                text = stringResource(
                    if (hasNextLevel) R.string.action_next_level else R.string.action_play_again
                ),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = if (hasNextLevel) {
                    Icons.AutoMirrored.Rounded.ArrowForward
                } else {
                    Icons.Rounded.Refresh
                },
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun BottomHudSection(
    levelNumber: Int,
    levelName: String,
    slatsSmashed: Int,
    totalSlats: Int,
    activeBridge: Int,
    totalBridges: Int,
    bridgeToughness: Float,
    bridgeAccent: Color,
    progressGradient: List<Color>,
    autoWaveEnabled: Boolean,
    onDropBall: () -> Unit,
    onToggleAutoWave: () -> Unit,
    onReset: () -> Unit
) {
    val progress = (slatsSmashed.toFloat() / totalSlats.coerceAtLeast(1)).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Live level + bridge toughness progression indicator
        Text(
            text = stringResource(
                R.string.bridge_status_format,
                levelNumber,
                levelName,
                activeBridge,
                totalBridges,
                bridgeToughness
            ),
            style = MaterialTheme.typography.labelSmall,
            color = bridgeAccent.copy(alpha = 0.88f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.testTag("bridge_toughness_text")
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Subtle grey monospace counter reading "SLATS SMASHED: 0 / 500"
        Text(
            text = stringResource(R.string.slats_counter_format, slatsSmashed, totalSlats),
            style = MaterialTheme.typography.bodyMedium,
            color = MutedGrey,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("slats_counter_text")
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Hairline neon progress bar matching current level's bridge palette
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(ObsidianSurfaceVariant)
        ) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(progressGradient))
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Unobtrusive bottom action buttons with >= 48dp touch height
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDropBall,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SubtleBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = ObsidianSurface,
                    contentColor = PureWhite
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("drop_ball_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_drop_ball),
                    tint = Ramp1Start,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.action_drop_ball),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onToggleAutoWave,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (autoWaveEnabled) BallCyan else SubtleBorder
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (autoWaveEnabled) BallCyan.copy(alpha = 0.14f) else ObsidianSurface,
                    contentColor = if (autoWaveEnabled) BallCyan else MutedGrey
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1.15f)
                    .minimumInteractiveComponentSize()
                    .testTag("auto_wave_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = stringResource(R.string.cd_auto_wave),
                    tint = if (autoWaveEnabled) BallCyan else MutedGrey,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(
                        if (autoWaveEnabled) R.string.action_auto_wave_on else R.string.action_auto_wave
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onReset,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SubtleBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = ObsidianSurface,
                    contentColor = MutedGrey
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(0.85f)
                    .minimumInteractiveComponentSize()
                    .testTag("reset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.cd_reset),
                    tint = MutedGrey,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.action_reset),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}
