package com.tracebackvisualizer.presentation.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class RoutesTest {

    @Test
    fun `new analysis uses the plain input route`() {
        assertEquals("input", Routes.input())
        assertEquals("input", Routes.input(""))
    }

    @Test
    fun `examples are passed as an encoded route argument`() {
        assertEquals("input?example=key_error", Routes.input("key_error"))
    }

    @Test
    fun `in-memory stories use the sentinel id`() {
        assertEquals("story/-1", Routes.story())
        assertEquals("story/42", Routes.story(42))
    }

    @Test
    fun `top level destinations are stable`() {
        assertEquals("home", Routes.HOME)
        assertEquals("history", Routes.HISTORY)
        assertEquals("settings", Routes.SETTINGS)
    }
}
