package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.ExportHelper
import com.example.data.sheets.SheetsRepository
import com.example.model.ChartDocument
import com.example.model.ExportFormat
import com.example.ui.charts.InteractiveChartView

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportScreen(
    document: ChartDocument,
    selectedFormat: ExportFormat,
    scale: Int,
    transparentBg: Boolean,
    includePdfTable: Boolean,
    useDarkBg: Boolean,
    isBusy: Boolean,
    sheetsRepository: SheetsRepository,
    onFormatSelect: (ExportFormat) -> Unit,
    onScaleChange: (Int) -> Unit,
    onTransparentBgChange: (Boolean) -> Unit,
    onIncludePdfTableChange: (Boolean) -> Unit,
    onUseDarkBgChange: (Boolean) -> Unit,
    onShare: () -> Unit,
    onSaveToUri: (android.net.Uri) -> Unit,
    onCopyText: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgHex = if (useDarkBg) 0xFF1D2024 else 0xFFFFFFFF

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(selectedFormat.mimeType),
    ) { uri ->
        if (uri != null) onSaveToUri(uri)
    }

    val textPreview = remember(document, selectedFormat, transparentBg, useDarkBg) {
        if (!selectedFormat.isBinary) {
            ExportHelper.buildTextPayload(
                document = document,
                format = selectedFormat,
                sheetsRepository = sheetsRepository,
                transparentBg = transparentBg,
                bgColorHex = bgHex,
            ).take(2200)
        } else ""
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(
                "Export Chart",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "${document.config.title} · ${document.chartType.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Format Selector Pills (ALL 7 Formats)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ExportFormat.entries.forEach { fmt ->
                FilterChip(
                    selected = fmt == selectedFormat,
                    onClick = { onFormatSelect(fmt) },
                    label = { Text(fmt.label, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("export_format_${fmt.name.lowercase()}"),
                )
            }
        }

        Text(
            selectedFormat.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )

        // Live Preview (Visual Chart or Code Markup)
        ElevatedCard(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = if (selectedFormat.isBinary || selectedFormat == ExportFormat.SVG || selectedFormat == ExportFormat.HTML) {
                    Color(bgHex)
                } else MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (selectedFormat.isBinary) {
                Box(modifier = Modifier.padding(14.dp)) {
                    val previewDoc = remember(document, useDarkBg) {
                        document.copy(config = document.config.copy(backgroundColorHex = bgHex))
                    }
                    InteractiveChartView(
                        document = previewDoc,
                        chartHeight = 220.dp,
                        animateKey = selectedFormat,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "${selectedFormat.label} preview (${ExportHelper.suggestedFileName(document, selectedFormat)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (useDarkBg && (selectedFormat == ExportFormat.SVG || selectedFormat == ExportFormat.HTML))
                            Color(0xFFC4C7C5) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Text(
                            text = textPreview,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Format-Specific Options Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Export options", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (selectedFormat == ExportFormat.PNG || selectedFormat == ExportFormat.JPG) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Resolution (${720 * scale}×${480 * scale})", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2, 3).forEach { s ->
                                FilterChip(
                                    selected = scale == s,
                                    onClick = { onScaleChange(s) },
                                    label = { Text("${s}×") },
                                )
                            }
                        }
                    }
                }
                if (selectedFormat == ExportFormat.PNG || selectedFormat == ExportFormat.SVG) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Transparent background", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = transparentBg, onCheckedChange = onTransparentBgChange)
                    }
                }
                if (selectedFormat != ExportFormat.CSV && selectedFormat != ExportFormat.JSON) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Dark surface theme", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = useDarkBg, onCheckedChange = onUseDarkBgChange)
                    }
                }
                if (selectedFormat == ExportFormat.PDF) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Include formatted data table", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = includePdfTable, onCheckedChange = onIncludePdfTableChange)
                    }
                }
            }
        }

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { saveLauncher.launch(ExportHelper.suggestedFileName(document, selectedFormat)) },
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_save_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Download, null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("Save ${selectedFormat.label}")
            }
            OutlinedButton(
                onClick = onShare,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_share_button"),
            ) {
                Icon(Icons.Outlined.Share, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Share")
            }
        }

        if (!selectedFormat.isBinary) {
            OutlinedButton(
                onClick = onCopyText,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_copy_button"),
            ) {
                Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Copy ${selectedFormat.label} to Clipboard")
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
