package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppTab
import com.example.model.ThemeMode
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.FullscreenChartDialog
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.SheetsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.ThemeEngineBottomSheet
import com.example.ui.theme.GoogleChartsTheme
import com.example.ui.viewmodel.MainViewModel

private data class NavDestination(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val Destinations = listOf(
    NavDestination(AppTab.GALLERY, Icons.Filled.GridView, Icons.Outlined.GridView),
    NavDestination(AppTab.STUDIO, Icons.Filled.BarChart, Icons.Outlined.BarChart),
    NavDestination(AppTab.SHEETS, Icons.Filled.TableChart, Icons.Outlined.TableChart),
    NavDestination(AppTab.EXPORT, Icons.Filled.FileUpload, Icons.Outlined.FileUpload),
)

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (state.userPrefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            GoogleChartsTheme(
                darkTheme = darkTheme,
                accent = state.userPrefs.themeAccent,
                extractedPalette = state.userPrefs.extractedPalette,
            ) {
                GoogleChartsApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun GoogleChartsApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    // Back gesture from secondary tabs returns to Charts Gallery
    BackHandler(enabled = state.currentTab != AppTab.GALLERY && state.fullscreenChart == null && !state.showSettingsSheet) {
        viewModel.selectTab(AppTab.GALLERY)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Destinations.forEach { dest ->
                            val selected = state.currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.tab.label,
                                    )
                                },
                                label = { Text(dest.tab.label) },
                                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        header = {
                            IconButton(
                                onClick = { viewModel.setShowSettingsSheet(true) },
                                modifier = Modifier.testTag("rail_theme_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.Palette,
                                    contentDescription = "Theme engine",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.weight(1f))
                        Destinations.forEach { dest ->
                            val selected = state.currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.tab.label,
                                    )
                                },
                                label = { Text(dest.tab.label) },
                                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}"),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = if (useRail) 960.dp else 640.dp)

                    AnimatedContent(
                        targetState = state.currentTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "main_tab_transition",
                    ) { tab ->
                        when (tab) {
                            AppTab.GALLERY -> GalleryScreen(
                                charts = state.charts,
                                searchQuery = state.searchQuery,
                                selectedCategory = state.selectedCategory,
                                isSheetsConnected = !state.sheets.accessToken.isNullOrBlank(),
                                sheetsAccountLabel = state.sheets.accountEmail ?: state.sheets.selectedDetail?.title,
                                onSearchChange = viewModel::updateSearch,
                                onCategorySelect = viewModel::selectCategory,
                                onChartClick = viewModel::openChartInStudio,
                                onChartDuplicate = viewModel::duplicateChart,
                                onChartDelete = viewModel::deleteChart,
                                onChartExport = { doc ->
                                    viewModel.openChartInStudio(doc)
                                    viewModel.selectTab(AppTab.EXPORT)
                                },
                                onNewChartClick = { viewModel.createNewChart() },
                                onOpenSheetsClick = { viewModel.selectTab(AppTab.SHEETS) },
                                onOpenThemeClick = { viewModel.setShowSettingsSheet(true) },
                                modifier = contentModifier,
                            )

                            AppTab.STUDIO -> StudioScreen(
                                document = state.activeChart,
                                onTypeChange = viewModel::changeActiveChartType,
                                onConfigUpdate = viewModel::updateActiveConfig,
                                onPaletteApply = viewModel::applyPaletteToActiveChart,
                                onSeriesColorChange = viewModel::updateSeriesColor,
                                onToggleComboLine = viewModel::toggleComboSeriesAsLine,
                                onCellEdit = viewModel::updateCell,
                                onHeaderEdit = viewModel::updateHeader,
                                onAddRow = viewModel::addRow,
                                onRemoveRow = viewModel::removeRow,
                                onAddSeries = viewModel::addSeriesColumn,
                                onRemoveSeries = viewModel::removeLastSeriesColumn,
                                onGeneratePreset = viewModel::generateSeries,
                                onImportCsv = viewModel::importCsvIntoActiveChart,
                                onSave = viewModel::saveActiveChart,
                                onPushToSheets = viewModel::writeActiveChartToSelectedSheet,
                                onExpandFullscreen = { viewModel.setFullscreenChart(state.activeChart) },
                                onOpenThemeSheet = { viewModel.setShowSettingsSheet(true) },
                                modifier = contentModifier,
                            )

                            AppTab.SHEETS -> SheetsScreen(
                                state = state.sheets,
                                activeChart = state.activeChart,
                                onGoogleAuthorized = viewModel::onGoogleAuthorized,
                                onGoogleAuthError = viewModel::onGoogleAuthError,
                                onDisconnect = viewModel::disconnectSheets,
                                onRefreshSpreadsheets = viewModel::refreshSpreadsheets,
                                onOpenSpreadsheet = viewModel::openSpreadsheet,
                                onSelectTab = viewModel::selectSheetTab,
                                onRangeChange = viewModel::updateRangeInput,
                                onFetchRange = viewModel::fetchSelectedRangePreview,
                                onPublicUrlChange = viewModel::updatePublicUrlInput,
                                onFetchPublicSheet = { url -> viewModel.fetchPublicSheet(url) },
                                onApplyPreviewToStudio = viewModel::applyPreviewTableToStudio,
                                onImportEmbeddedChart = viewModel::importEmbeddedSheetChart,
                                onWriteChartToSheet = viewModel::writeActiveChartToSelectedSheet,
                                onCreateNewSheet = viewModel::createNewGoogleSheet,
                                modifier = contentModifier,
                            )

                            AppTab.EXPORT -> ExportScreen(
                                document = state.activeChart,
                                selectedFormat = state.selectedExportFormat,
                                scale = state.exportScale,
                                transparentBg = state.exportTransparentBg,
                                includePdfTable = state.exportIncludePdfTable,
                                useDarkBg = state.exportUseDarkBg,
                                isBusy = state.isExportBusy,
                                sheetsRepository = viewModel.sheetsRepository,
                                onFormatSelect = viewModel::selectExportFormat,
                                onScaleChange = viewModel::setExportScale,
                                onTransparentBgChange = viewModel::setExportTransparentBg,
                                onIncludePdfTableChange = viewModel::setExportIncludePdfTable,
                                onUseDarkBgChange = viewModel::setExportUseDarkBg,
                                onShare = viewModel::shareCurrentExport,
                                onSaveToUri = viewModel::saveExportToUri,
                                onCopyText = viewModel::copyCurrentExportText,
                                modifier = contentModifier,
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.showSettingsSheet) {
        ThemeEngineBottomSheet(
            currentMode = state.userPrefs.themeMode,
            currentAccent = state.userPrefs.themeAccent,
            extractedPalette = state.userPrefs.extractedPalette,
            onModeChange = viewModel::setThemeMode,
            onAccentChange = viewModel::setThemeAccent,
            onExtractPhoto = viewModel::extractPaletteFromPhoto,
            onApplySeedTheme = viewModel::applySeedColorAsTheme,
            onApplyPaletteToActiveChart = viewModel::applyPaletteToActiveChart,
            onDismiss = { viewModel.setShowSettingsSheet(false) },
        )
    }

    state.fullscreenChart?.let { doc ->
        FullscreenChartDialog(
            doc = doc,
            onExport = {
                viewModel.setFullscreenChart(null)
                viewModel.selectTab(AppTab.EXPORT)
            },
            onDismiss = { viewModel.setFullscreenChart(null) },
        )
    }
}
