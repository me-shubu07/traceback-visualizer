package com.tracebackvisualizer

import com.chaquo.python.android.PyApplication
import dagger.hilt.android.HiltAndroidApp

/**
 * PyApplication starts the embedded CPython runtime exactly once per process,
 * which is what Chaquopy requires before any Python module can be imported.
 * Hilt adds the dependency graph on top of that same Application instance.
 */
@HiltAndroidApp
class TraceBackApplication : PyApplication()
