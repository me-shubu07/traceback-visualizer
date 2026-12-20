"""Tests for static AST inspection and variable collection."""

from __future__ import annotations

import ast
import unittest

from traceback_analyzer.ast_analyzer import (
    enclosing_function,
    parse_source,
    static_value,
    visible_variables,
)


def _facts(code: str, line: int) -> dict:
    tree, issue = parse_source(code)
    assert tree is not None and issue is None
    return {fact.name: fact for fact in visible_variables(tree, line)}


class AstAnalyzerTest(unittest.TestCase):
    def test_parse_source_reports_syntax_issue(self) -> None:
        tree, issue = parse_source('print("hello"\n')

        self.assertIsNone(tree)
        self.assertIsNotNone(issue)
        self.assertEqual(issue.name, "SyntaxError")
        self.assertEqual(issue.line, 1)

    def test_literal_values_are_extracted_without_execution(self) -> None:
        tree = ast.parse('value = -3.5\nitems = [1, "two", (3, 4)]\ndata = {"a": 1}')
        self.assertIsNotNone(tree)

        number = static_value(tree.body[0].value)  # type: ignore[attr-defined]
        items = static_value(tree.body[1].value)  # type: ignore[attr-defined]
        data = static_value(tree.body[2].value)  # type: ignore[attr-defined]

        self.assertTrue(number.known)
        self.assertEqual(number.display, "-3.5")
        self.assertEqual(number.type_name, "float")
        self.assertTrue(items.known)
        self.assertEqual(items.type_name, "list")
        self.assertTrue(data.known)
        self.assertEqual(data.type_name, "dict")

    def test_computed_values_are_not_claimed_as_known(self) -> None:
        tree = ast.parse("total = sum([1, 2])")
        value = static_value(tree.body[0].value)  # type: ignore[attr-defined]

        self.assertIsNone(value)

    def test_module_variables_before_the_failing_line(self) -> None:
        code = """name = "Aarav"
scores = [90, 85]
total = sum(scores)
average = total / 2
"""
        facts = _facts(code, 4)

        self.assertEqual(facts["name"].value.display, "'Aarav'")
        self.assertFalse(facts["total"].value.known)
        self.assertNotIn("average", facts)

    def test_function_scope_includes_parameters_locals_and_early_globals(self) -> None:
        code = """limit = 10
def report(score):
    label = "Result"
    print(label, score)
    unused = limit
"""
        facts = _facts(code, 4)

        self.assertIn("score", facts)
        self.assertFalse(facts["score"].value.known)
        self.assertEqual(facts["label"].value.display, "'Result'")
        self.assertEqual(facts["limit"].value.display, "10")
        self.assertNotIn("unused", facts)

    def test_global_assigned_after_function_definition_is_not_claimed(self) -> None:
        code = """def report():
    print(total)

total = 5
"""
        facts = _facts(code, 2)

        self.assertNotIn("total", facts)

    def test_tuple_unpacking_is_marked_unknown(self) -> None:
        code = "a, b = 1, 2\nprint(a)\n"
        facts = _facts(code, 2)

        self.assertIn("a", facts)
        self.assertFalse(facts["a"].value.known)
        self.assertIn("unpacked", facts["a"].value.note or "")

    def test_import_binding_is_not_given_a_fake_value(self) -> None:
        code = "import numpy as np\nprint(np)\n"
        facts = _facts(code, 2)

        self.assertIn("np", facts)
        self.assertFalse(facts["np"].value.known)

    def test_enclosing_function_is_the_innermost_one(self) -> None:
        tree, _ = parse_source(
            """def outer():
    def inner():
        return 1
    return inner()
"""
        )
        self.assertIsNotNone(tree)
        function = enclosing_function(tree, 3)  # type: ignore[arg-type]

        self.assertIsNotNone(function)
        self.assertEqual(function.name, "inner")  # type: ignore[union-attr]

    def test_null_byte_does_not_crash(self) -> None:
        tree, issue = parse_source("print('ok')\x00")

        self.assertIsNone(tree)
        self.assertIsNotNone(issue)

    def test_annotation_only_assignment_is_unknown(self) -> None:
        code = "count: int\nprint(count)\n"
        facts = _facts(code, 2)

        self.assertFalse(facts["count"].value.known)


if __name__ == "__main__":
    unittest.main()
