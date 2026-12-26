package com.example.data.sheets

import com.example.data.ChartDataFormatter
import com.example.model.ChartConfig
import com.example.model.ChartDataTable
import com.example.model.ChartDocument
import com.example.model.ChartType
import com.example.model.EmbeddedSheetChart
import com.example.model.LegendPosition
import com.example.model.SheetTabInfo
import com.example.model.SpreadsheetSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class SpreadsheetDetail(
    val id: String,
    val title: String,
    val tabs: List<SheetTabInfo>,
    val charts: List<EmbeddedSheetChart>,
)

data class SheetWriteResult(
    val spreadsheetId: String,
    val spreadsheetName: String,
    val tabName: String,
    val chartId: Int?,
    val message: String,
)

class SheetsRepository {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    fun extractSpreadsheetId(input: String): String {
        val trimmed = input.trim()
        val regex = Regex("/spreadsheets/d/([a-zA-Z0-9-_]+)")
        val match = regex.find(trimmed)
        if (match != null) return match.groupValues[1]
        return trimmed
    }

    /**
     * Lists user's Google Sheets spreadsheets via Google Drive API v3.
     */
    suspend fun listSpreadsheets(accessToken: String): Result<List<SpreadsheetSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode(
                "mimeType='application/vnd.google-apps.spreadsheet' and trashed=false",
                "UTF-8",
            )
            val url = "https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id,name,modifiedTime)&pageSize=30&orderBy=modifiedTime%20desc"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val body = executeForBody(req)
            val json = JSONObject(body)
            val files = json.optJSONArray("files") ?: JSONArray()
            (0 until files.length()).map { i ->
                val obj = files.getJSONObject(i)
                SpreadsheetSummary(
                    id = obj.getString("id"),
                    name = obj.optString("name", "Untitled Sheet"),
                    modifiedTime = obj.optString("modifiedTime", ""),
                )
            }
        }
    }

    /**
     * Fetches spreadsheet metadata, tabs, and existing embedded charts from Sheets API v4.
     */
    suspend fun getSpreadsheetDetail(
        accessToken: String,
        spreadsheetIdOrUrl: String,
    ): Result<SpreadsheetDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val id = extractSpreadsheetId(spreadsheetIdOrUrl)
            val fields = URLEncoder.encode(
                "properties.title,sheets(properties(sheetId,title,gridProperties),charts(chartId,spec))",
                "UTF-8",
            )
            val url = "https://sheets.googleapis.com/v4/spreadsheets/$id?fields=$fields"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val json = JSONObject(executeForBody(req))
            val title = json.optJSONObject("properties")?.optString("title", "Spreadsheet") ?: "Spreadsheet"
            val sheetsArr = json.optJSONArray("sheets") ?: JSONArray()
            val tabs = mutableListOf<SheetTabInfo>()
            val charts = mutableListOf<EmbeddedSheetChart>()

            for (i in 0 until sheetsArr.length()) {
                val sheetObj = sheetsArr.getJSONObject(i)
                val props = sheetObj.getJSONObject("properties")
                val sheetId = props.optInt("sheetId", 0)
                val grid = props.optJSONObject("gridProperties")
                tabs.add(
                    SheetTabInfo(
                        sheetId = sheetId,
                        title = props.optString("title", "Sheet${i + 1}"),
                        rowCount = grid?.optInt("rowCount", 100) ?: 100,
                        columnCount = grid?.optInt("columnCount", 26) ?: 26,
                    ),
                )
                val chartsArr = sheetObj.optJSONArray("charts") ?: JSONArray()
                for (c in 0 until chartsArr.length()) {
                    val ch = chartsArr.getJSONObject(c)
                    val spec = ch.optJSONObject("spec") ?: JSONObject()
                    val (mappedType, rawType) = parseSheetsChartType(spec)
                    charts.add(
                        EmbeddedSheetChart(
                            chartId = ch.optInt("chartId", 0),
                            title = spec.optString("title", "Sheet Chart ${c + 1}").ifBlank { "Sheet Chart ${c + 1}" },
                            chartType = mappedType,
                            sheetId = sheetId,
                            rawType = rawType,
                        ),
                    )
                }
            }
            SpreadsheetDetail(id = id, title = title, tabs = tabs, charts = charts)
        }
    }

    /**
     * Reads cell values from a Google Sheet range via Sheets API v4.
     */
    suspend fun readRange(
        accessToken: String,
        spreadsheetIdOrUrl: String,
        range: String,
    ): Result<ChartDataTable> = withContext(Dispatchers.IO) {
        runCatching {
            val id = extractSpreadsheetId(spreadsheetIdOrUrl)
            val encodedRange = URLEncoder.encode(range, "UTF-8").replace("+", "%20")
            val url = "https://sheets.googleapis.com/v4/spreadsheets/$id/values/$encodedRange"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val json = JSONObject(executeForBody(req))
            val values = json.optJSONArray("values") ?: JSONArray()
            if (values.length() == 0) {
                throw IllegalStateException("Range '$range' returned no rows.")
            }
            val parsedRows = (0 until values.length()).map { r ->
                val rowArr = values.getJSONArray(r)
                (0 until rowArr.length()).map { c -> rowArr.optString(c, "") }
            }
            val maxCols = parsedRows.maxOfOrNull { it.size }?.coerceAtLeast(2) ?: 2
            val headers = (0 until maxCols).map { c ->
                parsedRows.firstOrNull()?.getOrNull(c)?.ifBlank { if (c == 0) "Category" else "Series $c" }
                    ?: if (c == 0) "Category" else "Series $c"
            }
            val dataRows = parsedRows.drop(1).map { row ->
                (0 until maxCols).map { c -> row.getOrNull(c) ?: "0" }
            }.filter { row -> row.any { it.isNotBlank() } }
            ChartDataTable(headers = headers, rows = dataRows)
        }
    }

    /**
     * Reads a publicly shared Google Sheet (anyone with the link can view) via GViz CSV endpoint.
     * Works immediately with zero OAuth setup.
     */
    suspend fun readPublicSheet(
        spreadsheetIdOrUrl: String,
        tabName: String? = null,
    ): Result<Pair<String, ChartDataTable>> = withContext(Dispatchers.IO) {
        runCatching {
            val id = extractSpreadsheetId(spreadsheetIdOrUrl)
            require(id.length >= 15) { "Enter a valid Google Sheets URL or spreadsheet ID." }
            val sheetParam = if (!tabName.isNullOrBlank()) {
                "&sheet=${URLEncoder.encode(tabName, "UTF-8")}"
            } else ""
            val url = "https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv$sheetParam"
            val req = Request.Builder().url(url).get().build()
            val csv = executeForBody(req)
            if (csv.trimStart().startsWith("<!DOCTYPE html", ignoreCase = true) ||
                csv.trimStart().startsWith("<html", ignoreCase = true)
            ) {
                throw IllegalStateException("This sheet is private. Connect Google Sheets OAuth or share the sheet as 'Anyone with the link'.")
            }
            id to ChartDataFormatter.parseCsv(csv)
        }
    }

    /**
     * Creates a brand-new Google Sheet populated with the current chart's data AND an embedded chart!
     */
    suspend fun createSpreadsheetWithChart(
        accessToken: String,
        document: ChartDocument,
        spreadsheetTitle: String,
    ): Result<SheetWriteResult> = withContext(Dispatchers.IO) {
        runCatching {
            val tabName = sanitizeTabName(document.config.title.ifBlank { "ChartData" })
            val createBody = JSONObject().apply {
                put("properties", JSONObject().put("title", spreadsheetTitle.ifBlank { "Google Charts Export" }))
                put(
                    "sheets",
                    JSONArray().put(
                        JSONObject().put(
                            "properties",
                            JSONObject()
                                .put("sheetId", 1001)
                                .put("title", tabName)
                                .put(
                                    "gridProperties",
                                    JSONObject()
                                        .put("rowCount", (document.data.rowCount() + 25).coerceAtLeast(50))
                                        .put("columnCount", (document.data.columnCount() + 10).coerceAtLeast(12)),
                                ),
                        ),
                    ),
                )
            }
            val createReq = Request.Builder()
                .url("https://sheets.googleapis.com/v4/spreadsheets")
                .header("Authorization", "Bearer $accessToken")
                .post(createBody.toString().toRequestBody(jsonMedia))
                .build()
            val created = JSONObject(executeForBody(createReq))
            val spreadsheetId = created.getString("spreadsheetId")
            val createdName = created.optJSONObject("properties")?.optString("title", spreadsheetTitle) ?: spreadsheetTitle

            writeDataValues(accessToken, spreadsheetId, tabName, document.data)
            val chartId = addOrUpdateEmbeddedChart(accessToken, spreadsheetId, 1001, document, existingChartId = null)

            SheetWriteResult(
                spreadsheetId = spreadsheetId,
                spreadsheetName = createdName,
                tabName = tabName,
                chartId = chartId,
                message = "Created \"$createdName\" with formatted data and native ${document.chartType.displayName}.",
            )
        }
    }

    /**
     * Writes formatted chart data values AND adds/updates a native Google Sheets embedded chart
     * inside an existing spreadsheet tab.
     */
    suspend fun writeChartToSpreadsheet(
        accessToken: String,
        spreadsheetIdOrUrl: String,
        tabName: String,
        sheetId: Int,
        document: ChartDocument,
        spreadsheetName: String,
    ): Result<SheetWriteResult> = withContext(Dispatchers.IO) {
        runCatching {
            val id = extractSpreadsheetId(spreadsheetIdOrUrl)
            writeDataValues(accessToken, id, tabName, document.data)
            val chartId = addOrUpdateEmbeddedChart(
                accessToken = accessToken,
                spreadsheetId = id,
                sheetId = sheetId,
                document = document,
                existingChartId = if (document.spreadsheetId == id) document.embeddedChartId else null,
            )
            SheetWriteResult(
                spreadsheetId = id,
                spreadsheetName = spreadsheetName,
                tabName = tabName,
                chartId = chartId,
                message = "Synced data & ${document.chartType.displayName} to \"$tabName\".",
            )
        }
    }

    /**
     * Imports a Google Sheets embedded chart & its tab data into a local ChartDocument.
     */
    suspend fun importEmbeddedChart(
        accessToken: String,
        detail: SpreadsheetDetail,
        embedded: EmbeddedSheetChart,
    ): Result<ChartDocument> = withContext(Dispatchers.IO) {
        runCatching {
            val tab = detail.tabs.find { it.sheetId == embedded.sheetId } ?: detail.tabs.first()
            val data = readRange(accessToken, detail.id, "'${tab.title}'!A1:Z100").getOrThrow()
            val palette = embedded.chartType.defaultPalette
            val styles = ChartDataFormatter.syncSeriesStyles(embedded.chartType, data, emptyList(), palette)
            ChartDocument(
                id = UUID.randomUUID().toString(),
                chartType = embedded.chartType,
                config = ChartConfig(
                    title = embedded.title,
                    subtitle = "Synced from ${detail.title} · ${tab.title}",
                    xAxisTitle = data.headers.firstOrNull().orEmpty(),
                    legendPosition = LegendPosition.BOTTOM,
                    seriesStyles = styles,
                ),
                data = data,
                spreadsheetId = detail.id,
                spreadsheetName = detail.title,
                sheetTabName = tab.title,
                sheetRange = "'${tab.title}'!A1:${columnLetter(data.columnCount())}${data.rowCount() + 1}",
                embeddedChartId = embedded.chartId,
            )
        }
    }

    private fun writeDataValues(
        accessToken: String,
        spreadsheetId: String,
        tabName: String,
        data: ChartDataTable,
    ) {
        val endCol = columnLetter(data.columnCount())
        val endRow = data.rowCount() + 1
        val range = "'$tabName'!A1:$endCol$endRow"
        val encodedRange = URLEncoder.encode(range, "UTF-8").replace("+", "%20")

        val valuesArray = JSONArray().apply {
            put(JSONArray().apply { data.headers.forEach { put(it) } })
            data.rows.forEach { row ->
                put(JSONArray().apply {
                    row.forEach { cell ->
                        val asNum = cell.replace(",", "").toDoubleOrNull()
                        if (asNum != null) put(asNum) else put(cell)
                    }
                })
            }
        }
        val body = JSONObject().put("values", valuesArray)
        val req = Request.Builder()
            .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/$encodedRange?valueInputOption=USER_ENTERED")
            .header("Authorization", "Bearer $accessToken")
            .put(body.toString().toRequestBody(jsonMedia))
            .build()
        executeForBody(req)
    }

    private fun addOrUpdateEmbeddedChart(
        accessToken: String,
        spreadsheetId: String,
        sheetId: Int,
        document: ChartDocument,
        existingChartId: Int?,
    ): Int? {
        val spec = buildSheetsChartSpecJson(sheetId, document)
        val requestObj = if (existingChartId != null) {
            JSONObject().put(
                "updateChartSpec",
                JSONObject()
                    .put("chartId", existingChartId)
                    .put("spec", spec),
            )
        } else {
            JSONObject().put(
                "addChart",
                JSONObject().put(
                    "chart",
                    JSONObject()
                        .put("spec", spec)
                        .put(
                            "position",
                            JSONObject().put(
                                "overlayPosition",
                                JSONObject()
                                    .put(
                                        "anchorCell",
                                        JSONObject()
                                            .put("sheetId", sheetId)
                                            .put("rowIndex", 1)
                                            .put("columnIndex", document.data.columnCount() + 1),
                                    )
                                    .put("widthPixels", 640)
                                    .put("heightPixels", 400),
                            ),
                        ),
                ),
            )
        }
        val body = JSONObject().put("requests", JSONArray().put(requestObj))
        val req = Request.Builder()
            .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId:batchUpdate")
            .header("Authorization", "Bearer $accessToken")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        val resp = JSONObject(executeForBody(req))
        if (existingChartId != null) return existingChartId
        val replies = resp.optJSONArray("replies") ?: return null
        return replies.optJSONObject(0)
            ?.optJSONObject("addChart")
            ?.optJSONObject("chart")
            ?.optInt("chartId")
    }

    fun buildSheetsChartSpecJson(sheetId: Int, document: ChartDocument): JSONObject {
        val type = document.chartType
        val cfg = document.config
        val data = document.data
        val rowCount = (data.rowCount() + 1).coerceAtLeast(2)
        val colCount = data.columnCount().coerceAtLeast(2)

        fun rangeSource(startCol: Int, endCol: Int): JSONObject = JSONObject().put(
            "sources",
            JSONArray().put(
                JSONObject()
                    .put("sheetId", sheetId)
                    .put("startRowIndex", 0)
                    .put("endRowIndex", rowCount)
                    .put("startColumnIndex", startCol)
                    .put("endColumnIndex", endCol),
            ),
        )

        fun hexToRgbColor(hex: Long): JSONObject {
            val r = ((hex shr 16) and 0xFF) / 255.0
            val g = ((hex shr 8) and 0xFF) / 255.0
            val b = (hex and 0xFF) / 255.0
            return JSONObject().put("red", r).put("green", g).put("blue", b)
        }

        val spec = JSONObject().put("title", cfg.title)
        if (cfg.subtitle.isNotBlank()) spec.put("subtitle", cfg.subtitle)
        spec.put("hiddenDimensionStrategy", "SHOW_ALL")

        val resolvedColors = ChartDataFormatter.resolveSeriesColors(
            ChartDataFormatter.extractSeriesNames(data), cfg, type,
        )

        when (type) {
            ChartType.PIE, ChartType.DONUT, ChartType.PIE_3D -> {
                spec.put(
                    "pieChart",
                    JSONObject()
                        .put("legendPosition", cfg.legendPosition.sheetsValue)
                        .put("domain", rangeSource(0, 1))
                        .put("series", rangeSource(1, 2))
                        .put("pieHole", if (type == ChartType.DONUT) cfg.donutHoleRatio.toDouble() else 0.0)
                        .put("threeDimensional", type == ChartType.PIE_3D),
                )
            }
            ChartType.HISTOGRAM -> {
                spec.put(
                    "histogramChart",
                    JSONObject()
                        .put("legendPosition", cfg.legendPosition.sheetsValue)
                        .put(
                            "series",
                            JSONArray().put(
                                JSONObject()
                                    .put("data", rangeSource(1, 2))
                                    .put("barColor", hexToRgbColor(resolvedColors.firstOrNull() ?: 0xFF0B57D0)),
                            ),
                        ),
                )
            }
            ChartType.BUBBLE -> {
                spec.put(
                    "bubbleChart",
                    JSONObject()
                        .put("legendPosition", cfg.legendPosition.sheetsValue)
                        .put("bubbleLabels", rangeSource(0, 1))
                        .put("domain", rangeSource(1, 2))
                        .put("series", rangeSource(2, 3))
                        .apply {
                            if (colCount >= 4) put("bubbleSizes", rangeSource(3, 4))
                            if (colCount >= 5) put("groupIds", rangeSource(4, 5))
                        },
                )
            }
            ChartType.CANDLESTICK -> {
                spec.put(
                    "candlestickChart",
                    JSONObject()
                        .put("domain", JSONObject().put("data", rangeSource(0, 1)))
                        .put(
                            "data",
                            JSONArray().put(
                                JSONObject()
                                    .put("lowSeries", JSONObject().put("data", rangeSource(1, 2)))
                                    .put("openSeries", JSONObject().put("data", rangeSource(2, 3)))
                                    .put("closeSeries", JSONObject().put("data", rangeSource(3, 4)))
                                    .put("highSeries", JSONObject().put("data", rangeSource(4, 5.coerceAtMost(colCount)))),
                            ),
                        ),
                )
            }
            else -> {
                val seriesArr = JSONArray()
                for (c in 1 until colCount) {
                    val sObj = JSONObject()
                        .put("series", rangeSource(c, c + 1))
                        .put("targetAxis", "LEFT_AXIS")
                        .put("color", hexToRgbColor(resolvedColors.getOrElse(c - 1) { 0xFF0B57D0 }))
                    if (type == ChartType.COMBO) {
                        val isLine = cfg.seriesStyles.getOrNull(c - 1)?.isLineInCombo ?: (c == colCount - 1 && colCount > 2)
                        sObj.put("type", if (isLine) "LINE" else "COLUMN")
                    }
                    seriesArr.put(sObj)
                }

                val axisArr = JSONArray()
                if (cfg.xAxisTitle.isNotBlank()) {
                    axisArr.put(JSONObject().put("position", "BOTTOM_AXIS").put("title", cfg.xAxisTitle))
                }
                if (cfg.yAxisTitle.isNotBlank()) {
                    axisArr.put(JSONObject().put("position", "LEFT_AXIS").put("title", cfg.yAxisTitle))
                }

                val basic = JSONObject()
                    .put("chartType", type.sheetsBasicType)
                    .put("legendPosition", cfg.legendPosition.sheetsValue)
                    .put("headerCount", 1)
                    .put("domains", JSONArray().put(JSONObject().put("domain", rangeSource(0, 1))))
                    .put("series", seriesArr)
                    .put("axis", axisArr)

                if (type == ChartType.SMOOTH_LINE || type == ChartType.AREA || type == ChartType.STACKED_AREA) {
                    basic.put("lineSmoothing", true)
                }
                if (type == ChartType.STACKED_AREA || type == ChartType.STACKED_COLUMN || type == ChartType.STACKED_BAR) {
                    basic.put("stackedType", if (cfg.normalizeStacked) "PERCENT_STACKED" else "STACKED")
                }
                spec.put("basicChart", basic)
            }
        }
        return spec
    }

    private fun parseSheetsChartType(spec: JSONObject): Pair<ChartType, String> {
        spec.optJSONObject("pieChart")?.let { pie ->
            val hole = pie.optDouble("pieHole", 0.0)
            val is3D = pie.optBoolean("threeDimensional", false)
            return when {
                hole > 0.1 -> ChartType.DONUT to "DONUT"
                is3D -> ChartType.PIE_3D to "PIE_3D"
                else -> ChartType.PIE to "PIE"
            }
        }
        spec.optJSONObject("histogramChart")?.let { return ChartType.HISTOGRAM to "HISTOGRAM" }
        spec.optJSONObject("bubbleChart")?.let { return ChartType.BUBBLE to "BUBBLE" }
        spec.optJSONObject("candlestickChart")?.let { return ChartType.CANDLESTICK to "CANDLESTICK" }
        spec.optJSONObject("basicChart")?.let { basic ->
            val raw = basic.optString("chartType", "LINE")
            val stacked = basic.optString("stackedType", "NOT_STACKED") != "NOT_STACKED" &&
                basic.optString("stackedType", "").isNotBlank()
            val smooth = basic.optBoolean("lineSmoothing", false)
            val mapped = when (raw) {
                "LINE" -> if (smooth) ChartType.SMOOTH_LINE else ChartType.LINE
                "COMBO" -> ChartType.COMBO
                "AREA" -> if (stacked) ChartType.STACKED_AREA else ChartType.AREA
                "STEPPED_AREA" -> ChartType.SHAPED_AREA
                "COLUMN" -> if (stacked) ChartType.STACKED_COLUMN else ChartType.COLUMN
                "BAR" -> if (stacked) ChartType.STACKED_BAR else ChartType.BAR
                "SCATTER" -> ChartType.SCATTER
                else -> ChartType.LINE
            }
            return mapped to raw
        }
        return ChartType.LINE to "LINE"
    }

    private fun executeForBody(req: Request): String {
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    JSONObject(text).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "HTTP ${resp.code}: ${resp.message}"
                throw IllegalStateException(msg)
            }
            return text
        }
    }

    private fun sanitizeTabName(name: String): String =
        name.replace(Regex("[\\\\/?*\\[\\]:']"), "").trim().take(28).ifBlank { "ChartData" }

    private fun columnLetter(oneBasedIndex: Int): String {
        var n = oneBasedIndex.coerceAtLeast(1)
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A' + rem))
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }
}
