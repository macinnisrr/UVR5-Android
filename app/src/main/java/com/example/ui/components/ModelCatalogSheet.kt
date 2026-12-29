package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.DspAlgorithmKind
import com.example.audio.ModelArchitecture
import com.example.audio.SeparationModel
import com.example.audio.UvrModelCatalog
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioOutlineVariant
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioTextMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelCatalogSheet(
    allModels: List<SeparationModel>,
    selectedModel: SeparationModel,
    favoriteModelIds: Set<String>,
    onSelectModel: (SeparationModel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteCustomModel: (String) -> Unit,
    onImportModelFile: () -> Unit,
    onOpenAddCustomDialog: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var archFilter by remember { mutableStateOf("All") }
    var categoryFilter by remember { mutableStateOf("All") }

    val archTabs = remember(allModels, favoriteModelIds) {
        listOf(
            "All",
            "Favorites",
            ModelArchitecture.MDX_NET.label,
            ModelArchitecture.ROFORMER.label,
            ModelArchitecture.DEMUCS.label,
            ModelArchitecture.VR_ARCH.label,
            ModelArchitecture.ENSEMBLE.label,
            ModelArchitecture.CUSTOM.label
        )
    }

    val filtered = remember(allModels, searchQuery, archFilter, categoryFilter, favoriteModelIds) {
        allModels.filter { model ->
            val matchesArch = when (archFilter) {
                "All" -> true
                "Favorites" -> favoriteModelIds.contains(model.id)
                ModelArchitecture.CUSTOM.label -> model.isCustom
                else -> model.architecture.label == archFilter
            }
            val matchesCat = categoryFilter == "All" || model.categoryTag == categoryFilter
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                model.displayName.contains(q, ignoreCase = true) ||
                model.architecture.label.contains(q, ignoreCase = true) ||
                model.description.contains(q, ignoreCase = true) ||
                model.stemRoles.any { it.label.contains(q, ignoreCase = true) }
            matchesArch && matchesCat && matchesQuery
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
        modifier = Modifier.fillMaxHeight(0.92f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UVR5 Model Catalog",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${allModels.size} models • Desktop WebUI parity",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCyan
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close catalog")
                }
            }

            // Custom / Import Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenAddCustomDialog,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("catalog_add_custom_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Custom Preset", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onImportModelFile,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("catalog_import_file_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import .onnx/.pth", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Search
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search MDX, RoFormer, Demucs, Karaoke…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = StudioTextMuted) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("catalog_search_input")
            )

            // Architecture Filter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                archTabs.forEach { tab ->
                    val count = when (tab) {
                        "All" -> allModels.size
                        "Favorites" -> allModels.count { favoriteModelIds.contains(it.id) }
                        ModelArchitecture.CUSTOM.label -> allModels.count { it.isCustom }
                        else -> allModels.count { it.architecture.label == tab }
                    }
                    FilterChip(
                        selected = archFilter == tab,
                        onClick = { archFilter = tab },
                        label = { Text("$tab ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (tab == "Favorites") SignalAmber.copy(alpha = 0.2f) else SignalCyan.copy(alpha = 0.18f),
                            selectedLabelColor = if (tab == "Favorites") SignalAmber else SignalCyan
                        ),
                        modifier = Modifier.testTag("arch_filter_${tab.lowercase().replace(" ", "_")}")
                    )
                }
            }

            // Stem Category Filter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UvrModelCatalog.ALL_FILTER_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalEmerald.copy(alpha = 0.18f),
                            selectedLabelColor = SignalEmerald
                        )
                    )
                }
            }

            HorizontalDivider(color = StudioOutlineVariant)

            // Model List
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (archFilter == ModelArchitecture.CUSTOM.label) {
                            "No custom models registered yet. Tap Custom Preset or Import above."
                        } else {
                            "No models match your search filters."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { model ->
                        CompactModelRow(
                            model = model,
                            selected = selectedModel.id == model.id,
                            isFavorite = favoriteModelIds.contains(model.id),
                            onSelect = {
                                onSelectModel(model)
                                onDismiss()
                            },
                            onToggleFavorite = { onToggleFavorite(model.id) },
                            onDelete = if (model.isCustom) ({ onDeleteCustomModel(model.id) }) else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactModelRow(
    model: SeparationModel,
    selected: Boolean,
    isFavorite: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = modelAccentColor(model)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
            .testTag("catalog_model_row_${model.id}"),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else StudioOutlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = model.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HardwareBadge(model.architecture.label, accent)
                    HardwareBadge(model.categoryTag, StudioTextMuted)
                    Text(
                        text = "${model.defaultFftSize}pt • ${model.defaultOverlapPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioTextMuted
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    model.stemRoles.forEach { role ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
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
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) SignalAmber else StudioTextMuted
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete custom model",
                            tint = SignalCoral,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddCustomModelDialog(
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        arch: ModelArchitecture,
        algo: DspAlgorithmKind,
        fft: Int,
        overlap: Int,
        aggressiveness: Float,
        description: String
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedArch by remember { mutableStateOf(ModelArchitecture.MDX_NET) }
    var selectedAlgo by remember { mutableStateOf(DspAlgorithmKind.VOCAL_MS_BALANCED) }
    var fftSize by remember { mutableIntStateOf(2048) }
    var overlap by remember { mutableIntStateOf(75) }
    var aggressiveness by remember { mutableFloatStateOf(0.75f) }

    val algoLabels = remember {
        listOf(
            DspAlgorithmKind.VOCAL_MS_BALANCED to "2-Stem Vocal/Inst",
            DspAlgorithmKind.VOCAL_MS_SHARP to "Sharp Vocal Focus",
            DspAlgorithmKind.KARAOKE_CUT to "Karaoke Lead Cut",
            DspAlgorithmKind.ENSEMBLE_FUSION to "Dual-Pass Ensemble",
            DspAlgorithmKind.FOUR_STEM_SPLIT to "4-Stem Split",
            DspAlgorithmKind.SIX_STEM_SPLIT to "6-Stem (Gtr/Piano)",
            DspAlgorithmKind.DEREVERB_DECAY to "De-Reverb / Echo",
            DspAlgorithmKind.DENOISE_FLOOR to "De-Noise",
            DspAlgorithmKind.CROWD_DIFFUSE to "Crowd Removal",
            DspAlgorithmKind.WIND_LEAD_BAND to "Wind / Lead",
            DspAlgorithmKind.SINGLE_DRUMS_FOCUS to "Drums Focus",
            DspAlgorithmKind.SINGLE_BASS_FOCUS to "Bass Focus"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom UVR5 Model") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Model Name (e.g. Custom_Vocal_v2)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Notes / Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Architecture", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        ModelArchitecture.MDX_NET,
                        ModelArchitecture.ROFORMER,
                        ModelArchitecture.DEMUCS,
                        ModelArchitecture.VR_ARCH,
                        ModelArchitecture.ENSEMBLE,
                        ModelArchitecture.CUSTOM
                    ).forEach { arch ->
                        FilterChip(
                            selected = selectedArch == arch,
                            onClick = { selectedArch = arch },
                            label = { Text(arch.label) }
                        )
                    }
                }
                Text("DSP Kernel / Stem Mode", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    algoLabels.forEach { (algo, label) ->
                        FilterChip(
                            selected = selectedAlgo == algo,
                            onClick = { selectedAlgo = algo },
                            label = { Text(label) }
                        )
                    }
                }
                Text("FFT Window & Overlap", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1024, 2048, 4096).forEach { size ->
                        FilterChip(
                            selected = fftSize == size,
                            onClick = { fftSize = size },
                            label = { Text("$size") }
                        )
                    }
                    listOf(50, 75).forEach { pct ->
                        FilterChip(
                            selected = overlap == pct,
                            onClick = { overlap = pct },
                            label = { Text("$pct%") }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Aggressiveness", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${(aggressiveness * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalCyan
                    )
                }
                Slider(
                    value = aggressiveness,
                    onValueChange = { aggressiveness = it },
                    valueRange = 0.15f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = SignalCyan, activeTrackColor = SignalCyan)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(name, selectedArch, selectedAlgo, fftSize, overlap, aggressiveness, description)
                    onDismiss()
                },
                enabled = name.isNotBlank()
            ) {
                Text("Save Model")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
