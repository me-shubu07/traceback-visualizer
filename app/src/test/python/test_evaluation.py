"""50-example evaluation harness for the local, deterministic rule engine.

The fixture contains five independent cases for each of the ten supported error
families. Classification accuracy, failing-line accuracy and fix coverage are
measured against the real analyzer; the numbers are printed by the test and are
not hardcoded as marketing claims.
"""

from __future__ import annotations

import json
import unittest
from pathlib import Path

from traceback_analyzer.analyzer import analyze

_CASES_PATH = Path(__file__).parent / "fixtures" / "evaluation_cases.json"


class EvaluationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.cases = json.loads(_CASES_PATH.read_text(encoding="utf-8"))

    def test_50_case_evaluation(self) -> None:
        self.assertEqual(len(self.cases), 50)
        classification_ok = 0
        line_ok = 0
        fix_ok = 0
        expected_fix_ok = 0
        expected_fix_total = 0
        failures: list[str] = []

        for case in self.cases:
            with self.subTest(case=case["id"]):
                result = analyze(case["code"], case["traceback"])

                type_match = result["errorType"] == case["errorType"]
                line_match = result["failingLine"] == case["expectedLine"]
                has_fix = result["fix"] is not None

                classification_ok += int(type_match)
                line_ok += int(line_match)
                fix_ok += int(has_fix)

                if case.get("expectsFix"):
                    expected_fix_total += 1
                    expected_fix_ok += int(has_fix)
                    self.assertIsNotNone(
                        result["fix"],
                        f"{case['id']} should produce a conservative fix",
                    )

                if not type_match or not line_match:
                    failures.append(
                        f"{case['id']}: got {result['errorType']} at line "
                        f"{result['failingLine']}, expected {case['errorType']} at "
                        f"line {case['expectedLine']}"
                    )
                self.assertEqual(result["source"], "RULES")
                self.assertIn(result["confidence"], {"HIGH", "MEDIUM", "LOW"})

        total = len(self.cases)
        print(
            "\n50-case evaluation: "
            f"classification {classification_ok}/{total}, "
            f"failing line {line_ok}/{total}, "
            f"safe fix coverage {fix_ok}/{total}, "
            f"expected-fix cases {expected_fix_ok}/{expected_fix_total}"
        )
        if failures:
            self.fail("\n".join(failures))


if __name__ == "__main__":
    unittest.main()
