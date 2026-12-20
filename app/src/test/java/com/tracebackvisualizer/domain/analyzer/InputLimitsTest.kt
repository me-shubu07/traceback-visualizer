package com.tracebackvisualizer.domain.analyzer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InputLimitsTest {

    @Test
    fun `keeps code from the start`() {
        val code = "A".repeat(InputLimits.MAX_CODE_CHARS) + "SHOULD_NOT_APPEAR"
        val prepared = InputLimits.prepare(code, "traceback")

        assertEquals(InputLimits.MAX_CODE_CHARS, prepared.code.length)
        assertTrue(prepared.code.startsWith("A"))
        assertTrue(prepared.warning.orEmpty().contains("Code was too large"))
    }

    @Test
    fun `keeps the traceback tail so the exception survives`() {
        val traceback = "noise\n".repeat(10_000) + "NameError: name 'x' is not defined"
        val prepared = InputLimits.prepare("print(x)", traceback)

        assertEquals(InputLimits.MAX_TRACEBACK_CHARS, prepared.tracebackText.length)
        assertTrue(prepared.tracebackText.endsWith("NameError: name 'x' is not defined"))
        assertTrue(prepared.warning.orEmpty().contains("last"))
    }

    @Test
    fun `leaves normal input unchanged`() {
        val prepared = InputLimits.prepare("print(1)", "Traceback...")

        assertEquals("print(1)", prepared.code)
        assertEquals("Traceback...", prepared.tracebackText)
        assertEquals(null, prepared.warning)
    }
}
