package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.MixerState
import com.example.audio.MixerTrackState
import com.example.audio.formatDurationWithTenths
import com.example.audio.formatFileSize
import com.example.audio.linearGainToDbString
import com.example.ui.components.HardwareBadge
import com.example.ui.components.InteractiveWaveformScrubber
import com.example.ui.components.StaticWaveformView
import com.example.ui.components.VuMeterBar
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.StudioOutlineVariant
import com.example.ui.theme.StudioTextMuted

@Composable
fun MixerScreen(
    mixerState: MixerState,
    onGoToStudio: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipBy: (Long) -> Unit,
    onToggleLoop: () -> Unit,
    onSetCompareOriginal: (Boolean) -> Unit,
    onSetTrackGain: (Long, Float) -> Unit,
    onToggleMute: (Long) -> Unit,
    onToggleSolo: (Long) -> Unit,
    onResetMix: () -> Unit,
    onExportStem: (path: String, title: String, role: String) -> Unit,
    onShareStem: (path: String, title: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_mixer)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        if (mixerState.isLoading) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = SignalCyan)
                Text(
                    text = "Loading stereo stem buffers…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Box
        }

        if (mixerState.tracks.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 380.dp)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AsyncImage(
                    model = R.drawable.img_empty_mixer,
                    contentDescription = "Empty multi-stem mixer",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(22.dp))
                )
                Text(
                    text = stringResource(R.string.mixer_empty_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.mixer_empty_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onGoToStudio,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("mixer_go_studio_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.mixer_go_studio))
                }
            }
            return@Box
        }

        val progress = if (mixerState.durationMs > 0L) {
            (mixerState.positionMs.toFloat() / mixerState.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
        val anySolo = mixerState.tracks.any { it.isSoloed }
        val leadWaveform = mixerState.tracks.firstOrNull()?.waveformPeaks.orEmpty()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mixerState.trackTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${mixerState.modelName} • ${mixerState.sampleRate / 1000.0} kHz",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onResetMix,
                        modifier = Modifier.testTag("mixer_reset_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.mixer_reset_mix))
                    }
                }
            }

            // Transport & Scrubber Deck
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, StudioOutlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // A/B Original vs Stems Toggle
                        if (mixerState.hasOriginal) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AbSegmentButton(
                                    label = stringResource(R.string.mixer_ab_stems),
                                    selected = !mixerState.compareOriginal,
                                    accent = SignalCyan,
                                    onClick = { onSetCompareOriginal(false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ab_stems_button")
                                )
                                AbSegmentButton(
                                    label = stringResource(R.string.mixer_ab_original),
                                    selected = mixerState.compareOriginal,
                                    accent = SignalAmber,
                                    onClick = { onSetCompareOriginal(true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ab_original_button")
                                )
                            }
                        }

                        // Waveform Scrubber
                        InteractiveWaveformScrubber(
                            peaks = leadWaveform,
                            progress = progress,
                            accentColor = if (mixerState.compareOriginal) SignalAmber else SignalCyan,
                            onSeek = { frac -> onSeekTo((frac * mixerState.durationMs).toLong()) }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDurationWithTenths(mixerState.positionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (mixerState.compareOriginal) SignalAmber else SignalCyan
                            )
                            if (mixerState.compareOriginal) {
                                HardwareBadge("ORIGINAL A/B", SignalAmber)
                            }
                            Text(
                                text = formatDurationWithTenths(mixerState.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioTextMuted
                            )
                        }

                        // Transport Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onToggleLoop,
                                modifier = Modifier.testTag("mixer_loop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = stringResource(R.string.mixer_cd_loop),
                                    tint = if (mixerState.isLooping) SignalCyan else StudioTextMuted
                                )
                            }
                            IconButton(
                                onClick = { onSkipBy(-5000L) },
                                modifier = Modifier.testTag("mixer_rewind_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay5,
                                    contentDescription = stringResource(R.string.mixer_cd_rewind),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            FilledIconButton(
                                onClick = onTogglePlayPause,
                                modifier = Modifier
                                    .size(62.dp)
                                    .testTag("mixer_play_pause_button"),
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = SignalCyan,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = if (mixerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(
                                        if (mixerState.isPlaying) R.string.mixer_cd_pause else R.string.mixer_cd_play
                                    ),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            IconButton(
                                onClick = { onSkipBy(5000L) },
                                modifier = Modifier.testTag("mixer_forward_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward5,
                                    contentDescription = stringResource(R.string.mixer_cd_forward),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.size(48.dp))
                        }
                    }
                }
            }

            // Per-Stem Channel Strips
            items(mixerState.tracks, key = { it.stemId }) { track ->
                val isAudible = !mixerState.compareOriginal && (if (anySolo) track.isSoloed else !track.isMuted)
                StemChannelStrip(
                    track = track,
                    progress = progress,
                    isAudible = isAudible,
                    onGainChange = { g -> onSetTrackGain(track.stemId, g) },
                    onToggleMute = { onToggleMute(track.stemId) },
                    onToggleSolo = { onToggleSolo(track.stemId) },
                    onExport = { onExportStem(track.filePath, mixerState.trackTitle, track.role.label) },
                    onShare = { onShareStem(track.filePath, "${mixerState.trackTitle} (${track.role.label})") }
                )
            }
        }
    }
}

@Composable
private fun AbSegmentButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StemChannelStrip(
    track: MixerTrackState,
    progress: Float,
    isAudible: Boolean,
    onGainChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit
) {
    val accent = track.role.color
    val alpha = if (isAudible) 1f else 0.52f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (track.isSoloed) 1.5.dp else 1.dp,
            color = if (track.isSoloed) accent else StudioOutlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Stem Header + M/S + Export/Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = alpha))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.role.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = accent.copy(alpha = alpha)
                    )
                    Text(
                        text = "${formatFileSize(track.sizeBytes)} • Peak %.1f dB".format(track.peakDb),
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioTextMuted
                    )
                }

                // Mute button (48.dp touch target)
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleMute)
                        .testTag("mute_${track.role.key}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (track.isMuted) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, if (track.isMuted) MaterialTheme.colorScheme.error else StudioOutlineVariant)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.mixer_mute),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (track.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Solo button (48.dp touch target)
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleSolo)
                        .testTag("solo_${track.role.key}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (track.isSoloed) accent.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, if (track.isSoloed) accent else StudioOutlineVariant)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.mixer_solo),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (track.isSoloed) accent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Stem waveform + Live VU Meter
            StaticWaveformView(
                peaks = track.waveformPeaks,
                accentColor = accent.copy(alpha = alpha),
                progress = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            VuMeterBar(level = if (isAudible) track.liveLevel else 0f, color = accent)

            // Gain fader + Export/Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = linearGainToDbString(track.gain),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(58.dp)
                )
                Slider(
                    value = track.gain,
                    onValueChange = onGainChange,
                    valueRange = 0f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gain_${track.role.key}")
                )
                IconButton(
                    onClick = onExport,
                    modifier = Modifier.testTag("mixer_export_${track.role.key}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SaveAlt,
                        contentDescription = "Save ${track.role.label}",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("mixer_share_${track.role.key}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share ${track.role.label}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
