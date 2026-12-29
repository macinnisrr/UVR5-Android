package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.PipelineStage
import com.example.audio.SeparationModel
import com.example.audio.StageStatus
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioOutlineVariant
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioTextMuted

@Composable
fun HardwareBadge(
    label: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f))
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SpecReadoutPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, StudioOutlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextMuted,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun modelAccentColor(model: SeparationModel): Color = when {
    model.isCustom -> SignalAmber
    model.stemRoles.size >= 6 -> Color(0xFFFB923C)
    model.stemRoles.size >= 4 -> MaterialTheme.colorScheme.tertiary
    model.categoryTag == "De-Reverb" -> SignalEmerald
    model.categoryTag == "Denoise" -> Color(0xFFF472B6)
    model.categoryTag == "Single-Stem" -> Color(0xFFFACC15)
    model.architecture == com.example.audio.ModelArchitecture.ROFORMER -> Color(0xFF38BDF8)
    model.architecture == com.example.audio.ModelArchitecture.ENSEMBLE -> SignalAmber
    else -> MaterialTheme.colorScheme.primary
}

@Composable
fun ModelProfileCard(
    model: SeparationModel,
    selected: Boolean,
    enabled: Boolean = true,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onDeleteCustom: (() -> Unit)? = null,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = modelAccentColor(model)
    val borderColor = if (selected) accent else StudioOutlineVariant
    val bgColor = if (selected) accent.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainerLow

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onSelect)
            .testTag("model_card_${model.id}"),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = if (selected) 0.24f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                model.stemRoles.size >= 4 -> Icons.Rounded.Layers
                                model.architecture == com.example.audio.ModelArchitecture.ENSEMBLE -> Icons.Rounded.AutoAwesome
                                else -> Icons.Rounded.GraphicEq
                            },
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = model.displayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${model.architecture.label} • ${model.stemRoles.size} Stems${if (model.isCustom) " • Custom" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onDeleteCustom != null && model.isCustom) {
                        androidx.compose.material3.IconButton(onClick = onDeleteCustom) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Remove custom model",
                                tint = SignalCoral,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (onToggleFavorite != null) {
                        androidx.compose.material3.IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (isFavorite) "Remove favorite" else "Favorite model",
                                tint = if (isFavorite) SignalAmber else StudioTextMuted.copy(alpha = 0.65f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected model",
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(
                text = model.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Stem pills (wrapped gracefully)
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                model.stemRoles.take(4).forEach { role ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(role.color.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(role.color)
                        )
                        Text(
                            text = role.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = role.color,
                            maxLines = 1
                        )
                    }
                }
                if (model.stemRoles.size > 4) {
                    Text(
                        text = "+${model.stemRoles.size - 4}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }

            // Quality & Speed meter bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RatingBar(
                    icon = Icons.Rounded.Memory,
                    label = "Quality",
                    score = model.qualityScore,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                RatingBar(
                    icon = Icons.Rounded.Speed,
                    label = "Speed",
                    score = model.speedScore,
                    color = SignalAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RatingBar(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    score: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = StudioTextMuted,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextMuted,
            maxLines = 1
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(5) { idx ->
                Box(
                    modifier = Modifier
                        .height(4.dp)
                        .width(10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (idx < score) color else StudioSurfaceHigh)
                )
            }
        }
    }
}

@Composable
fun GlowingProgressBar(
    progress: Float,
    isActive: Boolean,
    isCompleted: Boolean,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
        label = "dspProgress"
    )
    val infinite = rememberInfiniteTransition(label = "shimmer")
    val shimmerShift by infinite.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )

    val startColor = when {
        isError -> SignalCoral
        isCompleted -> SignalEmerald
        else -> SignalCyan
    }
    val endColor = when {
        isError -> SignalCoral
        isCompleted -> SignalCyan
        else -> SignalAmber
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(StudioSurfaceHigh)
            .border(1.dp, StudioOutlineVariant, RoundedCornerShape(7.dp))
    ) {
        val barWidth = size.width * animatedProgress
        if (barWidth > 2f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(startColor, endColor),
                    startX = 0f,
                    endX = barWidth.coerceAtLeast(10f)
                ),
                topLeft = Offset.Zero,
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
            )
            if (isActive) {
                val glowCenter = barWidth * shimmerShift
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent
                        ),
                        startX = glowCenter - 60f,
                        endX = glowCenter + 60f
                    ),
                    topLeft = Offset.Zero,
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun StagePipelineStepper(
    stageStatuses: Map<PipelineStage, StageStatus>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        PipelineStage.entries.forEachIndexed { index, stage ->
            val status = stageStatuses[stage] ?: StageStatus.PENDING
            val color = when (status) {
                StageStatus.DONE -> SignalEmerald
                StageStatus.ACTIVE -> SignalCyan
                StageStatus.FAILED -> SignalCoral
                StageStatus.PENDING -> StudioTextMuted
            }
            val bg = if (status == StageStatus.ACTIVE) SignalCyan.copy(alpha = 0.08f) else Color.Transparent

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(26.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (status) {
                        StageStatus.DONE -> Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Complete",
                            tint = SignalEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                        StageStatus.ACTIVE -> CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = SignalCyan,
                            trackColor = SignalCyan.copy(alpha = 0.18f),
                            strokeWidth = 2.4.dp
                        )
                        StageStatus.FAILED -> Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Failed",
                            tint = SignalCoral,
                            modifier = Modifier.size(22.dp)
                        )
                        StageStatus.PENDING -> Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, StudioOutline, CircleShape)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stage.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (status == StageStatus.ACTIVE) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (status == StageStatus.PENDING) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stage.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioTextMuted
                    )
                }
                Text(
                    text = when (status) {
                        StageStatus.DONE -> "DONE"
                        StageStatus.ACTIVE -> "ACTIVE"
                        StageStatus.FAILED -> "ERR"
                        StageStatus.PENDING -> "0${index + 1}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = color
                )
            }
        }
    }
}

