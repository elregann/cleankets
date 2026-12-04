package com.cleankets.app.ui

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cleankets.app.R
import com.cleankets.app.core.DebugLogger
import kotlinx.coroutines.launch

/**
 * Local-only event viewer.
 *
 * It exists so a cleanup that stops early can be understood without adb. The
 * trace stays in process memory and is never persisted or uploaded.
 */
@Composable
fun LogScreen(onOpenSettings: () -> Unit, onBack: () -> Unit) {
    var revision by remember { mutableIntStateOf(0) }
    val lines = remember(revision) { DebugLogger.snapshot().asReversed() }

    Scaffold(
        topBar = {
            CleanketsMenuTopBar(
                title = stringResource(R.string.screen_logs_title),
                onMenu = onOpenSettings,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val clipboard = LocalClipboard.current
            val scope = rememberCoroutineScope()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { revision++ },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.action_refresh_logs))
                }
                Button(
                    onClick = {
                        DebugLogger.clear()
                        revision++
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.action_clear_logs))
                }
                FilledIconButton(
                    onClick = {
                        // Silent by design: no Snackbar, no toast, no state change.
                        scope.launch {
                            val clip = ClipData.newPlainText("Cleankets diagnostics", lines.joinToString("\n"))
                            clipboard.setClipEntry(clip.toClipEntry())
                        }
                    },
                    // Same 40dp height as Refresh/Clear; the state layer is drawn
                    // by FilledIconButton itself, so press feedback matches the
                    // circle exactly instead of using a separate background.
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.action_copy_logs),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (lines.isEmpty()) {
                Text(
                    text = stringResource(R.string.logs_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(lines) { line ->
                        Text(line, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_back))
            }
        }
    }
}
