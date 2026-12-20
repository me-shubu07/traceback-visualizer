"""End-to-end tests for the static analyzer and its JSON contract."""

from __future__ import annotations

import json
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from traceback_analyzer.analyzer import analyze, analyze_json


def runtime_traceback(name: str, line: int, code_line: str, message: str) -> str:
    return (
        "Traceback (most recent call last):\n"
        f'  File "main.py", line {line}, in <module>\n'
        f"    {code_line}\n"
        f"{name}: {message}\n"
    )


def syntax_traceback(line: int, code_line: str, name: str, message: str) -> str:
    return (
        f'  File "main.py", line {line}\n'
        f"    {code_line}\n"
        "    ^\n"
        f"{name}: {message}\n"
    )


class AnalyzerContractTest(unittest.TestCase):
    def test_result_has_the_full_typed_contract(self) -> None:
        code = 'student = {"name": "Aarav", "marks": 91}\nprint(student["score"])\n'
        traceback = runtime_traceback("KeyError", 2, 'print(student["score"])', "'score'")

        result = analyze(code, traceback)

        self.assertEqual(
            set(result.keys()),
            {
                "schemaVersion",
                "errorType",
                "exceptionName",
                "errorMessage",
                "plainEnglish",
                "failingLine",
                "failingLineText",
                "callStack",
                "steps",
                "fix",
                "confidence",
                "source",
                "latencyMs",
                "warnings",
                "analysisMode",
            },
        )
        self.assertEqual(result["schemaVersion"], 1)
        self.assertEqual(result["errorType"], "KEY_ERROR")
        self.assertEqual(result["source"], "RULES")
        self.assertEqual(result["confidence"], "HIGH")
        self.assertEqual(result["analysisMode"], "STATIC_ONLY")
        self.assertIsNotNone(result["fix"])
        self.assertEqual(
            set(result["fix"].keys()),
            {"before", "after", "why", "verified", "disclaimer"},
        )
        self.assertFalse(result["fix"]["verified"])
        self.assertGreaterEqual(len(result["steps"]), 4)
        self.assertIn("never executed", " ".join(result["warnings"]))
        self.assertEqual(
            set(result["steps"][0].keys()),
            {"title", "explanation", "highlightLines", "variableState", "focus"},
        )

    def test_key_error_explains_the_missing_key_and_shows_known_values(self) -> None:
        code = 'student = {"name": "Aarav", "marks": 91}\nsubject = "Maths"\nprint(student["score"])\n'
        traceback = runtime_traceback("KeyError", 3, 'print(student["score"])', "'score'")

        result = analyze(code, traceback)

        self.assertIn("score", result["plainEnglish"])
        variables = {
            item["name"]: item
            for step in result["steps"]
            for item in step["variableState"]
        }
        self.assertTrue(variables["student"]["isKnown"])
        self.assertIn("Aarav", variables["student"]["value"])
        self.assertEqual(variables["subject"]["value"], "'Maths'")

    def test_all_ten_supported_error_types(self) -> None:
        cases = [
            (
                "NAME_ERROR",
                "print(age)\n",
                runtime_traceback("NameError", 1, "print(age)", "name 'age' is not defined"),
            ),
            (
                "TYPE_ERROR",
                'print("score: " + 10)\n',
                runtime_traceback(
                    "TypeError",
                    1,
                    'print("score: " + 10)',
                    "can only concatenate str (not \"int\") to str",
                ),
            ),
            (
                "INDEX_ERROR",
                "items = [1, 2]\nprint(items[5])\n",
                runtime_traceback("IndexError", 2, "print(items[5])", "list index out of range"),
            ),
            (
                "KEY_ERROR",
                'data = {"a": 1}\nprint(data["b"])\n',
                runtime_traceback("KeyError", 2, 'print(data["b"])', "'b'"),
            ),
            (
                "VALUE_ERROR",
                'print(int("abc"))\n',
                runtime_traceback(
                    "ValueError",
                    1,
                    'print(int("abc"))',
                    "invalid literal for int() with base 10: 'abc'",
                ),
            ),
            (
                "ATTRIBUTE_ERROR",
                'text = "abc"\nprint(text.push())\n',
                runtime_traceback(
                    "AttributeError",
                    2,
                    "print(text.push())",
                    "'str' object has no attribute 'push'",
                ),
            ),
            (
                "ZERO_DIVISION_ERROR",
                "print(10 / 0)\n",
                runtime_traceback("ZeroDivisionError", 1, "print(10 / 0)", "division by zero"),
            ),
            (
                "INDENTATION_ERROR",
                "def greet():\nprint('hi')\n",
                syntax_traceback(
                    2,
                    "print('hi')",
                    "IndentationError",
                    "expected an indented block after function definition on line 1",
                ),
            ),
            (
                "SYNTAX_ERROR",
                'print("hi"\n',
                syntax_traceback(1, 'print("hi"', "SyntaxError", "'(' was never closed"),
            ),
            (
                "MODULE_NOT_FOUND_ERROR",
                "import numpi\n",
                runtime_traceback(
                    "ModuleNotFoundError",
                    1,
                    "import numpi",
                    "No module named 'numpi'",
                ),
            ),
        ]

        for expected, code, traceback in cases:
            with self.subTest(expected=expected):
                result = analyze(code, traceback)
                self.assertEqual(result["errorType"], expected)
                self.assertGreaterEqual(len(result["steps"]), 3)
                self.assertEqual(result["source"], "RULES")

    def test_unbound_local_error_is_grouped_with_name_errors(self) -> None:
        code = "def f():\n    print(value)\n    value = 1\n"
        traceback = (
            "Traceback (most recent call last):\n"
            '  File "main.py", line 2, in f\n'
            "    print(value)\n"
            "UnboundLocalError: cannot access local variable 'value' where it is not associated with a value\n"
        )

        result = analyze(code, traceback)

        self.assertEqual(result["errorType"], "NAME_ERROR")
        self.assertEqual(result["exceptionName"], "UnboundLocalError")
        self.assertIn("value", result["plainEnglish"])

    def test_syntax_issue_is_found_without_a_traceback(self) -> None:
        result = analyze('print("hello"\n', "")

        self.assertEqual(result["errorType"], "SYNTAX_ERROR")
        self.assertEqual(result["failingLine"], 1)
        self.assertEqual(result["confidence"], "HIGH")
        self.assertTrue(result["callStack"][0]["isFailingFrame"])
        self.assertTrue(result["warnings"])

    def test_no_traceback_returns_guidance_instead_of_guessing(self) -> None:
        result = analyze("print('hello')\n", "")

        self.assertEqual(result["errorType"], "UNKNOWN_ERROR")
        self.assertIsNone(result["failingLine"])
        self.assertEqual(result["confidence"], "LOW")
        self.assertGreaterEqual(len(result["steps"]), 2)
        self.assertIn("No traceback", result["plainEnglish"])

    def test_unknown_exception_is_labelled_and_not_overclaimed(self) -> None:
        code = 'raise RuntimeError("boom")\n'
        traceback = runtime_traceback("RuntimeError", 1, 'raise RuntimeError("boom")', "boom")

        result = analyze(code, traceback)

        self.assertEqual(result["errorType"], "UNKNOWN_ERROR")
        self.assertEqual(result["confidence"], "MEDIUM")
        self.assertTrue(any("not one of the 10" in warning for warning in result["warnings"]))

    def test_analyzer_never_executes_submitted_code(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            marker = Path(directory) / "executed.txt"
            code = (
                "from pathlib import Path\n"
                f"Path({str(marker)!r}).write_text('executed')\n"
                "print(undefined_name)\n"
            )
            traceback = runtime_traceback(
                "NameError", 3, "print(undefined_name)", "name 'undefined_name' is not defined"
            )

            result = analyze(code, traceback)

            self.assertFalse(marker.exists(), "The analyzer must never run submitted code.")
            self.assertEqual(result["errorType"], "NAME_ERROR")
            self.assertEqual(result["failingLine"], 3)

    def test_malformed_input_returns_a_usable_result(self) -> None:
        result = analyze("print('ok')\x00", "this is not a traceback")
        json.dumps(result)  # Must stay serialisable.

        self.assertEqual(result["source"], "RULES")
        self.assertGreaterEqual(len(result["steps"]), 1)

    def test_code_is_truncated_from_the_end_of_the_traceback(self) -> None:
        code = "# " + ("x" * 100_000) + "\nprint(age)\n"
        traceback = runtime_traceback("NameError", 2, "print(age)", "name 'age' is not defined")

        result = json.loads(analyze_json(code, traceback))

        self.assertTrue(any("Code was too large" in warning for warning in result["warnings"]))
        self.assertGreaterEqual(result["latencyMs"], 0)

    def test_large_traceback_keeps_the_exception_at_the_end(self) -> None:
        traceback = ("junk\n" * 12_000) + runtime_traceback(
            "NameError", 1, "print(age)", "name 'age' is not defined"
        )

        result = json.loads(analyze_json("print(age)\n", traceback))

        self.assertTrue(
            any("Traceback was too large" in warning for warning in result["warnings"])
        )
        self.assertEqual(result["errorType"], "NAME_ERROR")

    def test_internal_failure_still_returns_valid_json(self) -> None:
        with mock.patch(
            "traceback_analyzer.analyzer.analyze", side_effect=RuntimeError("boom")
        ):
            result = json.loads(analyze_json("print(1)\n", "Traceback..."))

        self.assertEqual(result["errorType"], "UNKNOWN_ERROR")
        self.assertEqual(result["source"], "RULES")
        self.assertGreaterEqual(len(result["steps"]), 1)
        self.assertTrue(any("Internal analyzer error" in warning for warning in result["warnings"]))

    def test_json_entry_point_reports_measured_latency(self) -> None:
        result = json.loads(analyze_json("print(1)\n", ""))

        self.assertIsInstance(result["latencyMs"], int)
        self.assertGreaterEqual(result["latencyMs"], 0)


if __name__ == "__main__":
    unittest.main()
