package com.cleankets.app.ui

import android.content.pm.PackageInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import com.cleankets.app.R

/**
 * Small Material 3 settings list. Version is read from PackageInfo at runtime,
 * so it can never drift from the installed APK.
 */
@Composable
fun SettingsScreen(
    accessibilityOn: Boolean,
    usageAccessOn: Boolean,
    onBack: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onResetRestricted: () -> Unit,
) {
    val context = LocalContext.current
    val resolvedVersion = remember {
        try {
            @Suppress("DEPRECATION") // getAll is unavailable on the oldest supported API.
            val info: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
        } catch (_: Exception) {
            null
        }
    }
    val version = resolvedVersion ?: stringResource(R.string.settings_version_unknown)

    Scaffold(
        topBar = {
            CleanketsBackTopBar(
                title = stringResource(R.string.screen_settings_title),
                onBack = onBack,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "preferences_header", contentType = "heading") {
                SectionTitle(stringResource(R.string.settings_section_preferences))
            }

            item(key = "setup", contentType = "row") {
                SettingsRow(
                    title = stringResource(R.string.settings_setup_title),
                    subtitle = stringResource(R.string.settings_setup_body),
                    onClick = onOpenSetup,
                )
            }

            item(key = "diagnostics", contentType = "row") {
                SettingsRow(
                    title = stringResource(R.string.settings_diagnostics_title),
                    subtitle = stringResource(R.string.settings_diagnostics_body),
                    onClick = onOpenLogs,
                )
            }

            item(key = "assistant", contentType = "row") {
                SettingsRow(
                    title = stringResource(R.string.settings_assistant_title),
                    subtitle = stringResource(
                        if (accessibilityOn) R.string.settings_status_on
                        else R.string.settings_status_off,
                    ),
                    onClick = onOpenAccessibility,
                )
            }

            item(key = "usage", contentType = "row") {
                SettingsRow(
                    title = stringResource(R.string.settings_usage_title),
                    subtitle = stringResource(
                        if (usageAccessOn) R.string.settings_status_on
                        else R.string.settings_status_off,
                    ),
                    onClick = onOpenUsageAccess,
                )
            }

            item(key = "safety", contentType = "info") {
                InfoCard(
                    title = stringResource(R.string.settings_safety_title),
                    body = stringResource(R.string.settings_safety_body),
                )
            }

            item(key = "privacy", contentType = "info") {
                InfoCard(
                    title = stringResource(R.string.settings_privacy_title),
                    body = stringResource(R.string.settings_privacy_body),
                )
            }

            item(key = "reset", contentType = "action") {
                Button(
                    onClick = onResetRestricted,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.action_reset_setup))
                }
            }

            item(key = "about_header", contentType = "heading") {
                SectionTitle(stringResource(R.string.settings_section_about))
            }

            item(key = "version", contentType = "row") {
                VersionRow(
                    label = stringResource(R.string.settings_version),
                    value = version,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun SettingsRow(title: String, subtitle: String, onClick: (() -> Unit)?) {
    ListItem(
        headlineContent = {
            Text(title, style = MaterialTheme.typography.titleMedium)
        },
        supportingContent = {
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    )
}

/** Version is information, not a setting: label left, value right, one row. */
@Composable
private fun VersionRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(text = body, style = MaterialTheme.typography.bodySmall)
        }
    }
}
