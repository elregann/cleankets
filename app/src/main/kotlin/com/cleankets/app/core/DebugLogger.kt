package com.cleankets.app.core

import android.util.Log

/** Small in-memory trace ring, kept dependency-free on purpose. */
object DebugLogger {
    private const val MAX_ENTRIES = 300
    private val lock = Any()
    private val entries = ArrayDeque<String>()

    fun log(message: String, tag: String = "Cleankets") {
        val line = "${System.currentTimeMillis()} $message"
        synchronized(lock) {
            entries.addLast(line)
            while (entries.size > MAX_ENTRIES) entries.removeFirst()
        }
        Log.d(tag, message)
    }

    fun snapshot(): List<String> = synchronized(lock) { entries.toList() }

    fun clear() = synchronized(lock) { entries.clear() }
}
