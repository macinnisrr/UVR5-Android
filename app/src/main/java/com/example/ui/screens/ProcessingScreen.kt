package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.JobState
import com.example.audio.SeparationModel
import com.example.audio.StemRole
import com.example.audio.formatDurationWithTenths
import com.example.audio.formatFileSize
import com.example.ui.StudioUiState
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.HardwareBadge
import com.example.ui.components.LiveSpectrumCanvas
import com.example.ui.components.ModelProfileCard
import com.example.ui.components.SpecReadoutPill
import com.example.ui.components.StagePipelineStepper
import com.example.ui.components.StaticWaveformView
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioOutlineVariant
import com.example.ui.theme.StudioTextMuted

@Composable
fun ProcessingScreen(
    uiState: StudioUiState,
    allModels: List<SeparationModel>,
    favoriteModelIds: Set<String>,
    onBack: () -> Unit,
    onSelectModel: (SeparationModel) -> Unit,
    onOpenModelCatalog: () -> Unit,
    onPickAudio: () -> Unit,
    onSynthesizeTestMix: () -> Unit,
    onStartSeparation: () -> Unit,
    onCancelSeparation: () -> Unit,
    onOpenMixer: () -> Unit,
    onExportStem: (path: String, title: String, role: String) -> Unit,
    onShareStem: (path: String, title: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = uiState.progress
    val isRunning = progress.state == JobState.RUNNING
    val isCompleted = progress.state == JobState.COMPLETED
    val isFailed = progress.state == JobState.FAILED
    val isCancelled = progress.state == JobState.CANCELLED
    val displayModel = if (isRunning) progress.activeModel else uiState.params.model

    var showModelPicker by rememberSaveable { mutableStateOf(progress.state == JobState.IDLE) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("processing_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to studio",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Separation Console",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = when (progress.state) {
                                JobState.RUNNING -> "Live on-device STFT processing"
                                JobState.COMPLETED -> "All stems rendered & verified"
                                JobState.FAILED -> "Pipeline halted with error"
                                JobState.CANCELLED -> "Job cancelled cleanly"
                                JobState.IDLE -> "Choose an AI model & launch separation"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTextMuted
                        )
                    }
                    HardwareBadge(
                        label = when (progress.state) {
                            JobState.RUNNING -> "ACTIVE"
                            JobState.COMPLETED -> "DONE"
                            JobState.FAILED -> "ERROR"
                            JobState.CANCELLED -> "STOPPED"
                            JobState.IDLE -> "STANDBY"
                        },
                        accentColor = when (progress.state) {
                            JobState.RUNNING -> SignalCyan
                            JobState.COMPLETED -> SignalEmerald
                            JobState.FAILED -> SignalCoral
                            JobState.CANCELLED -> SignalAmber
                            JobState.IDLE -> StudioTextMuted
                        }
                    )
                }
            }

            // Master Progress & Visual Analyzer Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isRunning -> SignalCyan.copy(alpha = 0.55f)
                            isCompleted -> SignalEmerald.copy(alpha = 0.55f)
                            isFailed -> SignalCoral.copy(alpha = 0.55f)
                            else -> StudioOutlineVariant
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        when {
                                            isRunning -> SignalCyan.copy(alpha = 0.08f)
                                            isCompleted -> SignalEmerald.copy(alpha = 0.08f)
                                            isFailed -> SignalCoral.copy(alpha = 0.08f)
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                )
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Track & Percentage Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            when {
                                                isCompleted -> SignalEmerald.copy(alpha = 0.18f)
                                                isFailed -> SignalCoral.copy(alpha = 0.18f)
                                                else -> SignalCyan.copy(alpha = 0.18f)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isCompleted -> Icons.Rounded.CheckCircle
                                            isFailed -> Icons.Rounded.ErrorOutline
                                            else -> Icons.Rounded.GraphicEq
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            isCompleted -> SignalEmerald
                                            isFailed -> SignalCoral
                                            else -> SignalCyan
                                        },
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            progress.activeTrackName.isNotBlank() -> progress.activeTrackName
                                            uiState.selectedAudio != null -> uiState.selectedAudio.displayName
                                            else -> "No audio selected"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = progress.currentStageLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when {
                                            isFailed -> SignalCoral
                                            isCompleted -> SignalEmerald
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = "${(progress.overallProgress * 100f).toInt()}%",
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = com.example.ui.theme.JetBrainsMonoFontFamily
                                ),
                                color = when {
                                    isCompleted -> SignalEmerald
                                    isFailed -> SignalCoral
                                    else -> SignalCyan
                                },
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }

                        // Glowing visual progress bar
                        GlowingProgressBar(
                            progress = progress.overallProgress,
                            isActive = isRunning,
                            isCompleted = isCompleted,
                            isError = isFailed,
                            modifier = Modifier.testTag("processing_progress_bar")
                        )

                        // Live Spectrum Visualizer
                        LiveSpectrumCanvas(
                            bands = progress.liveSpectrum,
                            isActive = isRunning,
                            primaryColor = if (isCompleted) SignalEmerald else SignalCyan,
                            secondaryColor = SignalAmber
                        )

                        // Telemetry readout strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpecReadoutPill(
                                label = "Elapsed",
                                value = formatDurationWithTenths(progress.elapsedMs),
                                modifier = Modifier.weight(1f)
                            )
                            SpecReadoutPill(
                                label = "ETA",
                                value = if (isRunning && progress.estimatedRemainingMs > 0L) {
                                    formatDurationWithTenths(progress.estimatedRemainingMs)
                                } else "--:--",
                                modifier = Modifier.weight(1f)
                            )
                            SpecReadoutPill(
                                label = "FFT",
                                value = "${if (isRunning) progress.fftSize else uiState.params.fftSize} pt",
                                modifier = Modifier.weight(1f)
                            )
                            SpecReadoutPill(
                                label = "Rate",
                                value = "${(progress.sampleRate / 1000.0).let { "%.1f".format(it) }}k",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Error banner
                        if (isFailed && !progress.errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SignalCoral.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, SignalCoral.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = progress.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SignalCoral,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                )
                            }
                        }

                        // Action Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when {
                                isRunning -> {
                                    OutlinedButton(
                                        onClick = onCancelSeparation,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("cancel_processing_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, SignalCoral.copy(alpha = 0.65f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCoral)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Cancel Separation")
                                    }
                                }

                                isCompleted -> {
                                    Button(
                                        onClick = onOpenMixer,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("processing_open_mixer_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SignalCyan,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open in Mixer")
                                    }
                                    FilledTonalButton(
                                        onClick = onStartSeparation,
                                        modifier = Modifier
                                            .height(50.dp)
                                            .testTag("processing_rerun_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Re-run")
                                    }
                                }

                                else -> {
                                    if (uiState.selectedAudio == null) {
                                        Button(
                                            onClick = onPickAudio,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                                .testTag("processing_pick_audio_button"),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AudioFile,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Select Audio")
                                        }
                                        FilledTonalButton(
                                            onClick = onSynthesizeTestMix,
                                            modifier = Modifier
                                                .height(50.dp)
                                                .testTag("processing_test_mix_button"),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Science,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Test Mix")
                                        }
                                    } else {
                                        Button(
                                            onClick = onStartSeparation,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("processing_start_button"),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (isFailed || isCancelled) "Retry with ${displayModel.shortName}"
                                                else "Start Separation • ${displayModel.shortName}"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Completed Stem Output Preview Cards
            val completedJob = uiState.completedJob
            if (isCompleted && completedJob != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Rendered Stems (${completedJob.stems.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = formatFileSize(completedJob.job.totalSizeBytes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalEmerald
                                )
                            }
                            completedJob.stems.forEach { stem ->
                                val role = StemRole.fromKey(stem.roleKey)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, StudioOutlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(role.color)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = role.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = role.color
                                            )
                                            StaticWaveformView(
                                                peaks = stem.parsedWaveform(),
                                                accentColor = role.color,
                                                progress = 1f,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(22.dp)
                                            )
                                            Text(
                                                text = "${formatFileSize(stem.sizeBytes)} • Peak %.1f dB".format(stem.peakDb),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StudioTextMuted
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onExportStem(stem.filePath, completedJob.job.trackName, role.label)
                                            },
                                            modifier = Modifier.testTag("export_stem_${role.key}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SaveAlt,
                                                contentDescription = "Save ${role.label}",
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onShareStem(stem.filePath, "${completedJob.job.trackName} (${role.label})")
                                            },
                                            modifier = Modifier.testTag("share_stem_${role.key}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Share,
                                                contentDescription = "Share ${role.label}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pipeline Stage Status Indicators
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, StudioOutlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pipeline Status",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = displayModel.architecture.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalCyan
                            )
                        }
                        StagePipelineStepper(stageStatuses = progress.stageStatuses)
                    }
                }
            }

            // Expandable AI Model Selection Section right inside the Processing Screen
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, StudioOutlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showModelPicker = !showModelPicker }
                                .padding(vertical = 6.dp)
                                .testTag("processing_model_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = SignalCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "AI Separation Model",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isRunning) "Locked while running • ${displayModel.displayName}"
                                        else "Selected: ${uiState.params.model.displayName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HardwareBadge(
                                label = if (showModelPicker) "HIDE" else "CHANGE",
                                accentColor = SignalCyan
                            )
                        }

                        AnimatedVisibility(
                            visible = showModelPicker,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenModelCatalog,
                                    enabled = !isRunning,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("processing_browse_models_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Browse All ${allModels.size} UVR5 Models")
                                }
                                val quickList = allModels
                                    .filter { it.id == uiState.params.model.id || favoriteModelIds.contains(it.id) }
                                    .distinctBy { it.id }
                                    .take(6)
                                quickList.forEach { model ->
                                    ModelProfileCard(
                                        model = model,
                                        selected = uiState.params.model.id == model.id,
                                        enabled = !isRunning,
                                        onSelect = { onSelectModel(model) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Monospace Engine Console Log
            if (progress.consoleLog.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, StudioOutlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    tint = SignalAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "DSP ACTIVITY LOG",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalAmber
                                )
                            }
                            progress.consoleLog.takeLast(8).forEach { entry ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = entry.timestampLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioTextMuted
                                    )
                                    Text(
                                        text = entry.message,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (entry.isHighlight) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
