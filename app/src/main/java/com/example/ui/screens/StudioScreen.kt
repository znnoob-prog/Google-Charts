package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChartDataFormatter
import com.example.model.ChartCategory
import com.example.model.ChartConfig
import com.example.model.ChartDocument
import com.example.model.ChartType
import com.example.model.LegendFormat
import com.example.model.LegendPosition
import com.example.model.SeriesGeneratorPreset
import com.example.model.ShapedAreaMode
import com.example.ui.charts.ChartMiniIcon
import com.example.ui.charts.InteractiveChartView
import com.example.ui.theme.ChartPalettes
import com.example.ui.theme.LocalExtractedPalette

@Composable
fun StudioScreen(
    document: ChartDocument,
    onTypeChange: (ChartType) -> Unit,
    onConfigUpdate: ((ChartConfig) -> ChartConfig) -> Unit,
    onPaletteApply: (String, List<Long>) -> Unit,
    onSeriesColorChange: (Int, Long) -> Unit,
    onToggleComboLine: (Int) -> Unit,
    onCellEdit: (Int, Int, String) -> Unit,
    onHeaderEdit: (Int, String) -> Unit,
    onAddRow: () -> Unit,
    onRemoveRow: (Int) -> Unit,
    onAddSeries: () -> Unit,
    onRemoveSeries: () -> Unit,
    onGeneratePreset: (SeriesGeneratorPreset) -> Unit,
    onImportCsv: (String) -> Unit,
    onSave: () -> Unit,
    onPushToSheets: () -> Unit,
    onExpandFullscreen: () -> Unit,
    onOpenThemeSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var colorPickerTarget by remember { mutableStateOf<Triple<Int, String, Long>?>(null) }
    var showGenerator by remember { mutableStateOf(false) }
    var showCsvDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Chart Studio",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    document.chartType.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row {
                IconButton(onClick = onOpenThemeSheet, modifier = Modifier.testTag("studio_theme_button")) {
                    Icon(Icons.Outlined.Palette, contentDescription = "Dynamic theme palette")
                }
                IconButton(onClick = onPushToSheets, modifier = Modifier.testTag("studio_push_sheets_button")) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = "Write to Google Sheets")
                }
                IconButton(onClick = onSave, modifier = Modifier.testTag("studio_save_button")) {
                    Icon(Icons.Outlined.Save, contentDescription = "Save chart")
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Live Interactive Preview Card
        ElevatedCard(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            ),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(modifier = Modifier.padding(14.dp)) {
                InteractiveChartView(
                    document = document,
                    chartHeight = 236.dp,
                    animateKey = document.chartType,
                    modifier = Modifier.fillMaxWidth(),
                )
                IconButton(
                    onClick = onExpandFullscreen,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("studio_fullscreen_button"),
                ) {
                    Icon(
                        Icons.Outlined.Fullscreen,
                        contentDescription = "Expand fullscreen",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Inspector Tabs
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.clip(RoundedCornerShape(16.dp)),
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Type") },
                icon = { Icon(Icons.Outlined.BarChart, null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("studio_tab_type"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Style") },
                icon = { Icon(Icons.Outlined.Tune, null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("studio_tab_style"),
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Data") },
                icon = { Icon(Icons.Outlined.TableChart, null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("studio_tab_data"),
            )
        }

        Spacer(Modifier.height(14.dp))

        AnimatedContent(targetState = selectedTab, label = "studio_inspector_tab") { tab ->
            when (tab) {
                0 -> TypeSelectorPanel(
                    selectedType = document.chartType,
                    onTypeSelect = onTypeChange,
                )
                1 -> StyleCustomizationPanel(
                    document = document,
                    onConfigUpdate = onConfigUpdate,
                    onPaletteApply = onPaletteApply,
                    onOpenColorPicker = { idx, name, hex -> colorPickerTarget = Triple(idx, name, hex) },
                    onToggleComboLine = onToggleComboLine,
                )
                else -> DataEditorPanel(
                    document = document,
                    onCellEdit = onCellEdit,
                    onHeaderEdit = onHeaderEdit,
                    onAddRow = onAddRow,
                    onRemoveRow = onRemoveRow,
                    onAddSeries = onAddSeries,
                    onRemoveSeries = onRemoveSeries,
                    onOpenGenerator = { showGenerator = true },
                    onOpenCsvPaste = { showCsvDialog = true },
                )
            }
        }

        Spacer(Modifier.height(28.dp))
    }

    colorPickerTarget?.let { (idx, name, hex) ->
        ColorPickerDialog(
            seriesName = name,
            currentColorHex = hex,
            onColorSelected = { onSeriesColorChange(idx, it) },
            onDismiss = { colorPickerTarget = null },
        )
    }

    if (showGenerator) {
        SeriesGeneratorDialog(
            onPickPreset = onGeneratePreset,
            onDismiss = { showGenerator = false },
        )
    }

    if (showCsvDialog) {
        CsvPasteDialog(
            initialCsv = ChartDataFormatter.toCsv(document.data),
            onImport = onImportCsv,
            onDismiss = { showCsvDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeSelectorPanel(
    selectedType: ChartType,
    onTypeSelect: (ChartType) -> Unit,
) {
    var category by remember { mutableStateOf(ChartCategory.ALL) }
    val types = remember(category) {
        ChartType.entries.filter { category == ChartCategory.ALL || it.category == category }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ChartCategory.entries) { cat ->
                FilterChip(
                    selected = cat == category,
                    onClick = { category = cat },
                    label = { Text(cat.label) },
                )
            }
        }

        Text(
            selectedType.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            types.chunked(3).forEach { rowTypes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowTypes.forEach { type ->
                        val active = type == selectedType
                        Surface(
                            onClick = { onTypeSelect(type) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = if (active) 4.dp else 1.dp,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(18.dp),
                                )
                                .testTag("pick_chart_type_${type.name.lowercase()}"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                            ) {
                                ChartMiniIcon(
                                    type = type,
                                    primaryColor = Color(type.defaultPalette.getOrElse(0) { 0xFF0B57D0 }),
                                    secondaryColor = Color(type.defaultPalette.getOrElse(1) { 0xFF34A853 }),
                                    tertiaryColor = Color(type.defaultPalette.getOrElse(2) { 0xFFEA4335 }),
                                    modifier = Modifier.size(44.dp),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = type.shortName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    repeat(3 - rowTypes.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleCustomizationPanel(
    document: ChartDocument,
    onConfigUpdate: ((ChartConfig) -> ChartConfig) -> Unit,
    onPaletteApply: (String, List<Long>) -> Unit,
    onOpenColorPicker: (Int, String, Long) -> Unit,
    onToggleComboLine: (Int) -> Unit,
) {
    val cfg = document.config
    val type = document.chartType
    val themePalette = LocalExtractedPalette.current

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Titles & Labels
        SectionCard("Titles & Axes") {
            OutlinedTextField(
                value = cfg.title,
                onValueChange = { v -> onConfigUpdate { it.copy(title = v) } },
                label = { Text("Chart title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chart_title_input"),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = cfg.subtitle,
                onValueChange = { v -> onConfigUpdate { it.copy(subtitle = v) } },
                label = { Text("Subtitle") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cfg.xAxisTitle,
                    onValueChange = { v -> onConfigUpdate { it.copy(xAxisTitle = v) } },
                    label = { Text("X-axis label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = cfg.yAxisTitle,
                    onValueChange = { v -> onConfigUpdate { it.copy(yAxisTitle = v) } },
                    label = { Text("Y-axis label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cfg.valuePrefix,
                    onValueChange = { v -> onConfigUpdate { it.copy(valuePrefix = v.take(3)) } },
                    label = { Text("Prefix ($)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = cfg.valueSuffix,
                    onValueChange = { v -> onConfigUpdate { it.copy(valueSuffix = v.take(3)) } },
                    label = { Text("Suffix (%)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Legend Position & Format
        SectionCard("Legend Format & Position") {
            Text("Position", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LegendPosition.entries.forEach { pos ->
                    FilterChip(
                        selected = cfg.legendPosition == pos,
                        onClick = { onConfigUpdate { it.copy(legendPosition = pos) } },
                        label = { Text(pos.label) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Label format", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LegendFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = cfg.legendFormat == fmt,
                        onClick = { onConfigUpdate { it.copy(legendFormat = fmt) } },
                        label = { Text(fmt.label) },
                    )
                }
            }
        }

        // Color Palettes & Per-Series Element Colors
        SectionCard("Element Colors & Dynamic Palettes") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (themePalette != null) {
                    item {
                        PaletteChip(
                            label = "Theme",
                            colors = themePalette.chartColors,
                            selected = cfg.paletteName == "Theme" || cfg.paletteName == "Extracted",
                            onClick = { onPaletteApply("Theme", themePalette.chartColors) },
                        )
                    }
                }
                items(ChartPalettes.AllNamed) { (name, colors) ->
                    PaletteChip(
                        label = name,
                        colors = colors,
                        selected = cfg.paletteName == name,
                        onClick = { onPaletteApply(name, colors) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val styles = remember(document) {
                ChartDataFormatter.syncSeriesStyles(type, document.data, cfg.seriesStyles, type.defaultPalette)
            }
            styles.forEachIndexed { idx, style ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenColorPicker(idx, style.name, style.colorHex) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(style.colorHex))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(style.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (type == ChartType.COMBO) {
                        FilterChip(
                            selected = style.isLineInCombo,
                            onClick = { onToggleComboLine(idx) },
                            label = { Text(if (style.isLineInCombo) "Line" else "Column") },
                        )
                    } else {
                        Text(
                            String.format("#%06X", style.colorHex and 0xFFFFFFL),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (idx != styles.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
        }

        // Visual Toggles & Type-Specific Geometry
        SectionCard("Visual Options") {
            SwitchRow("Gridlines", cfg.showGridLines) { v -> onConfigUpdate { it.copy(showGridLines = v) } }
            SwitchRow("Data labels", cfg.showDataLabels) { v -> onConfigUpdate { it.copy(showDataLabels = v) } }
            if (type in setOf(ChartType.LINE, ChartType.SMOOTH_LINE, ChartType.AREA, ChartType.STACKED_AREA)) {
                SwitchRow("Point markers", cfg.showMarkers) { v -> onConfigUpdate { it.copy(showMarkers = v) } }
            }
            if (type == ChartType.SCATTER) {
                SwitchRow("Linear trendline", cfg.showTrendline) { v -> onConfigUpdate { it.copy(showTrendline = v) } }
            }
            if (type in setOf(ChartType.STACKED_AREA, ChartType.STACKED_COLUMN, ChartType.STACKED_BAR)) {
                SwitchRow("100% normalized stack", cfg.normalizeStacked) { v -> onConfigUpdate { it.copy(normalizeStacked = v) } }
            }
            if (type == ChartType.SHAPED_AREA) {
                Spacer(Modifier.height(6.dp))
                Text("Shape mode", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShapedAreaMode.entries.forEach { m ->
                        FilterChip(
                            selected = cfg.shapedAreaMode == m,
                            onClick = { onConfigUpdate { it.copy(shapedAreaMode = m) } },
                            label = { Text(m.label) },
                        )
                    }
                }
            }
            if (type == ChartType.SMOOTH_LINE || type == ChartType.AREA || type == ChartType.STACKED_AREA) {
                SliderRow("Curve smoothing", cfg.smoothTension, 0.1f..0.75f, "${(cfg.smoothTension * 100).toInt()}%") { v ->
                    onConfigUpdate { it.copy(smoothTension = v) }
                }
            }
            if (type == ChartType.DONUT) {
                SliderRow("Donut hole ratio", cfg.donutHoleRatio, 0.32f..0.76f, "${(cfg.donutHoleRatio * 100).toInt()}%") { v ->
                    onConfigUpdate { it.copy(donutHoleRatio = v) }
                }
            }
            if (type == ChartType.HISTOGRAM) {
                SliderRow("Histogram bins", cfg.histogramBins.toFloat(), 3f..12f, "${cfg.histogramBins}") { v ->
                    onConfigUpdate { it.copy(histogramBins = v.toInt()) }
                }
            }
            if (type == ChartType.PIE_3D) {
                SliderRow("3D depth angle", cfg.pieDepth3D, 0.25f..0.85f, "${(cfg.pieDepth3D * 100).toInt()}%") { v ->
                    onConfigUpdate { it.copy(pieDepth3D = v) }
                }
            }
            if (type in setOf(ChartType.COLUMN, ChartType.STACKED_COLUMN, ChartType.BAR, ChartType.STACKED_BAR, ChartType.COMBO)) {
                SliderRow("Corner radius", cfg.cornerRadiusDp, 0f..16f, "${cfg.cornerRadiusDp.toInt()}dp") { v ->
                    onConfigUpdate { it.copy(cornerRadiusDp = v) }
                }
            }
        }
    }
}

@Composable
private fun DataEditorPanel(
    document: ChartDocument,
    onCellEdit: (Int, Int, String) -> Unit,
    onHeaderEdit: (Int, String) -> Unit,
    onAddRow: () -> Unit,
    onRemoveRow: (Int) -> Unit,
    onAddSeries: () -> Unit,
    onRemoveSeries: () -> Unit,
    onOpenGenerator: () -> Unit,
    onOpenCsvPaste: () -> Unit,
) {
    val data = document.data
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                AssistChip(
                    onClick = onOpenGenerator,
                    label = { Text("Generate series") },
                    leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("data_generate_series_button"),
                )
            }
            item {
                AssistChip(
                    onClick = onOpenCsvPaste,
                    label = { Text("Paste CSV") },
                    leadingIcon = { Icon(Icons.Outlined.ContentPaste, null, modifier = Modifier.size(16.dp)) },
                )
            }
            item {
                AssistChip(
                    onClick = onAddRow,
                    label = { Text("Row") },
                    leadingIcon = { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("data_add_row_button"),
                )
            }
            item {
                AssistChip(
                    onClick = onAddSeries,
                    label = { Text("Series") },
                    leadingIcon = { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp)) },
                )
            }
            if (data.columnCount() > 2) {
                item {
                    AssistChip(
                        onClick = onRemoveSeries,
                        label = { Text("Drop col") },
                        leadingIcon = { Icon(Icons.Outlined.Remove, null, modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Header row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    data.headers.forEachIndexed { colIdx, h ->
                        OutlinedTextField(
                            value = h,
                            onValueChange = { onHeaderEdit(colIdx, it) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.width(if (colIdx == 0) 118.dp else 94.dp),
                        )
                    }
                    Spacer(Modifier.width(48.dp))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Editable data rows
                data.rows.take(40).forEachIndexed { rIdx, row ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.forEachIndexed { cIdx, cell ->
                            OutlinedTextField(
                                value = cell,
                                onValueChange = { onCellEdit(rIdx, cIdx, it) },
                                singleLine = true,
                                textStyle = if (cIdx == 0) MaterialTheme.typography.bodyMedium
                                else MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(if (cIdx == 0) 118.dp else 94.dp),
                            )
                        }
                        IconButton(
                            onClick = { onRemoveRow(rIdx) },
                            enabled = data.rows.size > 1,
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete row",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                if (data.rows.size > 40) {
                    Text(
                        "Showing first 40 of ${data.rows.size} rows. Export CSV to view all.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.padding(top = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun PaletteChip(
    label: String,
    colors: List<Long>,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.border(
            width = if (selected) 2.dp else 0.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            shape = RoundedCornerShape(14.dp),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            colors.take(4).forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color(hex)),
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
