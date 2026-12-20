package com.tracebackvisualizer.presentation.input

import com.tracebackvisualizer.domain.model.ErrorType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ErrorExamplesTest {

    @Test
    fun `there is exactly one example for every supported error family`() {
        val examples = ErrorExamples.all
        assertEquals(10, examples.size)
        assertEquals(ErrorType.entries.size - 1, examples.size)
        assertEquals(
            ErrorType.entries.filter { it != ErrorType.UNKNOWN_ERROR }.toSet(),
            examples.map { it.errorType }.toSet(),
        )
        assertEquals(examples.size, examples.map { it.id }.toSet().size)
    }

    @Test
    fun `every example has usable code, traceback and copy`() {
        ErrorExamples.all.forEach { example ->
            assertTrue(example.id.isNotBlank(), "id is blank")
            assertTrue(example.title.isNotBlank(), "${example.id} title is blank")
            assertTrue(example.subtitle.isNotBlank(), "${example.id} subtitle is blank")
            assertTrue(example.code.isNotBlank(), "${example.id} code is blank")
            assertTrue(example.traceback.isNotBlank(), "${example.id} traceback is blank")
            assertTrue(
                example.traceback.contains("Error") ||
                    example.traceback.contains("Exception"),
                "${example.id} traceback has no exception line",
            )
        }
    }

    @Test
    fun `lookup by id rejects unknown ids`() {
        assertEquals("key_error", ErrorExamples.byId("key_error")?.id)
        assertEquals(null, ErrorExamples.byId("does_not_exist"))
        assertEquals(null, ErrorExamples.byId(null))
    }
}
