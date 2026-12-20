package com.tracebackvisualizer.data.preferences

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppSettingsTest {

    @Test
    fun `AI is only configured when enabled, keyed and modelled`() {
        assertFalse(AppSettings().llmConfigured)
        assertFalse(AppSettings(llmEnabled = true).llmConfigured)
        assertFalse(AppSettings(llmEnabled = true, llmApiKey = "key", llmModel = "").llmConfigured)
        assertTrue(
            AppSettings(
                llmEnabled = true,
                llmApiKey = "key",
                llmModel = "gpt-4o-mini",
            ).llmConfigured,
        )
    }

    @Test
    fun `defaults protect privacy`() {
        val defaults = AppSettings()
        assertFalse(defaults.hasSeenOnboarding)
        assertFalse(defaults.llmEnabled)
        assertTrue(defaults.saveHistory)
    }
}
