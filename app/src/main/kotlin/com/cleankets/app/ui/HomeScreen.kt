package com.cleankets.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.cleankets.app.R
import com.cleankets.app.data.AppCacheInfo

/**
 * The app list is the only scrollable area. The primary action and the two
 * secondary links stay in a fixed bottom bar, so they never drift away when a
 * long scan result grows.
 */
@Composable
fun HomeScreen(
    cacheInfos: List<AppCacheInfo>,
    selected: Set<String>,
    hasScanned: Boolean,
    isScanning: Boolean,
    usageAccess: Boolean,
    accessibility: Boolean,
    error: String?,
    onScan: () -> Unit,
    onToggle: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onStart: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val selectedInfos = cacheInfos.filter { it.app.packageName in selected }
    val allKnown = cacheInfos.filter { it.isKnown }
    val selectedKnown = selectedInfos.filter { it.isKnown }
    val allBytes = allKnown.sumOf { it.cacheBytes }
    val selectedBytes = selectedKnown.sumOf { it.cacheBytes }
    val unknownCount = cacheInfos.size - allKnown.size
    val selectedUnknown = selectedInfos.size - selectedKnown.size

    Scaffold(
        topBar = {
            CleanketsMenuTopBar(
                title = stringResource(R.string.home_title),
                onMenu = onOpenSettings,
            )
        },
        bottomBar = {
            HomeFooter(
                hasSelection = selected.isNotEmpty(),
                selectedCount = selected.size,
                selectedBytesLabel = formatBytes(context, selectedBytes),
                sizeUnknown = selectedUnknown > 0,
                canStart = accessibility && !isScanning,
                onStart = onStart,
                onOpenSetup = onOpenSetup,
                onOpenLogs = onOpenLogs,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header", contentType = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.home_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "status", contentType = "status") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = onOpenAccessibility,
                        label = {
                            Text(
                                stringResource(
                                    if (accessibility) R.string.status_accessibility_on
                                    else R.string.status_accessibility_off,
                                ),
                            )
                        },
                    )
                    AssistChip(
                        onClick = onOpenUsageAccess,
                        label = {
                            Text(
                                stringResource(
                                    if (usageAccess) R.string.status_usage_on
                                    else R.string.status_usage_off,
                                ),
                            )
                        },
                    )
                }
            }

            if (!accessibility) {
                item(key = "restricted_notice", contentType = "notice") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.restricted_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.restricted_body),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row {
                                TextButton(onClick = onOpenAppInfo) {
                                    Text(stringResource(R.string.action_app_info))
                                }
                                TextButton(onClick = onOpenAccessibility) {
                                    Text(stringResource(R.string.action_accessibility_settings_short))
                                }
                            }
                        }
                    }
                }
            }

            if (!usageAccess) {
                item(key = "usage_notice", contentType = "notice") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.usage_access_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.usage_access_body),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            TextButton(onClick = onOpenUsageAccess) {
                                Text(stringResource(R.string.action_usage_access))
                            }
                        }
                    }
                }
            }

            if (error != null) {
                item(key = "error", contentType = "notice") {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            item(key = "scan", contentType = "action") {
                Button(
                    onClick = onScan,
                    enabled = !isScanning,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(stringResource(R.string.action_scan))
                    }
                }
            }

            if (!hasScanned) {
                item(key = "empty", contentType = "empty") {
                    Text(
                        text = stringResource(R.string.home_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item(key = "totals", contentType = "totals") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                pluralStringResource(
                                    R.plurals.scan_scanned_count,
                                    cacheInfos.size,
                                    cacheInfos.size,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                stringResource(R.string.scan_all_caches, formatBytes(context, allBytes)),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                stringResource(
                                    R.string.scan_selected_caches,
                                    formatBytes(context, selectedBytes),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (unknownCount > 0) {
                                Text(
                                    pluralStringResource(
                                        R.plurals.scan_unknown_count,
                                        unknownCount,
                                        unknownCount,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }

                item(key = "selection_actions", contentType = "action") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onSelectAll) {
                            Text(
                                text = stringResource(R.string.action_select_all),
                                color = Color.Black,
                            )
                        }
                        TextButton(onClick = onClearSelection) {
                            Text(
                                text = stringResource(R.string.action_clear_selection),
                                color = Color.Black,
                            )
                        }
                    }
                }

                items(
                    items = cacheInfos,
                    key = { "app:${it.app.packageName}" },
                    contentType = { "app" },
                ) { info ->
                    val checked = info.app.packageName in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(info.app.packageName) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        ApplicationIcon(packageName = info.app.packageName)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(info.app.label, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                info.app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            formatBytes(context, info.cacheBytes),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

/** App icon sits directly after the checkbox so the row reads checkbox → icon → name. */
@Composable
private fun ApplicationIcon(packageName: String) {
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        try {
            context.packageManager.getApplicationIcon(packageName).toBitmap()
        } catch (_: Exception) {
            null
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
        )
    }
}

private fun Drawable.toBitmap(): Bitmap {
    val width = if (intrinsicWidth > 0) intrinsicWidth else 96
    val height = if (intrinsicHeight > 0) intrinsicHeight else 96
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, width, height)
    draw(canvas)
    return bitmap
}

@Composable
private fun HomeFooter(
    hasSelection: Boolean,
    selectedCount: Int,
    selectedBytesLabel: String,
    sizeUnknown: Boolean,
    canStart: Boolean,
    onStart: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenLogs: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (hasSelection) {
                Button(
                    onClick = onStart,
                    enabled = canStart,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (sizeUnknown) {
                            pluralStringResource(
                                R.plurals.action_clear_selected_count_unknown,
                                selectedCount,
                                selectedCount,
                            )
                        } else {
                            pluralStringResource(
                                R.plurals.action_clear_selected_count,
                                selectedCount,
                                selectedCount,
                                selectedBytesLabel,
                            )
                        },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                TextButton(onClick = onOpenSetup) {
                    Text(
                        text = stringResource(R.string.action_setup),
                        color = Color.Black,
                    )
                }
                TextButton(onClick = onOpenLogs) {
                    Text(
                        text = stringResource(R.string.action_logs),
                        color = Color.Black,
                    )
                }
            }
        }
    }
}
