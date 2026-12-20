package com.tracebackvisualizer.data.analyzer

import com.tracebackvisualizer.domain.analyzer.AnalysisValidator
import com.tracebackvisualizer.domain.model.AnalysisResult
import com.tracebackvisualizer.domain.model.AnalysisSource
import com.tracebackvisualizer.domain.model.ErrorType
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Host-side contract test: runs the real Python analyzer through its CLI and
 * decodes the output with the production Kotlin models. This complements the
 * Android/Chaquopy smoke screen without needing an emulator.
 */
class PythonBridgeContractTest {

    private val pythonExecutable = System.getProperty("pythonExecutable") ?: "python"
    private val pythonSourceDir = File(
        System.getProperty("pythonSourceDir") ?: "src/main/python",
    )

    @Before
    fun requirePython() {
        assumeTrue("Python source directory not found: $pythonSourceDir", pythonSourceDir.isDirectory)
        val process = try {
            ProcessBuilder(pythonExecutable, "--version")
                .redirectErrorStream(true)
                .start()
        } catch (exception: Exception) {
            assumeTrue("Python executable not available: ${exception.message}", false)
            return
        }
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val finished = process.waitFor(20, TimeUnit.SECONDS)
        assumeTrue(
            "Python is not available ($output)",
            finished && process.exitValue() == 0,
        )
    }

    @Test
    fun `python analyzer output decodes into typed Kotlin models`() {
        val code = """
            student = {"name": "Aarav", "marks": 91}
            subject = "Maths"
            print(student["score"])
        """.trimIndent()
        val traceback = """
            Traceback (most recent call last):
              File "main.py", line 3, in <module>
                print(student["score"])
                      ~~~~~~~~~^^^^^^^
            KeyError: 'score'
        """.trimIndent()

        val codeFile = File.createTempFile("traceback_code_", ".py")
        val tracebackFile = File.createTempFile("traceback_text_", ".txt")
        try {
            codeFile.writeText(code, Charsets.UTF_8)
            tracebackFile.writeText(traceback, Charsets.UTF_8)

            val processBuilder = ProcessBuilder(
                pythonExecutable,
                "-m",
                "traceback_analyzer.cli",
                "--code-file",
                codeFile.absolutePath,
                "--traceback-file",
                tracebackFile.absolutePath,
            ).directory(pythonSourceDir)
            processBuilder.environment()["PYTHONIOENCODING"] = "utf-8"

            val process = processBuilder.start()
            val stdout = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val stderr = process.errorStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val finished = process.waitFor(30, TimeUnit.SECONDS)

            assertTrue("Python analyzer timed out", finished)
            assertEquals("Python analyzer failed:\n$stderr", 0, process.exitValue())

            val result = AnalysisJson.instance.decodeFromString<AnalysisResult>(stdout.trim())
            val validated = AnalysisValidator.validate(result, code)

            assertEquals(ErrorType.KEY_ERROR, validated.errorType)
            assertEquals(AnalysisSource.RULES, validated.source)
            assertEquals(3, validated.failingLine)
            assertTrue(validated.latencyMs >= 0)
            assertTrue("Expected a multi-step story", validated.steps.size >= 4)
            assertTrue(
                "Analysis must be explicit about static-only behaviour",
                validated.warnings.any { it.contains("never executed") },
            )
            val student = validated.steps
                .flatMap { it.variableState }
                .first { it.name == "student" }
            assertTrue(student.isKnown)
            assertTrue(student.value.contains("Aarav"))
        } finally {
            codeFile.delete()
            tracebackFile.delete()
        }
    }
}
