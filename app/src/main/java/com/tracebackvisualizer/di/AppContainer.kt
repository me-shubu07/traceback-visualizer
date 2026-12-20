package com.tracebackvisualizer.di

import com.tracebackvisualizer.data.analyzer.ChaquopyAnalysisEngine
import com.tracebackvisualizer.domain.analyzer.AnalysisEngine

/**
 * Small manual dependency container for Phase 1. It keeps construction out of
 * the UI and gives Phase 5 a single place to swap in Hilt bindings.
 */
class AppContainer {
    val analysisEngine: AnalysisEngine by lazy { ChaquopyAnalysisEngine() }
}
