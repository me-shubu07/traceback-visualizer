"""Tests for traceback text parsing."""

from __future__ import annotations

import unittest

from traceback_analyzer.traceback_parser import parse_traceback

CODE = """def load(score):
    return score + bonus

print(load(10))
"""


class TracebackParserTest(unittest.TestCase):
    def test_parses_frames_exception_and_failing_line(self) -> None:
        traceback = """Traceback (most recent call last):
  File "main.py", line 4, in <module>
    print(load(10))
  File "main.py", line 2, in load
    return score + bonus
NameError: name 'bonus' is not defined
"""
        parsed = parse_traceback(traceback, CODE.splitlines())

        self.assertEqual(parsed.exception_name, "NameError")
        self.assertEqual(parsed.message, "name 'bonus' is not defined")
        self.assertEqual(len(parsed.frames), 2)
        self.assertEqual(parsed.failing_frame_index, 1)
        failing = parsed.failing_frame
        self.assertIsNotNone(failing)
        self.assertEqual(failing.line, 2)
        self.assertEqual(failing.function, "load")
        self.assertEqual(failing.code_line, "return score + bonus")
        self.assertFalse(parsed.is_syntax_error)
        self.assertEqual(parsed.warnings, ())

    def test_syntax_error_without_traceback_header(self) -> None:
        traceback = '''  File "main.py", line 1
    print("hello"
         ^
SyntaxError: '(' was never closed
'''
        parsed = parse_traceback(traceback, ['print("hello"'])

        self.assertEqual(parsed.exception_name, "SyntaxError")
        self.assertEqual(parsed.message, "'(' was never closed")
        self.assertEqual(len(parsed.frames), 1)
        self.assertEqual(parsed.failing_frame_index, 0)
        self.assertEqual(parsed.failing_frame.code_line, 'print("hello"')
        self.assertTrue(parsed.is_syntax_error)

    def test_ignores_earlier_exception_in_a_chain(self) -> None:
        traceback = """Traceback (most recent call last):
  File "main.py", line 1, in <module>
    1 / 0
ZeroDivisionError: division by zero

During handling of the above exception, another exception occurred:

Traceback (most recent call last):
  File "main.py", line 3, in <module>
    print(missing)
NameError: name 'missing' is not defined
"""
        parsed = parse_traceback(traceback)

        self.assertEqual(parsed.exception_name, "NameError")
        self.assertEqual(len(parsed.frames), 1)
        self.assertEqual(parsed.failing_frame.line, 3)

    def test_prefers_user_frame_over_library_frame(self) -> None:
        traceback = """Traceback (most recent call last):
  File "main.py", line 3, in <module>
    risky()
  File "C:\\Python310\\lib\\site-packages\\demo\\lib.py", line 9, in risky
    boom()
NameError: name 'boom' is not defined
"""
        parsed = parse_traceback(traceback)

        self.assertEqual(len(parsed.frames), 2)
        self.assertTrue(parsed.frames[1].is_library)
        self.assertEqual(parsed.failing_frame_index, 0)
        self.assertTrue(any("library code" in warning for warning in parsed.warnings))

    def test_ambiguous_line_warning_when_source_differs(self) -> None:
        traceback = """Traceback (most recent call last):
  File "main.py", line 1, in <module>
    print(age)
NameError: name 'age' is not defined
"""
        parsed = parse_traceback(traceback, ["print(other)"])

        self.assertTrue(any("does not match" in warning for warning in parsed.warnings))

    def test_message_with_colons_is_preserved(self) -> None:
        traceback = """Traceback (most recent call last):
  File "main.py", line 1, in <module>
    int("x")
ValueError: invalid literal for int() with base 10: 'x'
"""
        parsed = parse_traceback(traceback)

        self.assertEqual(parsed.exception_name, "ValueError")
        self.assertIn("with base 10: 'x'", parsed.message)

    def test_empty_and_unrecognised_input_is_safe(self) -> None:
        self.assertIsNone(parse_traceback("").exception_name)
        self.assertEqual(parse_traceback("").frames, ())

        parsed = parse_traceback("something went wrong\n")
        self.assertIsNone(parsed.exception_name)
        self.assertIsNone(parsed.failing_frame)

    def test_module_not_found_message(self) -> None:
        traceback = """Traceback (most recent call last):
  File "main.py", line 1, in <module>
    import numpi
ModuleNotFoundError: No module named 'numpi'
"""
        parsed = parse_traceback(traceback)

        self.assertEqual(parsed.exception_name, "ModuleNotFoundError")
        self.assertEqual(parsed.message, "No module named 'numpi'")


if __name__ == "__main__":
    unittest.main()
