package com.cleankets.app.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cleankets.app.R

/** Shared violet bar. Text and icons stay black on the primary color. */
private val barColors
    @Composable get() = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.primary,
        titleContentColor = MaterialTheme.colorScheme.onPrimary,
        actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
    )

/** Three-line menu button, deliberately larger than a standard toolbar icon. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanketsMenuTopBar(title: String, onMenu: () -> Unit) {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        },
        actions = {
            IconButton(onClick = onMenu, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_menu_three_lines),
                    contentDescription = stringResource(R.string.action_open_settings),
                    modifier = Modifier.size(32.dp),
                    tint = Color.Black,
                )
            }
        },
        colors = barColors,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanketsBackTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.action_back),
                    modifier = Modifier.size(28.dp),
                    tint = Color.Black,
                )
            }
        },
        colors = barColors,
    )
}
