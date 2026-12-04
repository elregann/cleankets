package com.cleankets.app.ui

import android.content.Context
import android.text.format.Formatter

/** Unknown is a first-class state, never rendered as "0 B". */
fun formatBytes(context: Context, bytes: Long): String =
    if (bytes < 0) "Unknown" else Formatter.formatShortFileSize(context, bytes)
