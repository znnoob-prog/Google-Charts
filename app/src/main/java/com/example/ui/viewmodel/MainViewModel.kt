package com.example.ui.viewmodel

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChartDataFormatter
import com.example.data.export.ExportHelper
import com.example.data.local.AppDatabase
import com.example.data.local.ChartLocalRepository
import com.example.data.local.PreferencesManager
import com.example.data.local.UserPrefs
import com.example.data.sheets.SheetsRepository
import com.example.data.sheets.SpreadsheetDetail
import com.example.model.AppTab
import com.example.model.ChartCategory
import com.example.model.ChartConfig
import com.example.model.ChartDataTable
import com.example.model.ChartDocument
import com.example.model.ChartType
import com.example.model.EmbeddedSheetChart
import com.example.model.ExportFormat
import com.example.model.LegendFormat
import com.example.model.LegendPosition
import com.example.model.SeriesGeneratorPreset
import com.example.model.SeriesStyle
import com.example.model.ShapedAreaMode
import com.example.model.SpreadsheetSummary
import com.example.model.ThemeMode
import com.example.ui.theme.DynamicPaletteExtractor
import com.example.ui.theme.ExtractedThemePalette
import com.example.ui.theme.ThemeAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class SheetsUiState(
    val accessToken: String? = null,
    val accountEmail: String? = null,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val spreadsheets: List<SpreadsheetSummary> = emptyList(),
    val selectedDetail: SpreadsheetDetail? = null,
    val selectedTabName: String? = null,
    val rangeInput: String = "A1:F30",
    val publicUrlInput: String = "",
    val previewTable: ChartDataTable? = null,
    val previewSourceLabel: String? = null,
)

