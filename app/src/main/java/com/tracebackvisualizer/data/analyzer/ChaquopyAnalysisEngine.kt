package com.tracebackvisualizer.data.analyzer

import com.chaquo.python.Python
import com.tracebackvisualizer.data.analyzer.AnalysisJson.instance
import com.tracebackvisualizer.domain.analyzer.AnalysisEngine
import com.tracebackvisualizer.domain.analyzer.AnalysisException
import com.tracebackvisualizer.domain.analyzer.AnalysisValidator
import com.tracebackvisualizer.domain.analyzer.InputLimits
import com.tracebackvisualizer.domain.model.AnalysisResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString

/**
 * Runs the local, static-only Python analyzer through Chaquopy.
 *
 * Security: the Python module only calls `ast.parse` and text parsing. No user
 * code is executed and no `eval`/`exec` is used anywhere in the pipeline.
 */
class ChaquopyAnalysisEngine(
    private val elapsedRealtimeNanos: () -> Long = System::nanoTime,
) : AnalysisEngine {

    override suspend fun analyze(code: String, tracebackText: String): AnalysisResult =
        withContext(Dispatchers.IO) {
            val prepared = InputLimits.prepare(code, tracebackText)
            val startedAt = elapsedRealtimeNanos()

            val rawJson = try {
                val module = Python.getInstance().getModule("traceback_analyzer.analyzer")
                module.callAttr("analyze_json", prepared.code, prepared.tracebackText).toString()
            } catch (exception: Exception) {
                throw AnalysisException(
                    "The local analyzer could not process this input. " +
                        "Check that the Python runtime started correctly.",
                    exception,
                )
            }

            val result = try {
                instance.decodeFromString<AnalysisResult>(rawJson)
            } catch (exception: SerializationException) {
                throw AnalysisException(
                    "The analyzer returned a result in an unexpected format.",
                    exception,
                )
            }

            val elapsedMs = (elapsedRealtimeNanos() - startedAt) / 1_000_000
            val measured = result.copy(
                latencyMs = elapsedMs,
                warnings = buildList {
                    addAll(result.warnings)
                    prepared.warning?.let(::add)
                },
            )

            AnalysisValidator.validate(measured, prepared.code)
        }
}
