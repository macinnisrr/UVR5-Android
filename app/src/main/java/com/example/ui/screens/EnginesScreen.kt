package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.ModelArchitecture
import com.example.audio.OutputFormat
import com.example.audio.SeparationModel
import com.example.audio.formatFileSize
import com.example.data.StudioPreferences
import com.example.ui.components.CompactModelRow
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioOutlineVariant
import com.example.ui.theme.StudioTextMuted

@Composable
fun EnginesScreen(
    allModels: List<SeparationModel>,
    selectedModel: SeparationModel,
    favoriteModelIds: Set<String>,
    preferences: StudioPreferences,
    cacheSizeBytes: Long,
    onSelectModel: (SeparationModel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDeleteCustomModel: (String) -> Unit,
    onOpenAddCustomDialog: () -> Unit,
    onImportModelFile: () -> Unit,
    onSetAutoOpenMixer: (Boolean) -> Unit,
    onSetDefaultNormalize: (Boolean) -> Unit,
    onSetDefaultFftSize: (Int) -> Unit,
    onSetDefaultOutputFormat: (OutputFormat) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearConfirm by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var archFilter by remember { mutableStateOf("All") }

    val filteredModels = remember(allModels, searchQuery, archFilter, favoriteModelIds) {
        allModels.filter { model ->
            val matchesArch = when (archFilter) {
                "All" -> true
                "Favorites" -> favoriteModelIds.contains(model.id)
                ModelArchitecture.CUSTOM.label -> model.isCustom
                else -> model.architecture.label == archFilter
            }
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                model.displayName.contains(q, ignoreCase = true) ||
                model.architecture.label.contains(q, ignoreCase = true) ||
                model.categoryTag.contains(q, ignoreCase = true)
            matchesArch && matchesQuery
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.engines_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${allModels.size} UVR5 WebUI-parity models & local defaults",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioTextMuted
                    )
                }
            }

            // Honest On-Device Engine Info Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SignalCyan.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = SignalCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Full UVR5 Catalog • On-Device DSP",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SignalCyan
                            )
                            Text(
                                text = "Includes ${com.example.audio.UvrModelCatalog.builtInModels.size} built-in profiles mirroring the desktop UVR5 WebUI (MDX-Net, BS/Mel-Band RoFormer, MDX23C, Demucs v2–v4 including 6-stem htdemucs_6s, VR Arch, and Ensembles) plus custom model registration. All audio executes offline via tuned STFT DSP kernels; importing .onnx/.pth files registers metadata profiles without executing external binary weights.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Studio Defaults (DataStore)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, StudioOutlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.engines_prefs_header),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        PrefSwitch(
                            title = stringResource(R.string.engines_pref_auto_open),
                            desc = stringResource(R.string.engines_pref_auto_open_desc),
                            checked = preferences.autoOpenMixer,
                            onCheckedChange = onSetAutoOpenMixer
                        )
                        HorizontalDivider(color = StudioOutlineVariant)
                        PrefSwitch(
                            title = stringResource(R.string.engines_pref_default_norm),
                            desc = stringResource(R.string.engines_pref_default_norm_desc),
                            checked = preferences.defaultNormalize,
                            onCheckedChange = onSetDefaultNormalize
                        )
                        HorizontalDivider(color = StudioOutlineVariant)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.engines_pref_default_fft),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1024, 2048, 4096).forEach { fft ->
                                    FilterChip(
                                        selected = preferences.defaultFftSize == fft,
                                        onClick = { onSetDefaultFftSize(fft) },
                                        label = { Text("$fft pt") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                            selectedLabelColor = SignalCyan
                                        )
                                    )
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.engines_pref_default_format),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutputFormat.entries.forEach { fmt ->
                                    FilterChip(
                                        selected = preferences.defaultOutputFormat == fmt,
                                        onClick = { onSetDefaultOutputFormat(fmt) },
                                        label = { Text(fmt.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SignalEmerald.copy(alpha = 0.2f),
                                            selectedLabelColor = SignalEmerald
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Local Cache Storage Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, StudioOutlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Storage, contentDescription = null, tint = SignalAmber)
                                Text(
                                    text = stringResource(R.string.engines_storage_header),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = formatFileSize(cacheSizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalAmber
                            )
                        }
                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            enabled = cacheSizeBytes > 0L,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("clear_cache_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SignalCoral.copy(alpha = if (cacheSizeBytes > 0L) 0.6f else 0.2f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalCoral)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.engines_clear_cache))
                        }
                    }
                }
            }

            // Catalog Header + Add/Import actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "UVR5 Model Registry (${filteredModels.size}/${allModels.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenAddCustomDialog,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("engines_add_custom_button"),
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
                                .testTag("engines_import_model_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import .onnx/.pth", maxLines = 1)
                        }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search all models…") },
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
                            .testTag("engines_search_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "All",
                            "Favorites",
                            ModelArchitecture.MDX_NET.label,
                            ModelArchitecture.ROFORMER.label,
                            ModelArchitecture.DEMUCS.label,
                            ModelArchitecture.VR_ARCH.label,
                            ModelArchitecture.ENSEMBLE.label,
                            ModelArchitecture.CUSTOM.label
                        ).forEach { tab ->
                            FilterChip(
                                selected = archFilter == tab,
                                onClick = { archFilter = tab },
                                label = { Text(tab) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SignalCyan.copy(alpha = 0.18f),
                                    selectedLabelColor = SignalCyan
                                )
                            )
                        }
                    }
                }
            }

            items(filteredModels, key = { it.id }) { model ->
                CompactModelRow(
                    model = model,
                    selected = selectedModel.id == model.id,
                    isFavorite = favoriteModelIds.contains(model.id),
                    onSelect = { onSelectModel(model) },
                    onToggleFavorite = { onToggleFavorite(model.id) },
                    onDelete = if (model.isCustom) ({ onDeleteCustomModel(model.id) }) else null
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.engines_clear_confirm_title)) },
            text = { Text(stringResource(R.string.engines_clear_confirm_body, formatFileSize(cacheSizeBytes))) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearCache()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = SignalCoral)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PrefSwitch(
    title: String,
    desc: String,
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
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = StudioTextMuted
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