data class MainUiState(
    val currentTab: AppTab = AppTab.GALLERY,
    val charts: List<ChartDocument> = emptyList(),
    val activeChart: ChartDocument = ChartDataFormatter.createStarterLibrary().first(),
    val searchQuery: String = "",
    val selectedCategory: ChartCategory = ChartCategory.ALL,
    val userPrefs: UserPrefs = UserPrefs(),
    val sheets: SheetsUiState = SheetsUiState(),
    val selectedExportFormat: ExportFormat = ExportFormat.PNG,
    val exportScale: Int = 2,
    val exportTransparentBg: Boolean = false,
    val exportIncludePdfTable: Boolean = true,
    val exportUseDarkBg: Boolean = false,
    val isExportBusy: Boolean = false,
    val fullscreenChart: ChartDocument? = null,
    val showSettingsSheet: Boolean = false,
    val snackbarMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val localRepo = ChartLocalRepository(db.chartDao())
    private val prefsManager = PreferencesManager(application)
    val sheetsRepository = SheetsRepository()

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            if (localRepo.count() == 0) {
                val starters = ChartDataFormatter.createStarterLibrary()
                localRepo.saveAll(starters)
            }
            localRepo.charts.collect { list ->
                _uiState.update { state ->
                    val currentActiveExists = list.any { it.id == state.activeChart.id }
                    state.copy(
                        charts = list,
                        activeChart = if (currentActiveExists) state.activeChart else (list.firstOrNull() ?: state.activeChart),
                    )
                }
            }
        }
        viewModelScope.launch {
            prefsManager.prefs.collect { p ->
                _uiState.update { it.copy(userPrefs = p) }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun updateSearch(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectCategory(category: ChartCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun setFullscreenChart(doc: ChartDocument?) {
        _uiState.update { it.copy(fullscreenChart = doc) }
    }

    fun setShowSettingsSheet(show: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = show) }
    }

    // --- Chart CRUD & Live Editing ---

    fun openChartInStudio(doc: ChartDocument) {
        _uiState.update { it.copy(activeChart = doc, currentTab = AppTab.STUDIO) }
    }

    fun createNewChart(type: ChartType = ChartType.COLUMN) {
        val newDoc = ChartDataFormatter.createNewChart(type, "New ${type.displayName}")
        _uiState.update { it.copy(activeChart = newDoc, currentTab = AppTab.STUDIO) }
        persistChart(newDoc)
        showMessage("Created ${type.displayName}")
    }

    fun duplicateChart(doc: ChartDocument) {
        val copy = doc.copy(
            id = UUID.randomUUID().toString(),
            config = doc.config.copy(title = "${doc.config.title} (Copy)"),
            embeddedChartId = null,
            updatedAtMillis = System.currentTimeMillis(),
        )
        persistChart(copy)
        showMessage("Duplicated chart")
    }

    fun deleteChart(doc: ChartDocument) {
        viewModelScope.launch {
            localRepo.delete(doc.id)
            showMessage("Deleted \"${doc.config.title}\"")
        }
    }

    fun saveActiveChart() {
        val updated = _uiState.value.activeChart.copy(updatedAtMillis = System.currentTimeMillis())
        _uiState.update { it.copy(activeChart = updated) }
        persistChart(updated)
        showMessage("Saved \"${updated.config.title}\"")
    }

    fun changeActiveChartType(newType: ChartType) {
        updateActiveChart { doc ->
            val adaptedData = ChartDataFormatter.adaptDataForType(doc.data, newType, doc.chartType)
            val syncedStyles = ChartDataFormatter.syncSeriesStyles(
                newType, adaptedData, emptyList(), newType.defaultPalette,
            )
            doc.copy(
                chartType = newType,
                data = adaptedData,
                config = doc.config.copy(
                    seriesStyles = syncedStyles,
                    showTrendline = if (newType == ChartType.SCATTER) true else doc.config.showTrendline,
                    legendPosition = if (newType == ChartType.PIE || newType == ChartType.DONUT || newType == ChartType.PIE_3D) {
                        if (doc.config.legendPosition == LegendPosition.BOTTOM) LegendPosition.RIGHT else doc.config.legendPosition
                    } else doc.config.legendPosition,
                ),
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
    }

    fun updateActiveConfig(transform: (ChartConfig) -> ChartConfig) {
        updateActiveChart { doc ->
            doc.copy(config = transform(doc.config), updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun applyPaletteToActiveChart(name: String, colors: List<Long>) {
        updateActiveChart { doc ->
            val styles = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, doc.data,
                emptyList(), colors,
            )
            doc.copy(
                config = doc.config.copy(paletteName = name, seriesStyles = styles),
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
        showMessage("Applied $name palette")
    }

    fun updateSeriesColor(seriesIndex: Int, colorHex: Long) {
        updateActiveChart { doc ->
            val synced = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, doc.data, doc.config.seriesStyles, doc.chartType.defaultPalette,
            ).toMutableList()
            if (seriesIndex in synced.indices) {
                synced[seriesIndex] = synced[seriesIndex].copy(colorHex = colorHex)
            }
            doc.copy(config = doc.config.copy(seriesStyles = synced), updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun toggleComboSeriesAsLine(seriesIndex: Int) {
        updateActiveChart { doc ->
            val synced = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, doc.data, doc.config.seriesStyles, doc.chartType.defaultPalette,
            ).toMutableList()
            if (seriesIndex in synced.indices) {
                synced[seriesIndex] = synced[seriesIndex].copy(isLineInCombo = !synced[seriesIndex].isLineInCombo)
            }
            doc.copy(config = doc.config.copy(seriesStyles = synced), updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun updateCell(rowIndex: Int, colIndex: Int, value: String) {
        updateActiveChart { doc ->
            val rows = doc.data.rows.toMutableList()
            if (rowIndex in rows.indices) {
                val r = rows[rowIndex].toMutableList()
                if (colIndex in r.indices) r[colIndex] = value
                rows[rowIndex] = r
            }
            val newTable = doc.data.copy(rows = rows)
            val synced = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, newTable, doc.config.seriesStyles, doc.chartType.defaultPalette,
            )
            doc.copy(data = newTable, config = doc.config.copy(seriesStyles = synced), updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun updateHeader(colIndex: Int, title: String) {
        updateActiveChart { doc ->
            val headers = doc.data.headers.toMutableList()
            if (colIndex in headers.indices) headers[colIndex] = title
            val newTable = doc.data.copy(headers = headers)
            val synced = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, newTable, doc.config.seriesStyles, doc.chartType.defaultPalette,
            )
            doc.copy(data = newTable, config = doc.config.copy(seriesStyles = synced), updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun addRow() {
        updateActiveChart { doc ->
            val width = doc.data.columnCount().coerceAtLeast(2)
            val nextIdx = doc.data.rowCount() + 1
            val newRow = (0 until width).map { c ->
                if (c == 0) "Row $nextIdx" else (30 + (nextIdx * 7 + c * 11) % 60).toString()
            }
            val newTable = doc.data.copy(rows = doc.data.rows + listOf(newRow))
            doc.copy(data = newTable, updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun removeRow(index: Int) {
        updateActiveChart { doc ->
            if (doc.data.rows.size <= 1) return@updateActiveChart doc
            val rows = doc.data.rows.toMutableList().apply { if (index in indices) removeAt(index) }
            doc.copy(data = doc.data.copy(rows = rows), updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun addSeriesColumn() {
        updateActiveChart { doc ->
            val newIdx = doc.data.headers.size
            val newHeaders = doc.data.headers + "Series $newIdx"
            val newRows = doc.data.rows.mapIndexed { r, row ->
                row + (25 + (r * 9 + newIdx * 13) % 65).toString()
            }
            val newTable = ChartDataTable(newHeaders, newRows)
            val synced = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, newTable, doc.config.seriesStyles, doc.chartType.defaultPalette,
            )
            doc.copy(data = newTable, config = doc.config.copy(seriesStyles = synced), updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun removeLastSeriesColumn() {
        updateActiveChart { doc ->
            if (doc.data.headers.size <= 2) return@updateActiveChart doc
            val newHeaders = doc.data.headers.dropLast(1)
            val newRows = doc.data.rows.map { it.dropLast(1) }
            val newTable = ChartDataTable(newHeaders, newRows)
            val synced = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, newTable, doc.config.seriesStyles, doc.chartType.defaultPalette,
            )
            doc.copy(data = newTable, config = doc.config.copy(seriesStyles = synced), updatedAtMillis = System.currentTimeMillis())
        }
    }

    fun generateSeries(preset: SeriesGeneratorPreset) {
        updateActiveChart { doc ->
            val newTable = ChartDataFormatter.generatePreset(preset, doc.chartType)
            val synced = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, newTable, emptyList(), doc.chartType.defaultPalette,
            )
            doc.copy(
                data = newTable,
                config = doc.config.copy(
                    seriesStyles = synced,
                    xAxisTitle = newTable.headers.firstOrNull().orEmpty(),
                ),
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
        showMessage("Generated ${preset.label} series")
    }

    fun importCsvIntoActiveChart(rawCsv: String) {
        val table = ChartDataFormatter.parseCsv(rawCsv)
        updateActiveChart { doc ->
            val synced = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, table, emptyList(), doc.chartType.defaultPalette,
            )
            doc.copy(data = table, config = doc.config.copy(seriesStyles = synced), updatedAtMillis = System.currentTimeMillis())
        }
        showMessage("Imported ${table.rowCount()} rows from CSV")
    }

    private fun updateActiveChart(transform: (ChartDocument) -> ChartDocument) {
        val next = transform(_uiState.value.activeChart)
        _uiState.update { it.copy(activeChart = next) }
        persistChart(next)
    }

    private fun persistChart(doc: ChartDocument) {
        viewModelScope.launch {
            localRepo.save(doc)
        }
    }

    // --- Material You Dynamic Theming Engine ---

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsManager.setThemeMode(mode) }
    }

    fun setThemeAccent(accent: ThemeAccent) {
        viewModelScope.launch { prefsManager.setThemeAccent(accent) }
    }

    fun extractPaletteFromPhoto(uri: Uri) {
        viewModelScope.launch {
            val palette = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream)
                            ?: error("Could not decode image")
                        val extracted = DynamicPaletteExtractor.extractFromBitmap(bmp, "Extracted photo")
                        bmp.recycle()
                        extracted
                    } ?: error("Unable to open photo")
                }.getOrNull()
            }
            if (palette != null) {
                prefsManager.saveExtractedPalette(palette)
                applyPaletteToActiveChart("Extracted", palette.chartColors)
                showMessage("Extracted Material You palette & applied across app")
            } else {
                showMessage("Couldn't extract colors from that image")
            }
        }
    }

    fun applySeedColorAsTheme(seedHex: Long, label: String) {
        viewModelScope.launch {
            val palette = DynamicPaletteExtractor.fromSeedColor(seedHex, label)
            prefsManager.saveExtractedPalette(palette)
            applyPaletteToActiveChart(label, palette.chartColors)
            showMessage("Applied $label dynamic theme")
        }
    }

    // --- Google Sheets Authentication & Data Fetching ---

    fun onGoogleAuthorized(accessToken: String, accountEmail: String? = null) {
        _uiState.update {
            it.copy(
                sheets = it.sheets.copy(
                    accessToken = accessToken,
                    accountEmail = accountEmail,
                    errorMessage = null,
                    statusMessage = "Connected to Google Sheets",
                ),
            )
        }
        refreshSpreadsheets()
    }

    fun onGoogleAuthError(message: String) {
        _uiState.update {
            it.copy(sheets = it.sheets.copy(errorMessage = message, statusMessage = null, isLoading = false))
        }
    }

    fun disconnectSheets() {
        _uiState.update {
            it.copy(
                sheets = SheetsUiState(statusMessage = "Disconnected from Google Sheets"),
            )
        }
    }

    fun updatePublicUrlInput(value: String) {
        _uiState.update { it.copy(sheets = it.sheets.copy(publicUrlInput = value, errorMessage = null)) }
    }

    fun updateRangeInput(value: String) {
        _uiState.update { it.copy(sheets = it.sheets.copy(rangeInput = value)) }
    }

    fun refreshSpreadsheets() {
        val token = _uiState.value.sheets.accessToken ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(sheets = it.sheets.copy(isLoading = true, errorMessage = null)) }
            sheetsRepository.listSpreadsheets(token)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            sheets = it.sheets.copy(
                                isLoading = false,
                                spreadsheets = list,
                                statusMessage = "Found ${list.size} spreadsheet${if (list.size == 1) "" else "s"}",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            sheets = it.sheets.copy(
                                isLoading = false,
                                errorMessage = err.message ?: "Failed to list Google Sheets",
                            ),
                        )
                    }
                }
        }
    }

    fun openSpreadsheet(spreadsheetIdOrUrl: String) {
        val token = _uiState.value.sheets.accessToken
        if (token == null) {
            fetchPublicSheet(spreadsheetIdOrUrl)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(sheets = it.sheets.copy(isLoading = true, errorMessage = null)) }
            sheetsRepository.getSpreadsheetDetail(token, spreadsheetIdOrUrl)
                .onSuccess { detail ->
                    val firstTab = detail.tabs.firstOrNull()?.title
                    prefsManager.saveLastSpreadsheet(detail.id, detail.title, firstTab)
                    _uiState.update {
                        it.copy(
                            sheets = it.sheets.copy(
                                isLoading = false,
                                selectedDetail = detail,
                                selectedTabName = firstTab,
                                statusMessage = "Loaded \"${detail.title}\" (${detail.tabs.size} tabs, ${detail.charts.size} charts)",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            sheets = it.sheets.copy(
                                isLoading = false,
                                errorMessage = err.message ?: "Unable to open spreadsheet",
                            ),
                        )
                    }
                }
        }
    }

    fun selectSheetTab(tabName: String) {
        _uiState.update { it.copy(sheets = it.sheets.copy(selectedTabName = tabName)) }
    }

    fun fetchSelectedRangePreview() {
        val s = _uiState.value.sheets
        val token = s.accessToken
        val detail = s.selectedDetail ?: return
        val tab = s.selectedTabName ?: detail.tabs.firstOrNull()?.title ?: return
        val fullRange = "'$tab'!${s.rangeInput.ifBlank { "A1:F30" }}"
        if (token == null) return

        viewModelScope.launch {
            _uiState.update { it.copy(sheets = it.sheets.copy(isLoading = true, errorMessage = null)) }
            sheetsRepository.readRange(token, detail.id, fullRange)
                .onSuccess { table ->
                    _uiState.update {
                        it.copy(
                            sheets = it.sheets.copy(
                                isLoading = false,
                                previewTable = table,
                                previewSourceLabel = "${detail.title} · $fullRange",
                                statusMessage = "Loaded ${table.rowCount()} rows × ${table.columnCount()} columns",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            sheets = it.sheets.copy(
                                isLoading = false,
                                errorMessage = err.message ?: "Failed to read range",
                            ),
                        )
                    }
                }
        }
    }

    fun fetchPublicSheet(urlOrId: String, tabName: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(sheets = it.sheets.copy(isLoading = true, errorMessage = null)) }
            sheetsRepository.readPublicSheet(urlOrId, tabName)
                .onSuccess { (id, table) ->
                    _uiState.update {
                        it.copy(
                            sheets = it.sheets.copy(
                                isLoading = false,
                                previewTable = table,
                                previewSourceLabel = "Google Sheet ($id)",
                                statusMessage = "Imported ${table.rowCount()} rows from public sheet",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            sheets = it.sheets.copy(
                                isLoading = false,
                                errorMessage = err.message ?: "Could not fetch public sheet",
                            ),
                        )
                    }
                }
        }
    }

    fun applyPreviewTableToStudio() {
        val preview = _uiState.value.sheets.previewTable ?: return
        val source = _uiState.value.sheets.previewSourceLabel ?: "Google Sheets"
        val detail = _uiState.value.sheets.selectedDetail
        val tab = _uiState.value.sheets.selectedTabName
        updateActiveChart { doc ->
            val synced = ChartDataFormatter.syncSeriesStyles(
                doc.chartType, preview, emptyList(), doc.chartType.defaultPalette,
            )
            doc.copy(
                data = preview,
                config = doc.config.copy(
                    subtitle = "Imported from $source",
                    xAxisTitle = preview.headers.firstOrNull().orEmpty(),
                    seriesStyles = synced,
                ),
                spreadsheetId = detail?.id ?: doc.spreadsheetId,
                spreadsheetName = detail?.title ?: doc.spreadsheetName,
                sheetTabName = tab ?: doc.sheetTabName,
                updatedAtMillis = System.currentTimeMillis(),
            )
        }
        _uiState.update { it.copy(currentTab = AppTab.STUDIO) }
        showMessage("Loaded ${preview.rowCount()} rows into Studio")
    }

    fun importEmbeddedSheetChart(embedded: EmbeddedSheetChart) {
        val s = _uiState.value.sheets
        val token = s.accessToken ?: return
        val detail = s.selectedDetail ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(sheets = it.sheets.copy(isLoading = true, errorMessage = null)) }
            sheetsRepository.importEmbeddedChart(token, detail, embedded)
                .onSuccess { doc ->
                    persistChart(doc)
                    _uiState.update {
                        it.copy(
                            activeChart = doc,
                            currentTab = AppTab.STUDIO,
                            sheets = it.sheets.copy(isLoading = false, statusMessage = "Opened \"${doc.config.title}\""),
                        )
                    }
                    showMessage("Imported \"${embedded.title}\" from Google Sheets")
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            sheets = it.sheets.copy(isLoading = false, errorMessage = err.message ?: "Import failed"),
                        )
                    }
                }
        }
    }

    fun writeActiveChartToSelectedSheet() {
        val s = _uiState.value.sheets
        val token = s.accessToken
        val detail = s.selectedDetail
        val tabName = s.selectedTabName ?: detail?.tabs?.firstOrNull()?.title
        if (token == null) {
            selectTab(AppTab.SHEETS)
            showMessage("Connect your Google account in Sheets to write charts")
            return
        }
        if (detail == null || tabName == null) {
            selectTab(AppTab.SHEETS)
            showMessage("Select a spreadsheet first")
            return
        }
        val sheetId = detail.tabs.find { it.title == tabName }?.sheetId ?: 0
        viewModelScope.launch {
            _uiState.update { it.copy(sheets = it.sheets.copy(isLoading = true, errorMessage = null)) }
            sheetsRepository.writeChartToSpreadsheet(
                accessToken = token,
                spreadsheetIdOrUrl = detail.id,
                tabName = tabName,
                sheetId = sheetId,
                document = _uiState.value.activeChart,
                spreadsheetName = detail.title,
            ).onSuccess { res ->
                updateActiveChart { doc ->
                    doc.copy(
                        spreadsheetId = res.spreadsheetId,
                        spreadsheetName = res.spreadsheetName,
                        sheetTabName = res.tabName,
                        embeddedChartId = res.chartId,
                    )
                }
                _uiState.update {
                    it.copy(sheets = it.sheets.copy(isLoading = false, statusMessage = res.message))
                }
                showMessage(res.message)
                openSpreadsheet(detail.id)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        sheets = it.sheets.copy(isLoading = false, errorMessage = err.message ?: "Write failed"),
                    )
                }
                showMessage("Sheets write failed: ${err.message}")
            }
        }
    }

    fun createNewGoogleSheet(title: String) {
        val token = _uiState.value.sheets.accessToken ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(sheets = it.sheets.copy(isLoading = true, errorMessage = null)) }
            sheetsRepository.createSpreadsheetWithChart(
                accessToken = token,
                document = _uiState.value.activeChart,
                spreadsheetTitle = title,
            ).onSuccess { res ->
                updateActiveChart { doc ->
                    doc.copy(
                        spreadsheetId = res.spreadsheetId,
                        spreadsheetName = res.spreadsheetName,
                        sheetTabName = res.tabName,
                        embeddedChartId = res.chartId,
                    )
                }
                _uiState.update {
                    it.copy(sheets = it.sheets.copy(isLoading = false, statusMessage = res.message))
                }
                showMessage(res.message)
                refreshSpreadsheets()
                openSpreadsheet(res.spreadsheetId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        sheets = it.sheets.copy(isLoading = false, errorMessage = err.message ?: "Create failed"),
                    )
                }
            }
        }
    }

    // --- Export Actions ---

    fun selectExportFormat(format: ExportFormat) {
        _uiState.update { it.copy(selectedExportFormat = format) }
    }

    fun setExportScale(scale: Int) {
        _uiState.update { it.copy(exportScale = scale.coerceIn(1, 3)) }
    }

    fun setExportTransparentBg(transparent: Boolean) {
        _uiState.update { it.copy(exportTransparentBg = transparent) }
    }

    fun setExportIncludePdfTable(include: Boolean) {
        _uiState.update { it.copy(exportIncludePdfTable = include) }
    }

    fun setExportUseDarkBg(dark: Boolean) {
        _uiState.update { it.copy(exportUseDarkBg = dark) }
    }

    fun currentExportBgHex(): Long =
        if (_uiState.value.exportUseDarkBg) 0xFF1D2024 else 0xFFFFFFFF

    fun shareCurrentExport() {
        val st = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isExportBusy = true) }
            val bytes = ExportHelper.buildBytes(
                document = st.activeChart,
                format = st.selectedExportFormat,
                sheetsRepository = sheetsRepository,
                scale = st.exportScale,
                transparentBg = st.exportTransparentBg,
                includePdfTable = st.exportIncludePdfTable,
                bgColorHex = currentExportBgHex(),
            )
            ExportHelper.shareExport(getApplication(), st.activeChart, st.selectedExportFormat, bytes)
                .onFailure { showMessage("Share failed: ${it.message}") }
            _uiState.update { it.copy(isExportBusy = false) }
        }
    }

    fun saveExportToUri(uri: Uri) {
        val st = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isExportBusy = true) }
            val bytes = ExportHelper.buildBytes(
                document = st.activeChart,
                format = st.selectedExportFormat,
                sheetsRepository = sheetsRepository,
                scale = st.exportScale,
                transparentBg = st.exportTransparentBg,
                includePdfTable = st.exportIncludePdfTable,
                bgColorHex = currentExportBgHex(),
            )
            ExportHelper.writeToUri(getApplication(), uri, bytes)
                .onSuccess { showMessage("Saved ${st.selectedExportFormat.label} successfully") }
                .onFailure { showMessage("Save failed: ${it.message}") }
            _uiState.update { it.copy(isExportBusy = false) }
        }
    }

    fun copyCurrentExportText() {
        val st = _uiState.value
        val text = ExportHelper.buildTextPayload(
            document = st.activeChart,
            format = st.selectedExportFormat,
            sheetsRepository = sheetsRepository,
            transparentBg = st.exportTransparentBg,
            bgColorHex = currentExportBgHex(),
        )
        if (text.isNotBlank()) {
            ExportHelper.copyText(getApplication(), st.selectedExportFormat.label, text)
            showMessage("Copied ${st.selectedExportFormat.label} to clipboard")
        }
    }
}
