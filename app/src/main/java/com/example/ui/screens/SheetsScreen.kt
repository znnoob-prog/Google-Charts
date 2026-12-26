package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.sheets.GoogleAuthHelper
import com.example.data.sheets.GoogleAuthOutcome
import com.example.model.ChartDocument
import com.example.model.EmbeddedSheetChart
import com.example.ui.viewmodel.SheetsUiState
import kotlinx.coroutines.launch

@Composable
fun SheetsScreen(
    state: SheetsUiState,
    activeChart: ChartDocument,
    onGoogleAuthorized: (String, String?) -> Unit,
    onGoogleAuthError: (String) -> Unit,
    onDisconnect: () -> Unit,
    onRefreshSpreadsheets: () -> Unit,
    onOpenSpreadsheet: (String) -> Unit,
    onSelectTab: (String) -> Unit,
    onRangeChange: (String) -> Unit,
    onFetchRange: () -> Unit,
    onPublicUrlChange: (String) -> Unit,
    onFetchPublicSheet: (String) -> Unit,
    onApplyPreviewToStudio: () -> Unit,
    onImportEmbeddedChart: (EmbeddedSheetChart) -> Unit,
    onWriteChartToSheet: () -> Unit,
    onCreateNewSheet: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    var showTokenDialog by remember { mutableStateOf(false) }
    var showCreateSheetDialog by remember { mutableStateOf(false) }
    val isConnected = !state.accessToken.isNullOrBlank()

    val resolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { res ->
        if (activity != null && res.resultCode == Activity.RESULT_OK) {
            when (val outcome = GoogleAuthHelper.parseAuthorizationResult(activity, res.data)) {
                is GoogleAuthOutcome.Authorized -> onGoogleAuthorized(outcome.accessToken, outcome.accountHint)
                is GoogleAuthOutcome.Error -> onGoogleAuthError(outcome.message)
                is GoogleAuthOutcome.NeedsResolution -> Unit
            }
        } else {
            onGoogleAuthError("Google sign-in was cancelled.")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Editorial Hero Banner using generated drawable via Coil AsyncImage
        ElevatedCard(
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.2f),
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_sheets_hero_1798222245624)
                } else null
                AsyncImage(
                    model = R.drawable.img_sheets_hero_1798222245624,
                    contentDescription = "Google Sheets flowing into charts banner",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Text(
                        "Google Sheets",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color(0xFF041E49),
                    )
                    Text(
                        "Read ranges, import charts &\nwrite live series back to Sheets",
                        style = MaterialTheme.typography.bodySmall,
                        color = androidx.compose.ui.graphics.Color(0xFF1F3B6E),
                    )
                }
            }
        }

        AnimatedVisibility(visible = state.isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp)),
            )
        }

        state.errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        state.statusMessage?.let { msg ->
            if (state.errorMessage == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        // Account Authentication Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (isConnected) Icons.Outlined.CloudDone else Icons.Outlined.AccountCircle,
                            contentDescription = null,
                            tint = if (isConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                if (isConnected) "Connected" else "Google Account",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                if (isConnected) (state.accountEmail ?: "OAuth 2.0 session active")
                                else "Sign in with Google for read & write access",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (isConnected) {
                        IconButton(onClick = onDisconnect, modifier = Modifier.testTag("sheets_disconnect_button")) {
                            Icon(Icons.Outlined.Logout, contentDescription = "Disconnect Google account")
                        }
                    }
                }

                if (!isConnected) {
                    Button(
                        onClick = {
                            if (activity == null) {
                                onGoogleAuthError("Unable to access activity for Google sign-in.")
                                return@Button
                            }
                            scope.launch {
                                when (val out = GoogleAuthHelper.requestAuthorization(activity)) {
                                    is GoogleAuthOutcome.Authorized -> onGoogleAuthorized(out.accessToken, out.accountHint)
                                    is GoogleAuthOutcome.NeedsResolution -> {
                                        resolutionLauncher.launch(IntentSenderRequest.Builder(out.intentSender).build())
                                    }
                                    is GoogleAuthOutcome.Error -> onGoogleAuthError(out.message)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheets_google_signin_button"),
                    ) {
                        Icon(Icons.Outlined.AccountCircle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Connect Google Account")
                    }
                    OutlinedButton(
                        onClick = { showTokenDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheets_token_button"),
                    ) {
                        Icon(Icons.Outlined.Key, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Use OAuth Access Token")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showCreateSheetDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheets_create_new_button"),
                        ) {
                            Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Sheet")
                        }
                        OutlinedButton(
                            onClick = onRefreshSpreadsheets,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refresh")
                        }
                    }
                }
            }
        }

        // Zero-Auth Public Google Sheet Reader
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Link, null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Sheet by URL or ID", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                OutlinedTextField(
                    value = state.publicUrlInput,
                    onValueChange = onPublicUrlChange,
                    label = { Text("Google Sheets URL or Spreadsheet ID") },
                    placeholder = { Text("https://docs.google.com/spreadsheets/d/...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheets_url_input"),
                )
                Button(
                    onClick = {
                        if (isConnected) onOpenSpreadsheet(state.publicUrlInput)
                        else onFetchPublicSheet(state.publicUrlInput)
                    },
                    enabled = state.publicUrlInput.isNotBlank() && !state.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheets_fetch_url_button"),
                ) {
                    Icon(Icons.Outlined.CloudDownload, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isConnected) "Open Spreadsheet" else "Fetch Public Sheet Data")
                }
            }
        }

        // User's Google Drive Spreadsheets List
        if (isConnected && state.spreadsheets.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Your Spreadsheets (${state.spreadsheets.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    state.spreadsheets.take(15).forEach { sheet ->
                        val selected = state.selectedDetail?.id == sheet.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                                .clickable { onOpenSpreadsheet(sheet.id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.TableChart,
                                null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.tertiary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    sheet.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (sheet.modifiedTime.isNotBlank()) {
                                    Text(
                                        sheet.modifiedTime.take(10),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Spreadsheet Tabs, Range Fetcher, Embedded Charts & Write Action
        state.selectedDetail?.let { detail ->
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(detail.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(detail.tabs) { tab ->
                            FilterChip(
                                selected = tab.title == state.selectedTabName,
                                onClick = { onSelectTab(tab.title) },
                                label = { Text(tab.title) },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = state.rangeInput,
                            onValueChange = onRangeChange,
                            label = { Text("Range") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = onFetchRange, enabled = !state.isLoading) {
                            Text("Read")
                        }
                    }

                    OutlinedButton(
                        onClick = onWriteChartToSheet,
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheets_write_active_chart_button"),
                    ) {
                        Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Write \"${activeChart.config.title.take(18)}\" + Chart")
                    }

                    if (detail.charts.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Text("Embedded Charts (${detail.charts.size})", style = MaterialTheme.typography.labelLarge)
                        detail.charts.forEach { embedded ->
                            Surface(
                                onClick = { onImportEmbeddedChart(embedded) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Outlined.BarChart, null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(embedded.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${embedded.chartType.displayName} (Sheets: ${embedded.rawType})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text("Import", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Data Preview Card before importing into Studio
        state.previewTable?.let { table ->
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Fetched Preview (${table.rowCount()} rows × ${table.columnCount()} cols)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    state.previewSourceLabel?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            table.headers.forEach { h ->
                                Text(h, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(86.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        table.rows.take(8).forEach { r ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                r.forEach { c ->
                                    Text(c, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(86.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    Button(
                        onClick = onApplyPreviewToStudio,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheets_import_to_studio_button"),
                    ) {
                        Text("Import Dataset into Chart Studio")
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showTokenDialog) {
        var tokenText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTokenDialog = false },
            title = { Text("Connect with OAuth Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste a Google OAuth 2.0 access token with spreadsheets and drive.metadata.readonly scopes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = tokenText,
                        onValueChange = { tokenText = it },
                        label = { Text("ya29. ...") },
                        singleLine = false,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tokenText.isNotBlank()) onGoogleAuthorized(tokenText.trim(), "OAuth Token Session")
                        showTokenDialog = false
                    },
                ) { Text("Connect") }
            },
            dismissButton = {
                TextButton(onClick = { showTokenDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showCreateSheetDialog) {
        var sheetTitle by remember { mutableStateOf(activeChart.config.title.ifBlank { "Google Charts Export" }) }
        AlertDialog(
            onDismissRequest = { showCreateSheetDialog = false },
            title = { Text("Create Google Sheet") },
            text = {
                OutlinedTextField(
                    value = sheetTitle,
                    onValueChange = { sheetTitle = it },
                    label = { Text("Spreadsheet name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = { onCreateNewSheet(sheetTitle); showCreateSheetDialog = false }) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateSheetDialog = false }) { Text("Cancel") }
            },
        )
    }
}
