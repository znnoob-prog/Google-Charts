package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemeMode
import com.example.ui.theme.ExtractedThemePalette
import com.example.ui.theme.ThemeAccent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "google_charts_prefs")

data class UserPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeAccent: ThemeAccent = ThemeAccent.DYNAMIC,
    val extractedPalette: ExtractedThemePalette? = null,
    val lastSpreadsheetId: String? = null,
    val lastSpreadsheetName: String? = null,
    val lastTabName: String? = null,
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_ACCENT = stringPreferencesKey("theme_accent")
        val EXT_LABEL = stringPreferencesKey("ext_palette_label")
        val EXT_SEED = stringPreferencesKey("ext_palette_seed")
        val EXT_SEC = stringPreferencesKey("ext_palette_sec")
        val EXT_TER = stringPreferencesKey("ext_palette_ter")
        val EXT_SERIES = stringPreferencesKey("ext_palette_series")
        val LAST_SHEET_ID = stringPreferencesKey("last_sheet_id")
        val LAST_SHEET_NAME = stringPreferencesKey("last_sheet_name")
        val LAST_TAB_NAME = stringPreferencesKey("last_tab_name")
    }

    val prefs: Flow<UserPrefs> = context.dataStore.data.map { p ->
        val seedStr = p[Keys.EXT_SEED]
        val extracted = if (seedStr != null) {
            runCatching {
                val series = p[Keys.EXT_SERIES]
                    ?.split(",")
                    ?.mapNotNull { it.toLongOrNull() }
                    ?.takeIf { it.isNotEmpty() }
                    ?: listOf(seedStr.toLong())
                ExtractedThemePalette(
                    sourceLabel = p[Keys.EXT_LABEL] ?: "Extracted",
                    seedColorHex = seedStr.toLong(),
                    secondarySeedHex = p[Keys.EXT_SEC]?.toLongOrNull() ?: seedStr.toLong(),
                    tertiarySeedHex = p[Keys.EXT_TER]?.toLongOrNull() ?: seedStr.toLong(),
                    chartColors = series,
                )
            }.getOrNull()
        } else null

        UserPrefs(
            themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            themeAccent = p[Keys.THEME_ACCENT]?.let { runCatching { ThemeAccent.valueOf(it) }.getOrNull() } ?: ThemeAccent.DYNAMIC,
            extractedPalette = extracted,
            lastSpreadsheetId = p[Keys.LAST_SHEET_ID],
            lastSpreadsheetName = p[Keys.LAST_SHEET_NAME],
            lastTabName = p[Keys.LAST_TAB_NAME],
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setThemeAccent(accent: ThemeAccent) {
        context.dataStore.edit { it[Keys.THEME_ACCENT] = accent.name }
    }

    suspend fun saveExtractedPalette(palette: ExtractedThemePalette) {
        context.dataStore.edit {
            it[Keys.THEME_ACCENT] = ThemeAccent.EXTRACTED.name
            it[Keys.EXT_LABEL] = palette.sourceLabel
            it[Keys.EXT_SEED] = palette.seedColorHex.toString()
            it[Keys.EXT_SEC] = palette.secondarySeedHex.toString()
            it[Keys.EXT_TER] = palette.tertiarySeedHex.toString()
            it[Keys.EXT_SERIES] = palette.chartColors.joinToString(",")
        }
    }

    suspend fun saveLastSpreadsheet(id: String, name: String, tab: String?) {
        context.dataStore.edit {
            it[Keys.LAST_SHEET_ID] = id
            it[Keys.LAST_SHEET_NAME] = name
            if (tab != null) it[Keys.LAST_TAB_NAME] = tab
        }
    }
}
