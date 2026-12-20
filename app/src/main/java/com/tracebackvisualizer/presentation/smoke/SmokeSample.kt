package com.tracebackvisualizer.presentation.smoke

/** A realistic KeyError used to exercise the Phase 1 pipeline on device. */
object SmokeSample {
    val CODE = """
        student = {"name": "Aarav", "marks": 91}
        subject = "Maths"
        print(student["score"])
    """.trimIndent()

    val TRACEBACK = """
        Traceback (most recent call last):
          File "main.py", line 3, in <module>
            print(student["score"])
                  ~~~~~~~~~^^^^^^^
        KeyError: 'score'
    """.trimIndent()
}
