package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ChartDocument
import com.example.model.SeriesGeneratorPreset
import com.example.model.ThemeMode
import com.example.ui.charts.InteractiveChartView
import com.example.ui.theme.ChartPalettes
import com.example.ui.theme.ExtractedThemePalette
import com.example.ui.theme.LocalExtractedPalette
import com.example.ui.theme.ThemeAccent

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeEngineBottomSheet(
    currentMode: ThemeMode,
    currentAccent: ThemeAccent,
    extractedPalette: ExtractedThemePalette?,
    onModeChange: (ThemeMode) -> Unit,
    onAccentChange: (ThemeAccent) -> Unit,
    onExtractPhoto: (Uri) -> Unit,
    onApplySeedTheme: (Long, String) -> Unit,
    onApplyPaletteToActiveChart: (String, List<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    val activePalette = LocalExtractedPalette.current
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onExtractPhoto(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        "Material You Theme Engine",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Extract palettes and apply across charts, buttons & navigation",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Live extracted palette swatch preview
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "Active Tonal Palette (${activePalette?.sourceLabel ?: currentAccent.label})",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SwatchPill("Primary", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        SwatchPill("Secondary", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                        SwatchPill("Tertiary", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                        SwatchPill("Container", MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (activePalette?.chartColors ?: ChartPalettes.GoogleClassic).take(8).forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex)),
                            )
                        }
                    }
                }
            }

            // Zero-permission Photo Picker extraction
            Button(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("extract_photo_palette_button"),
            ) {
                Icon(Icons.Outlined.Image, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Extract palette from a photo")
            }

            if (extractedPalette != null) {
                OutlinedButton(
                    onClick = { onApplyPaletteToActiveChart("Extracted", extractedPalette.chartColors) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Apply extracted colors to current chart")
                }
            }

            Text("Appearance mode", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == currentMode,
                        onClick = { onModeChange(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                    )
                }
            }

            Text("Accent source", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeAccent.entries.forEach { accent ->
                    if (accent == ThemeAccent.EXTRACTED && extractedPalette == null) return@forEach
                    FilterChip(
                        selected = accent == currentAccent,
                        onClick = { onAccentChange(accent) },
                        leadingIcon = if (accent.seedHex != null) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(accent.seedHex)),
                                )
                            }
                        } else null,
                        label = { Text(accent.label) },
                        modifier = Modifier.testTag("theme_accent_${accent.name.lowercase()}"),
                    )
                }
            }

            Text("Quick seed swatches", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val seeds = listOf(
                    "Cobalt" to 0xFF0B57D0L,
                    "Emerald" to 0xFF146C2EL,
                    "Teal" to 0xFF00796BL,
                    "Sunset" to 0xFFD93025L,
                    "Iris" to 0xFF6750A4L,
                    "Amber" to 0xFFE37400L,
                )
                seeds.forEach { (name, hex) ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .clickable { onApplySeedTheme(hex, name) }
                            .testTag("seed_swatch_${name.lowercase()}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SwatchPill(label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
fun FullscreenChartDialog(
    doc: ChartDocument,
    onExport: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        doc.chartType.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row {
                        IconButton(onClick = onExport) {
                            Icon(Icons.Outlined.FileUpload, contentDescription = "Export chart")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close fullscreen")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    InteractiveChartView(
                        document = doc,
                        chartHeight = 420.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tap or drag across the chart to inspect values.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
fun ColorPickerDialog(
    seriesName: String,
    currentColorHex: Long,
    onColorSelected: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val swatches = listOf(
        0xFF4285F4L, 0xFF0B57D0L, 0xFF1A73E8L, 0xFF24C1E0L,
        0xFF34A853L, 0xFF146C2EL, 0xFF00897BL, 0xFF66BB6AL,
        0xFFFBBC04L, 0xFFE37400L, 0xFFFA7B17L, 0xFFF9AB00L,
        0xFFEA4335L, 0xFFC5221FL, 0xFFB3261EL, 0xFFF538A0L,
        0xFF9334E6L, 0xFF6750A4L, 0xFF5C6BC0L, 0xFF5F6368L,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Color for \"$seriesName\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                swatches.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    ) {
                        row.forEach { hex ->
                            val selected = hex == currentColorHex
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape,
                                    )
                                    .clickable { onColorSelected(hex); onDismiss() },
                            ) {
                                if (selected) {
                                    Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun SeriesGeneratorDialog(
    onPickPreset: (SeriesGeneratorPreset) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate data series") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SeriesGeneratorPreset.entries.forEach { preset ->
                    Surface(
                        onClick = { onPickPreset(preset); onDismiss() },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(preset.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                preset.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun CsvPasteDialog(
    initialCsv: String,
    onImport: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initialCsv) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste CSV / TSV data") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                minLines = 6,
                maxLines = 12,
                textStyle = MaterialTheme.typography.labelSmall,
                placeholder = { Text("Month,Sales,Target\nJan,40,50\nFeb,55,52") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("csv_paste_input"),
            )
        },
        confirmButton = {
            Button(onClick = { onImport(text); onDismiss() }) { Text("Import") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