@Composable
fun LiveSpectrumCanvas(
    bands: List<Float>,
    isActive: Boolean,
    primaryColor: Color = SignalCyan,
    secondaryColor: Color = SignalAmber,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "idleWave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "idlePhase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, StudioOutlineVariant, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        val count = bands.size.coerceAtLeast(16)
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)

        // Subtle horizontal dB grid lines
        for (row in 1..3) {
            val y = size.height * (row / 4f)
            drawLine(
                color = StudioOutlineVariant.copy(alpha = 0.5f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
        }

        for (i in 0 until count) {
            val raw = if (isActive && bands.isNotEmpty()) {
                bands[i.coerceAtMost(bands.lastIndex)]
            } else {
                0.08f + 0.05f * kotlin.math.sin(phase + i * 0.35f)
            }
            val heightFrac = raw.coerceIn(0.05f, 1f)
            val bh = size.height * heightFrac
            val x = i * (barWidth + gap)
            val y = size.height - bh
            val mixT = i.toFloat() / count
            val barColor = androidx.compose.ui.graphics.lerp(primaryColor, secondaryColor, mixT)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(barColor, barColor.copy(alpha = 0.25f)),
                    startY = y,
                    endY = size.height
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, bh),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }
    }
}

@Composable
fun StaticWaveformView(
    peaks: List<Float>,
    accentColor: Color,
    progress: Float = 0f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val list = if (peaks.isNotEmpty()) peaks else List(48) { 0.2f }
        val count = list.size
        val gap = 2.dp.toPx()
        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1.5f)
        val centerY = size.height / 2f
        val maxHalf = (size.height * 0.44f).coerceAtLeast(4f)
        for (i in 0 until count) {
            val amp = list[i].coerceIn(0.05f, 1f)
            val halfH = maxHalf * amp
            val x = i * (barW + gap)
            val played = (i.toFloat() / count) <= progress
            drawRoundRect(
                color = if (played) accentColor else accentColor.copy(alpha = 0.32f),
                topLeft = Offset(x, centerY - halfH),
                size = Size(barW, halfH * 2f),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

@Composable
fun InteractiveWaveformScrubber(
    peaks: List<Float>,
    progress: Float,
    accentColor: Color,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, StudioOutlineVariant, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSeek((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val list = if (peaks.isNotEmpty()) peaks else List(80) { 0.15f }
            val count = list.size
            val gap = 2.5.dp.toPx()
            val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
            val midY = size.height / 2f
            val maxH = size.height * 0.46f

            // Center rail
            drawLine(
                color = StudioOutlineVariant.copy(alpha = 0.55f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1f
            )

            for (i in 0 until count) {
                val frac = i.toFloat() / count
                val amp = list[i].coerceIn(0.06f, 1f)
                val half = maxH * amp
                val x = i * (barW + gap)
                val isPlayed = frac <= progress
                drawRoundRect(
                    color = if (isPlayed) accentColor else accentColor.copy(alpha = 0.25f),
                    topLeft = Offset(x, midY - half),
                    size = Size(barW, half * 2f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }

            // Playhead line + knob
            val px = (size.width * progress.coerceIn(0f, 1f))
            drawLine(
                color = Color.White,
                start = Offset(px, -4f),
                end = Offset(px, size.height + 4f),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = accentColor,
                radius = 5.dp.toPx(),
                center = Offset(px, midY)
            )
            drawCircle(
                color = Color.White,
                radius = 5.dp.toPx(),
                center = Offset(px, midY),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

@Composable
fun VuMeterBar(
    level: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val smoothed by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 80),
        label = "vu"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        val segments = 24
        val gap = 2.dp.toPx()
        val segW = (size.width - gap * (segments - 1)) / segments
        for (i in 0 until segments) {
            val threshold = (i + 1).toFloat() / segments
            val lit = smoothed >= threshold
            val segColor = when {
                !lit -> StudioSurfaceHigh
                threshold > 0.88f -> SignalCoral
                threshold > 0.72f -> SignalAmber
                else -> color
            }
            drawRoundRect(
                color = segColor,
                topLeft = Offset(i * (segW + gap), 0f),
                size = Size(segW, size.height),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            )
        }
    }
}
