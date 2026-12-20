package com.tracebackvisualizer.presentation.input

import com.tracebackvisualizer.domain.model.ErrorType

data class ErrorExample(
    val id: String,
    val errorType: ErrorType,
    val title: String,
    val subtitle: String,
    val code: String,
    val traceback: String,
)

/** Ten curated examples, one for each supported error family. */
object ErrorExamples {
    val all: List<ErrorExample> = listOf(
        ErrorExample(
            id = "name_error",
            errorType = ErrorType.NAME_ERROR,
            title = "A name that does not exist",
            subtitle = "A misspelled function call",
            code = """
                def greet():
                    print("Hello")

                greet_me()
            """.trimIndent(),
            traceback = """
                Traceback (most recent call last):
                  File "main.py", line 4, in <module>
                    greet_me()
                NameError: name 'greet_me' is not defined
            """.trimIndent(),
        ),
        ErrorExample(
            id = "type_error",
            errorType = ErrorType.TYPE_ERROR,
            title = "Text plus a number",
            subtitle = "Two incompatible operand types",
            code = """
                age = 21
                message = "Age: " + age
                print(message)
            """.trimIndent(),
            traceback = """
                Traceback (most recent call last):
                  File "main.py", line 2, in <module>
                    message = "Age: " + age
                TypeError: can only concatenate str (not "int") to str
            """.trimIndent(),
        ),
        ErrorExample(
            id = "index_error",
            errorType = ErrorType.INDEX_ERROR,
            title = "One step past the end",
            subtitle = "A list index that is too large",
            code = """
                marks = [72, 85, 90]
                print(marks[3])
            """.trimIndent(),
            traceback = """
                Traceback (most recent call last):
                  File "main.py", line 2, in <module>
                    print(marks[3])
                IndexError: list index out of range
            """.trimIndent(),
        ),
        ErrorExample(
            id = "key_error",
            errorType = ErrorType.KEY_ERROR,
            title = "A missing dictionary key",
            subtitle = "Looking up a key that was never added",
            code = """
                student = {"name": "Aarav", "marks": 91}
                print(student["score"])
            """.trimIndent(),
            traceback = """
                Traceback (most recent call last):
                  File "main.py", line 2, in <module>
                    print(student["score"])
                KeyError: 'score'
            """.trimIndent(),
        ),
        ErrorExample(
            id = "value_error",
            errorType = ErrorType.VALUE_ERROR,
            title = "Text that is not a number",
            subtitle = "int() receives a word",
            code = """
                age = int("twelve")
                print("Age:", age)
            """.trimIndent(),
            traceback = """
                Traceback (most recent call last):
                  File "main.py", line 1, in <module>
                    age = int("twelve")
                ValueError: invalid literal for int() with base 10: 'twelve'
            """.trimIndent(),
        ),
        ErrorExample(
            id = "attribute_error",
            errorType = ErrorType.ATTRIBUTE_ERROR,
            title = "A string has no append",
            subtitle = "Calling a method that does not exist",
            code = """
                name = "Aarav"
                name.append("!")
                print(name)
            """.trimIndent(),
            traceback = """
                Traceback (most recent call last):
                  File "main.py", line 2, in <module>
                    name.append("!")
                AttributeError: 'str' object has no attribute 'append'
            """.trimIndent(),
        ),
        ErrorExample(
            id = "zero_division_error",
            errorType = ErrorType.ZERO_DIVISION_ERROR,
            title = "Dividing by an empty group",
            subtitle = "The divisor is zero",
            code = """
                total = 120
                students = 0
                average = total / students
                print(average)
            """.trimIndent(),
            traceback = """
                Traceback (most recent call last):
                  File "main.py", line 3, in <module>
                    average = total / students
                ZeroDivisionError: division by zero
            """.trimIndent(),
        ),
        ErrorExample(
            id = "indentation_error",
            errorType = ErrorType.INDENTATION_ERROR,
            title = "A function body with no indent",
            subtitle = "Python cannot see the block",
            code = """
                def greet():
                print("Hello")

                greet()
            """.trimIndent(),
            traceback = """
                  File "main.py", line 2
                    print("Hello")
                    ^
                IndentationError: expected an indented block after function definition on line 1
            """.trimIndent(),
        ),
        ErrorExample(
            id = "syntax_error",
            errorType = ErrorType.SYNTAX_ERROR,
            title = "A missing colon",
            subtitle = "The grammar rejects the if statement",
            code = """
                score = 75
                if score > 50
                    print("Pass")
            """.trimIndent(),
            traceback = """
                  File "main.py", line 2
                    if score > 50
                                ^
                SyntaxError: expected ':'
            """.trimIndent(),
        ),
        ErrorExample(
            id = "module_not_found_error",
            errorType = ErrorType.MODULE_NOT_FOUND_ERROR,
            title = "A package that is not installed",
            subtitle = "The import name and package name differ",
            code = """
                import sklearn

                model = sklearn.linear_model.LinearRegression()
                print(model)
            """.trimIndent(),
            traceback = """
                Traceback (most recent call last):
                  File "main.py", line 1, in <module>
                    import sklearn
                ModuleNotFoundError: No module named 'sklearn'
            """.trimIndent(),
        ),
    )

    fun byId(id: String?): ErrorExample? = all.firstOrNull { it.id == id }
}
