package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.JobState
import com.example.audio.OutputFormat
import com.example.audio.SeparationModel
import com.example.audio.formatDuration
import com.example.audio.formatFileSize
import com.example.ui.StudioUiState
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.HardwareBadge
import com.example.ui.components.ModelProfileCard
import com.example.ui.components.SpecReadoutPill
import com.example.ui.components.StaticWaveformView
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioOutlineVariant
import com.example.ui.theme.StudioTextMuted

@Composable
fun StudioScreen(
    uiState: StudioUiState,
    allModels: List<SeparationModel>,
    favoriteModelIds: Set<String>,
    onPickAudio: () -> Unit,
    onAddBatchFiles: () -> Unit,
    onRemoveQueuedFile: (String) -> Unit,
    onSynthesizeTestMix: () -> Unit,
    onSelectModel: (SeparationModel) -> Unit,
    onOpenModelCatalog: () -> Unit,
    onUpdateFftSize: (Int) -> Unit,
    onUpdateOverlap: (Int) -> Unit,
    onUpdateAggressiveness: (Float) -> Unit,
    onUpdatePostFilter: (Boolean) -> Unit,
    onUpdateInvertPrimary: (Boolean) -> Unit,
    onUpdateNormalizePeak: (Boolean) -> Unit,
    onUpdateOutputFormat: (OutputFormat) -> Unit,
    onStartSeparation: () -> Unit,
    onOpenProcessingScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var paramsExpanded by rememberSaveable { mutableStateOf(false) }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_studio_hero)
    } else null

    val isRunning = uiState.progress.state == JobState.RUNNING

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Studio Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.8f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    AsyncImage(
                        model = R.drawable.img_studio_hero,
                        contentDescription = "UVR5 audio studio console",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        StudioBg.copy(alpha = 0.25f),
                                        StudioBg.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HardwareBadge(
                                label = stringResource(R.string.studio_engine_badge),
                                accentColor = SignalCyan
                            )
                            HardwareBadge(
                                label = "OFFLINE • ZERO PERMS",
                                accentColor = SignalAmber
                            )
                        }
                        Text(
                            text = stringResource(R.string.studio_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.studio_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Active Processing Mini-Banner (if running in background)
            if (isRunning) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenProcessingScreen)
                            .testTag("studio_active_job_banner"),
                        shape = RoundedCornerShape(16.dp),
                        color = SignalCyan.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Processing: ${uiState.progress.activeTrackName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SignalCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(uiState.progress.overallProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalCyan
                                )
                            }
                            GlowingProgressBar(
                                progress = uiState.progress.overallProgress,
                                isActive = true,
                                isCompleted = false,
                                isError = false
                            )
                            Text(
                                text = "Tap to view live pipeline console & spectrum →",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Audio Input Deck
            item {
                val audio = uiState.selectedAudio
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (audio != null) SignalCyan.copy(alpha = 0.4f) else StudioOutlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (audio == null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(SignalCyan.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (uiState.isLoadingAudio) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(26.dp),
                                        color = SignalCyan,
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.UploadFile,
                                        contentDescription = null,
                                        tint = SignalCyan,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Drop or Select Audio Source",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.studio_pick_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioTextMuted
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onPickAudio,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("pick_audio_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AudioFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.studio_pick_audio), maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = onSynthesizeTestMix,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("synthesize_test_mix_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Science,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Test Mix", maxLines = 1)
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SignalCyan.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AudioFile,
                                        contentDescription = null,
                                        tint = SignalCyan,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = audio.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (audio.isSynthesizedTestMix) {
                                        Text(
                                            text = "Synthesized stereo test mix • lead + pad + bass + drums",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SignalAmber
                                        )
                                    } else {
                                        Text(
                                            text = audio.mimeType.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioTextMuted
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onPickAudio,
                                    modifier = Modifier.testTag("replace_audio_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.UploadFile,
                                        contentDescription = "Replace audio file",
                                        tint = SignalCyan
                                    )
                                }
                            }

                            StaticWaveformView(
                                peaks = audio.previewWaveform,
                                accentColor = SignalCyan,
                                progress = 1f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SpecReadoutPill("Length", formatDuration(audio.durationMs), Modifier.weight(1f))
                                SpecReadoutPill("Rate", "${audio.sampleRate / 1000.0}k", Modifier.weight(1f))
                                SpecReadoutPill("Ch", if (audio.channels >= 2) "Stereo" else "Mono", Modifier.weight(1f))
                                SpecReadoutPill("Size", formatFileSize(audio.sizeBytes), Modifier.weight(1f))
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onAddBatchFiles,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("queue_batch_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.studio_add_batch), maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = onSynthesizeTestMix,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("load_test_mix_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Test Mix", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Batch queue preview if non-empty
            if (uiState.batchQueue.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.studio_queue_label, uiState.batchQueue.size),
                                style = MaterialTheme.typography.titleSmall,
                                color = SignalAmber
                            )
                            uiState.batchQueue.forEach { queued ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AudioFile,
                                        contentDescription = null,
                                        tint = StudioTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = queued.metadata.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onRemoveQueuedFile(queued.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove from queue",
                                            tint = StudioTextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section Header: Separation Model Selector
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.studio_section_method),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    HardwareBadge(
                        label = "${allModels.size} MODELS",
                        accentColor = SignalCyan
                    )
                }
            }

            // Active Selected Model Card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModelProfileCard(
                        model = uiState.params.model,
                        selected = true,
                        isFavorite = favoriteModelIds.contains(uiState.params.model.id),
                        onSelect = onOpenModelCatalog
                    )
                    FilledTonalButton(
                        onClick = onOpenModelCatalog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("studio_browse_all_models_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Browse All ${allModels.size} UVR5 Models & Custom Presets")
                    }
                }
            }

            // Quick-Switch Favorite Models (excluding currently selected)
            val quickModels = allModels
                .filter { favoriteModelIds.contains(it.id) && it.id != uiState.params.model.id }
                .ifEmpty { allModels.filter { it.id != uiState.params.model.id }.take(4) }
                .take(5)
            if (quickModels.isNotEmpty()) {
                item {
                    Text(
                        text = "Quick Switch (Favorites)",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioTextMuted
                    )
                }
                items(quickModels, key = { it.id }) { model ->
                    ModelProfileCard(
                        model = model,
                        selected = false,
                        onSelect = { onSelectModel(model) }
                    )
                }
            }

            // Collapsible Engine Parameters Rack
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
                                .clickable { paramsExpanded = !paramsExpanded }
                                .padding(vertical = 6.dp)
                                .testTag("toggle_params_rack"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = SignalAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.studio_section_params),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${uiState.params.fftSize}pt • ${uiState.params.overlapPercent}% overlap • ${(uiState.params.aggressiveness * 100).toInt()}% cut",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioTextMuted
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (paramsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle parameters",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(
                            visible = paramsExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier.padding(top = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                HorizontalDivider(color = StudioOutlineVariant)

                                // FFT Window selector
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.param_fft_size),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(1024, 2048, 4096).forEach { size ->
                                            FilterChip(
                                                selected = uiState.params.fftSize == size,
                                                onClick = { onUpdateFftSize(size) },
                                                label = { Text("$size pt") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                                    selectedLabelColor = SignalCyan
                                                ),
                                                modifier = Modifier.testTag("fft_chip_$size")
                                            )
                                        }
                                    }
                                }

                                // Overlap selector
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.param_overlap),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(50, 75).forEach { pct ->
                                            FilterChip(
                                                selected = uiState.params.overlapPercent == pct,
                                                onClick = { onUpdateOverlap(pct) },
                                                label = { Text("$pct%") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = SignalAmber.copy(alpha = 0.2f),
                                                    selectedLabelColor = SignalAmber
                                                ),
                                                modifier = Modifier.testTag("overlap_chip_$pct")
                                            )
                                        }
                                    }
                                }

                                // Aggressiveness slider
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(R.string.param_aggressiveness),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${(uiState.params.aggressiveness * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SignalCyan
                                        )
                                    }
                                    Slider(
                                        value = uiState.params.aggressiveness,
                                        onValueChange = onUpdateAggressiveness,
                                        valueRange = 0.15f..1.0f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = SignalCyan,
                                            activeTrackColor = SignalCyan
                                        ),
                                        modifier = Modifier.testTag("aggressiveness_slider")
                                    )
                                }

                                // Output format
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.param_output_format),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutputFormat.entries.forEach { fmt ->
                                            FilterChip(
                                                selected = uiState.params.outputFormat == fmt,
                                                onClick = { onUpdateOutputFormat(fmt) },
                                                label = { Text(fmt.label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = SignalEmerald.copy(alpha = 0.2f),
                                                    selectedLabelColor = SignalEmerald
                                                )
                                            )
                                        }
                                    }
                                }

                                // Switches
                                ParameterSwitchRow(
                                    title = stringResource(R.string.param_post_filter),
                                    subtitle = stringResource(R.string.param_post_filter_desc),
                                    checked = uiState.params.postFilterEnabled,
                                    onCheckedChange = onUpdatePostFilter
                                )
                                ParameterSwitchRow(
                                    title = stringResource(R.string.param_invert_stem),
                                    subtitle = stringResource(R.string.param_invert_stem_desc),
                                    checked = uiState.params.invertPrimaryStem,
                                    onCheckedChange = onUpdateInvertPrimary
                                )
                                ParameterSwitchRow(
                                    title = stringResource(R.string.param_normalize),
                                    subtitle = stringResource(R.string.param_normalize_desc),
                                    checked = uiState.params.normalizePeak,
                                    onCheckedChange = onUpdateNormalizePeak
                                )
                            }
                        }
                    }
                }
            }

            // Primary Launch CTA
            item {
                Button(
                    onClick = if (isRunning) onOpenProcessingScreen else onStartSeparation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("start_separation_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) SignalAmber else SignalCyan,
                        contentColor = Color(0xFF06161C)
                    )
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.PlayArrow else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isRunning) "View Processing Console"
                        else "Start Separation • ${uiState.params.model.shortName}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun ParameterSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = StudioTextMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
