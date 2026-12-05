package com.cleankets.app.ui

/** Pure gate for the in-app disclosure consent. */
internal object DisclosureGate {
    fun canOpenAccessibility(understood: Boolean): Boolean = understood
}
