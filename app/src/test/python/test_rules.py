"""Focused tests for the ten error-specific rules and their code suggestions."""

from __future__ import annotations

import unittest

from traceback_analyzer.analyzer import analyze


def runtime(name: str, line: int, code_line: str, message: str) -> str:
    return (
        "Traceback (most recent call last):\n"
        f'  File "main.py", line {line}, in <module>\n'
        f"    {code_line}\n"
        f"{name}: {message}\n"
    )


def syntax(line: int, code_line: str, name: str, message: str) -> str:
    return (
        f'  File "main.py", line {line}\n'
        f"    {code_line}\n"
        "    ^\n"
        f"{name}: {message}\n"
    )


class RuleEngineTest(unittest.TestCase):
    def test_name_typo_is_replaced_with_visible_name(self) -> None:
        result = analyze(
            'user_name = "Aarav"\nprint(usr_name)\n',
            runtime("NameError", 2, "print(usr_name)", "name 'usr_name' is not defined"),
        )
        self.assertEqual(result["errorType"], "NAME_ERROR")
        self.assertIn("user_name", result["plainEnglish"])
        self.assertEqual(result["fix"]["after"], "print(user_name)")
        self.assertFalse(result["fix"]["verified"])

    def test_type_error_converts_the_mismatched_operand(self) -> None:
        result = analyze(
            'age = 21\nprint("Age: " + age)\n',
            runtime(
                "TypeError",
                2,
                'print("Age: " + age)',
                'can only concatenate str (not "int") to str',
            ),
        )
        self.assertIn("str(age)", result["fix"]["after"])
        self.assertIn("text", result["plainEnglish"])

    def test_index_error_uses_a_length_guard(self) -> None:
        result = analyze(
            "marks = [72, 85, 90]\nprint(marks[3])\n",
            runtime("IndexError", 2, "print(marks[3])", "list index out of range"),
        )
        self.assertIn("len(marks) > 3", result["fix"]["after"])
        self.assertIn("out of range", result["fix"]["after"])

    def test_key_error_uses_get(self) -> None:
        result = analyze(
            'student = {"name": "Aarav"}\nprint(student["score"])\n',
            runtime("KeyError", 2, 'print(student["score"])', "'score'"),
        )
        self.assertEqual(result["fix"]["after"], 'print(student.get("score"))')
        self.assertIn("name", result["steps"][2]["explanation"])

    def test_value_error_handles_invalid_text(self) -> None:
        result = analyze(
            'age = int("twelve")\n',
            runtime(
                "ValueError",
                1,
                'age = int("twelve")',
                "invalid literal for int() with base 10: 'twelve'",
            ),
        )
        self.assertIn("except ValueError", result["fix"]["after"])
        self.assertIn("twelve", result["plainEnglish"])

    def test_attribute_error_rewrites_string_append(self) -> None:
        result = analyze(
            'name = "Aarav"\nname.append("!")\n',
            runtime("AttributeError", 2, 'name.append("!")', "'str' object has no attribute 'append'"),
        )
        self.assertEqual(result["fix"]["after"], 'name = name + "!"')
        self.assertIn("immutable", result["steps"][2]["explanation"])

    def test_zero_division_guards_the_divisor(self) -> None:
        result = analyze(
            "total = 120\nstudents = 0\naverage = total / students\n",
            runtime("ZeroDivisionError", 3, "average = total / students", "division by zero"),
        )
        self.assertIn("if students != 0", result["fix"]["after"])
        self.assertIn("Cannot divide by zero", result["fix"]["after"])

    def test_indentation_error_adds_missing_indent(self) -> None:
        result = analyze(
            'def greet():\nprint("Hello")\n',
            syntax(
                2,
                'print("Hello")',
                "IndentationError",
                "expected an indented block after function definition on line 1",
            ),
        )
        self.assertEqual(result["fix"]["after"], '    print("Hello")')

    def test_syntax_error_adds_missing_colon(self) -> None:
        result = analyze(
            'score = 75\nif score > 50\n    print("Pass")\n',
            syntax(2, "if score > 50", "SyntaxError", "expected ':'"),
        )
        self.assertEqual(result["fix"]["after"], "if score > 50:")

    def test_module_error_maps_import_name_to_package(self) -> None:
        result = analyze(
            "import sklearn\n",
            runtime(
                "ModuleNotFoundError",
                1,
                "import sklearn",
                "No module named 'sklearn'",
            ),
        )
        self.assertIn("pip install scikit-learn", result["fix"]["after"])
        self.assertIn("scikit-learn", result["plainEnglish"])


if __name__ == "__main__":
    unittest.main()
