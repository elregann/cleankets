package com.cleankets.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cleankets.app.R

/**
 * Guided, checkable setup.
 *
 * Android does not expose an API for reading the restricted-settings grant, so
 * step 1 is confirmed by the user. Steps 2 and 3 are observed from the system
 * and refresh whenever the activity resumes. Every step deep-links to the
 * exact Settings page; Cleankets never tries to flip a switch for the user.
 */
@Composable
fun SetupScreen(
    restrictedConfirmed: Boolean,
    accessibilityOn: Boolean,
    usageAccessOn: Boolean,
    onConfirmRestricted: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onContinue: () -> Unit,
) {
    val readyCount = listOf(restrictedConfirmed, accessibilityOn, usageAccessOn).count { it }
    val allReady = readyCount == 3

    Scaffold(
        topBar = {
            CleanketsMenuTopBar(
                title = stringResource(R.string.screen_setup_title),
                onMenu = onOpenSettings,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.screen_setup_title),
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text = stringResource(R.string.screen_setup_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                )
                AssistChip(
                    onClick = onRefresh,
                    label = {
                        Text(
                            text = if (allReady) {
                                stringResource(R.string.setup_ready)
                            } else {
                                stringResource(R.string.setup_progress, readyCount)
                            },
                        )
                    },
                )
            }
        }

        item(key = "step1", contentType = "step") {
            SetupStep(
                title = stringResource(R.string.setup_step1_title),
                body = stringResource(R.string.setup_step1_body),
                done = restrictedConfirmed,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                actions = {
                    Button(
                        onClick = onOpenAppInfo,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.setup_step1_action))
                    }
                    TextButton(
                        onClick = onConfirmRestricted,
                        enabled = !restrictedConfirmed,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.setup_step1_confirm))
                    }
                },
            )
        }

        item(key = "step2", contentType = "step") {
            SetupStep(
                title = stringResource(R.string.setup_step2_title),
                body = stringResource(R.string.setup_step2_body),
                done = accessibilityOn,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                actions = {
                    Button(
                        onClick = onOpenAccessibility,
                        enabled = !accessibilityOn,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.setup_step2_action))
                    }
                },
            )
        }

        item(key = "step3", contentType = "step") {
            SetupStep(
                title = stringResource(R.string.setup_step3_title),
                body = stringResource(R.string.setup_step3_body),
                done = usageAccessOn,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                actions = {
                    Button(
                        onClick = onOpenUsageAccess,
                        enabled = !usageAccessOn,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.setup_step3_action))
                    }
                },
            )
        }

        item(key = "footer", contentType = "footer") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(if (allReady) R.string.setup_ready else R.string.setup_not_ready),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onContinue,
                    enabled = allReady,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.action_continue))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onRefresh) {
                        Text(stringResource(R.string.setup_refresh))
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SetupStep(
    title: String,
    body: String,
    done: Boolean,
    containerColor: Color,
    actions: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (done) "✓" else "○",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            Text(text = body, style = MaterialTheme.typography.bodySmall)
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = actions,
            )
        }
    }
}
