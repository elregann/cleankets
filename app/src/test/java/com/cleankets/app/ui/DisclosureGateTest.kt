package com.cleankets.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisclosureGateTest {
    @Test
    fun `accessibility settings cannot be opened before consent`() {
        assertFalse(DisclosureGate.canOpenAccessibility(understood = false))
    }

    @Test
    fun `accessibility settings can be opened after consent`() {
        assertTrue(DisclosureGate.canOpenAccessibility(understood = true))
    }
}
