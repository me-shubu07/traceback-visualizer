"""Static analysis entry point.

Pipeline:
1. Normalise and cap the inputs.
2. Parse the traceback text into frames (no execution).
3. Parse the source code with ``ast`` (no execution).
4. Collect statically visible variables and build a beginner-friendly story.
5. Return JSON that matches the Kotlin models exactly.

This module is intentionally conservative. Unknown values are labelled, never
invented. Rule-specific fixes and richer explanations arrive in Phase 2.
"""

from __future__ import annotations

import json
import re
import time
from typing import Any

from .ast_analyzer import parse_source, visible_variables
from .models import ParsedTraceback, SyntaxIssue
from .rules import RuleInsight, build_rule_insight
from .traceback_parser import parse_traceback

SCHEMA_VERSION = 1
MAX_CODE_CHARS = 100_000
MAX_TRACEBACK_CHARS = 50_000

_ERROR_TYPE_BY_EXCEPTION = {
    "NameError": "NAME_ERROR",
    "UnboundLocalError": "NAME_ERROR",
    "TypeError": "TYPE_ERROR",
    "IndexError": "INDEX_ERROR",
    "KeyError": "KEY_ERROR",
    "ValueError": "VALUE_ERROR",
    "AttributeError": "ATTRIBUTE_ERROR",
    "ZeroDivisionError": "ZERO_DIVISION_ERROR",
    "IndentationError": "INDENTATION_ERROR",
    "TabError": "INDENTATION_ERROR",
    "SyntaxError": "SYNTAX_ERROR",
    "ModuleNotFoundError": "MODULE_NOT_FOUND_ERROR",
}

_PLAIN_ENGLISH = {
    "NAME_ERROR": (
        "Python tried to use a variable or function name that did not exist at that moment. "
        "The name may be misspelled, defined later, or created in a different scope."
    ),
    "TYPE_ERROR": (
        "Python received a value of the wrong type for this operation, so it refused to continue. "
        "For example, it cannot add text and a number together directly."
    ),
    "INDEX_ERROR": (
        "Python tried to read a position that does not exist in a sequence. "
        "Remember that Python counts list positions starting at 0."
    ),
    "KEY_ERROR": (
        "Python looked for a dictionary key that is not present. "
        "The key may be misspelled or may never have been added to the dictionary."
    ),
    "VALUE_ERROR": (
        "The value had the right type, but it was not acceptable for this operation. "
        "For example, the text passed to int() was not a number."
    ),
    "ATTRIBUTE_ERROR": (
        "Python tried to use an attribute or method that this object does not have. "
        "The object may be a different type than expected, or the name may be misspelled."
    ),
    "ZERO_DIVISION_ERROR": (
        "A division or modulo operation tried to divide by zero. "
        "Python cannot calculate that result."
    ),
    "INDENTATION_ERROR": (
        "Python uses indentation to decide which lines belong to the same block. "
        "The spacing here is inconsistent, so Python could not build the block structure."
    ),
    "SYNTAX_ERROR": (
        "Python reads the whole file before running it. It found code that breaks Python's grammar, "
        "so the program did not run at all."
    ),
    "MODULE_NOT_FOUND_ERROR": (
        "Python could not find the module you tried to import. "
        "The package may be misspelled, not installed, or unavailable in this environment."
    ),
    "UNKNOWN_ERROR": (
        "Python stopped because of an error that the local rule set does not cover yet. "
        "The information below is still based only on the source and traceback text."
    ),
}

_FIX_HINTS = {
    "NAME_ERROR": (
        "Check the spelling of the missing name. If it is created later, move the definition above "
        "the line that uses it. If it belongs to a function, make sure it is passed in as a parameter."
    ),
    "TYPE_ERROR": (
        "Look at the types on both sides of the failing operation. Convert values explicitly with "
        "int(), str(), float() or list() only when that conversion makes sense."
    ),
    "INDEX_ERROR": (
        "Check the list length and the index you requested. Valid positions are 0 to length - 1. "
        "Use a membership or length check when the data may be shorter than expected."
    ),
    "KEY_ERROR": (
        "Print or inspect the available keys and compare them with the key you used. If the key is "
        "optional, use dict.get() or check 'if key in data' before reading it."
    ),
    "VALUE_ERROR": (
        "Check the value before converting or parsing it. Guard with a try/except ValueError only "
        "where a bad value is genuinely expected."
    ),
    "ATTRIBUTE_ERROR": (
        "Check the object's actual type and the spelling of the attribute. A value received from "
        "input, JSON or a function may not be the type you expected."
    ),
    "ZERO_DIVISION_ERROR": (
        "Check the divisor before dividing. If zero is possible, handle it explicitly and decide "
        "what result your program should produce in that case."
    ),
    "INDENTATION_ERROR": (
        "Use four spaces for each indentation level and never mix tabs with spaces. Align the body "
        "of a block under its opening statement."
    ),
    "SYNTAX_ERROR": (
        "Look at the reported line and the line just before it. Check brackets, quotes, colons and "
        "commas. Python's caret often points just after the real mistake."
    ),
    "MODULE_NOT_FOUND_ERROR": (
        "Check the module name and install the package in the same Python environment used to run "
        "the program. Remember that a file name is not always the same as its package name."
    ),
    "UNKNOWN_ERROR": (
        "Read the final line of the traceback and compare it with the highlighted code. Reproduce "
        "the problem with the smallest possible example before changing the whole program."
    ),
}

_POLICY_WARNINGS = (
    "Static analysis only: your code was parsed, never executed.",
    "Values that can only be determined at runtime are marked UNKNOWN and are never guessed.",
)

_QUOTED_RE = re.compile(r"['\"‘]([^'\"’”]+)['\"’]")


def analyze(code: str, traceback_text: str) -> dict[str, Any]:
    """Analyze one code/traceback pair and return a JSON-ready dictionary."""
    code = _normalize(code)
    traceback_text = _normalize(traceback_text)
    warnings: list[str] = list(_POLICY_WARNINGS)

    code, code_truncated = _truncate_code(code)
    traceback_text, traceback_truncated = _truncate_traceback(traceback_text)
    if code_truncated:
        warnings.append(
            f"Code was too large. Only the first {MAX_CODE_CHARS} characters were analyzed."
        )
    if traceback_truncated:
        warnings.append(
            f"Traceback was too large. Only the last {MAX_TRACEBACK_CHARS} characters were analyzed."
        )

    code_lines = code.splitlines()
    tree, syntax_issue = parse_source(code)
    if not traceback_text.strip() and syntax_issue is None:
        if not code.strip():
            warnings.append("No Python code was provided.")
        return _no_traceback_result(code=code, has_tree=tree is not None, warnings=warnings)

    parsed = (
        parse_traceback(traceback_text, code_lines)
        if traceback_text.strip()
        else ParsedTraceback(None, "", (), None, False, ())
    )
    warnings.extend(parsed.warnings)

    exception_name = parsed.exception_name
    error_message = parsed.message
    if exception_name is None and syntax_issue is not None:
        exception_name = syntax_issue.name
        error_message = syntax_issue.message

    short_exception_name = (exception_name or "").rsplit(".", 1)[-1]
    error_type = _ERROR_TYPE_BY_EXCEPTION.get(short_exception_name, "UNKNOWN_ERROR")
    is_syntax_context = error_type in ("SYNTAX_ERROR", "INDENTATION_ERROR")

    failing_frame = parsed.failing_frame
    failing_line = failing_frame.line if failing_frame else None
    if failing_line is None and parsed.exception_name is None and syntax_issue is not None:
        failing_line = syntax_issue.line

    failing_line_text = _line_text(code_lines, failing_line)
    if failing_line_text is None and failing_frame is not None:
        failing_line_text = failing_frame.code_line
    if failing_line_text is None and syntax_issue is not None:
        failing_line_text = syntax_issue.text

    call_stack = _call_stack_json(parsed)
    if not call_stack and failing_line is not None and is_syntax_context:
        call_stack = [
            {
                "file": "main.py",
                "line": failing_line,
                "function": "<module>",
                "codeLine": failing_line_text,
                "isFailingFrame": True,
            }
        ]

    variables = (
        visible_variables(tree, failing_line) if tree is not None and failing_line is not None else []
    )
    variable_json = _variables_json(variables)

    if parsed.exception_name and syntax_issue is not None and not is_syntax_context:
        warnings.append(
            "The pasted code has its own syntax error, so the runtime traceback and the code "
            "may not match. Variable information was skipped."
        )
    elif parsed.is_syntax_error and syntax_issue is None and code.strip():
        warnings.append(
            "The pasted code parses successfully, but the traceback reports a syntax error. "
            "Make sure the code and traceback come from the same version of the file."
        )
    if exception_name is None:
        warnings.append(
            "The exception line could not be read. Paste the final line of the traceback, such as "
            "'NameError: name x is not defined'."
        )
    if error_type == "UNKNOWN_ERROR" and exception_name is not None:
        warnings.append(
            f"{exception_name} is not one of the 10 built-in rule types yet. "
            "The explanation is intentionally general."
        )
    if not code.strip():
        warnings.append("No Python code was provided, so AST and variable checks were skipped.")

    insight = build_rule_insight(
        error_type=error_type,
        exception_name=exception_name,
        message=error_message,
        code=code,
        code_lines=code_lines,
        failing_line=failing_line,
        failing_line_text=failing_line_text,
        tree=tree,
        variables=variables,
    )
    warnings.extend(insight.warnings)

    plain_english = insight.explanation or _plain_english(
        error_type, exception_name, error_message
    )
    steps = _build_story(
        error_type=error_type,
        exception_name=exception_name,
        error_message=error_message,
        plain_english=plain_english,
        failing_line=failing_line,
        failing_line_text=failing_line_text,
        is_syntax_context=is_syntax_context,
        call_stack=call_stack,
        variable_json=variable_json,
        has_tree=tree is not None,
        failing_frame_file=_failing_file(parsed),
        failing_function=_failing_function(parsed),
        insight=insight,
    )
    confidence = _confidence(
        error_type=error_type,
        exception_name=exception_name,
        syntax_issue=syntax_issue,
        failing_line=failing_line,
        has_tree=tree is not None,
        is_syntax_context=is_syntax_context,
    )

    return _make_result(
        error_type=error_type,
        exception_name=exception_name or "",
        error_message=error_message,
        plain_english=plain_english,
        failing_line=failing_line,
        failing_line_text=failing_line_text,
        call_stack=call_stack,
        steps=steps,
        confidence=confidence,
        warnings=warnings,
        fix=insight.fix,
    )


def analyze_json(code: str, traceback_text: str) -> str:
    """Chaquopy entry point. Never raises for malformed user input."""
    started = time.perf_counter()
    try:
        result = analyze(code or "", traceback_text or "")
    except Exception as error:  # noqa: BLE001 - bridge must return valid JSON
        result = _internal_error_result(type(error).__name__)
    result["latencyMs"] = max(0, int((time.perf_counter() - started) * 1000))
    return json.dumps(result, ensure_ascii=False, separators=(",", ":"))


def _build_story(
    *,
    error_type: str,
    exception_name: str | None,
    error_message: str,
    plain_english: str,
    failing_line: int | None,
    failing_line_text: str | None,
    is_syntax_context: bool,
    call_stack: list[dict[str, Any]],
    variable_json: list[dict[str, Any]],
    has_tree: bool,
    failing_frame_file: str,
    failing_function: str,
    insight: RuleInsight,
) -> list[dict[str, Any]]:
    steps: list[dict[str, Any]] = []

    if failing_line is not None:
        location = f"line {failing_line}"
        if failing_function not in ("", "<module>"):
            location += f" inside {failing_function}()"
        explanation = f"The traceback points to {location} of {failing_frame_file}. Python stopped here."
        snippet = (failing_line_text or "").strip()
        if snippet:
            explanation += f" The code on that line is: {_truncate_text(snippet, 120)}"
        steps.append(
            _story_step(
                title="Python stopped here",
                explanation=explanation,
                highlight_lines=[failing_line],
                focus="CODE",
            )
        )
    else:
        steps.append(
            _story_step(
                title="Python raised an error",
                explanation=(
                    "A usable line number was not found in this traceback. Paste the complete red "
                    "message, including every File line, so the analyzer can point to the exact line."
                ),
                focus="OVERVIEW",
            )
        )

    exact_message = exception_name or "the error"
    if error_message:
        exact_message += f": {error_message}"
    details = plain_english
    if exception_name:
        details += f' Python\'s exact message was: "{_truncate_text(exact_message, 300)}"'
    steps.append(
        _story_step(
            title="What the error means",
            explanation=details,
            highlight_lines=_optional_line(failing_line),
            focus="OVERVIEW",
        )
    )

    if insight.evidence:
        steps.append(
            _story_step(
                title="Evidence in your code",
                explanation=insight.evidence,
                highlight_lines=_optional_line(failing_line),
                focus="CODE",
            )
        )

    if has_tree and failing_line is not None:
        known_count = sum(1 for item in variable_json if item["isKnown"])
        if variable_json:
            explanation = (
                f"The analyzer found {len(variable_json)} name(s) visible before line "
                f"{failing_line}. {known_count} value(s) could be read directly from the source. "
                "Names marked UNKNOWN are only available while the program runs; they are never guessed."
            )
        else:
            explanation = (
                "No variable names were visible before this line. This can happen when the failing "
                "line is at the top of the file or when values are created at runtime. "
                "Unknown information stays marked, never invented."
            )
        steps.append(
            _story_step(
                title="Variables at this point",
                explanation=explanation,
                variable_state=variable_json,
                focus="VARIABLES",
            )
        )

    if call_stack:
        if is_syntax_context:
            stack_explanation = (
                "Python checks the whole file before running anything. There is no real call stack "
                "for a syntax or indentation error; the highlighted frame is the place the parser rejected."
            )
        elif len(call_stack) == 1:
            stack_explanation = (
                "Python was running this file directly, so there is one frame. When the program grows, "
                "this panel will show every function call that led to the error."
            )
        else:
            order = " → ".join(
                f"{frame['function']} (line {frame['line'] or '?'})" for frame in call_stack[:8]
            )
            if len(call_stack) > 8:
                order += " → …"
            stack_explanation = (
                f"Python called your code in this order: {order}. The highlighted frame is where "
                "execution stopped. When debugging, read from the last frame upward."
            )
        steps.append(
            _story_step(
                title="How Python got here",
                explanation=stack_explanation,
                highlight_lines=_optional_line(failing_line),
                focus="CALL_STACK",
            )
        )

    hint = insight.fix_hint or _FIX_HINTS.get(error_type, _FIX_HINTS["UNKNOWN_ERROR"])
    if insight.fix:
        explanation = (
            f"{hint} A conservative before/after suggestion is included below. "
            "Treat it as a debugging direction, not a guaranteed fix."
        )
    else:
        explanation = (
            f"{hint} The analyzer could not produce a safe code edit without guessing, "
            "so use this as a direction and change one thing at a time."
        )
    steps.append(
        _story_step(
            title="How to move forward",
            explanation=explanation,
            highlight_lines=_optional_line(failing_line),
            focus="FIX",
        )
    )
    return steps


def _no_traceback_result(
    *,
    code: str,
    has_tree: bool,
    warnings: list[str],
) -> dict[str, Any]:
    steps = [
        _story_step(
            title="No traceback yet",
            explanation=(
                "The analyzer needs the red error message that Python prints. Without it, the app "
                "cannot know which line failed while the program was running."
            ),
            focus="OVERVIEW",
        )
    ]
    if not code.strip():
        steps.append(
            _story_step(
                title="No code either",
                explanation="Paste the Python file you are debugging into the code editor.",
                focus="CODE",
            )
        )
    elif has_tree:
        steps.append(
            _story_step(
                title="Code check",
                explanation=(
                    "The pasted code parses successfully, so its syntax is valid. That is good news, "
                    "but a runtime error can only be located with the traceback."
                ),
                focus="CODE",
            )
        )
    steps.append(
        _story_step(
            title="What to paste",
            explanation=(
                "Copy everything from 'Traceback (most recent call last):' down to the final "
                "exception line. Then run the analysis again."
            ),
            focus="OVERVIEW",
        )
    )
    return _make_result(
        error_type="UNKNOWN_ERROR",
        exception_name="",
        error_message="",
        plain_english=(
            "No traceback was provided, so the app cannot identify which error Python hit. "
            "Paste the complete red error message to get a step-by-step explanation."
        ),
        failing_line=None,
        failing_line_text=None,
        call_stack=[],
        steps=steps,
        confidence="LOW",
        warnings=warnings + ["No traceback was provided for analysis."],
    )


def _plain_english(error_type: str, exception_name: str | None, message: str) -> str:
    base = _PLAIN_ENGLISH.get(error_type, _PLAIN_ENGLISH["UNKNOWN_ERROR"])

    if error_type == "NAME_ERROR":
        name = _first_quoted(message)
        if name:
            return (
                f"Python needed the name '{name}', but no value with that name existed at that moment. "
                "It may be misspelled, created after this line, or created inside a different scope."
            )
    if error_type == "KEY_ERROR":
        key = _first_quoted(message)
        if key:
            return (
                f"The dictionary has no key named '{key}'. Python looked it up and found nothing, "
                "so it raised KeyError instead of returning a value."
            )
    if error_type == "MODULE_NOT_FOUND_ERROR":
        module = _first_quoted(message)
        if module:
            return (
                f"Python could not find the module '{module}'. It may be misspelled, not installed, "
                "or installed in a different Python environment."
            )
    if error_type == "ATTRIBUTE_ERROR":
        attribute = _attribute_name(message)
        if attribute:
            return (
                f"The object does not have an attribute or method named '{attribute}'. "
                "Check the object's real type and the spelling of the attribute."
            )
    if exception_name and error_type == "UNKNOWN_ERROR":
        return (
            f"Python stopped because of {exception_name}. The local rule set does not cover this "
            "error type yet, so this explanation stays general rather than guessing a cause."
        )
    return base


def _make_result(
    *,
    error_type: str,
    exception_name: str,
    error_message: str,
    plain_english: str,
    failing_line: int | None,
    failing_line_text: str | None,
    call_stack: list[dict[str, Any]],
    steps: list[dict[str, Any]],
    confidence: str,
    warnings: list[str],
    fix: dict[str, Any] | None = None,
) -> dict[str, Any]:
    return {
        "schemaVersion": SCHEMA_VERSION,
        "errorType": error_type,
        "exceptionName": exception_name,
        "errorMessage": error_message,
        "plainEnglish": plain_english,
        "failingLine": failing_line,
        "failingLineText": failing_line_text,
        "callStack": call_stack,
        "steps": steps,
        "fix": fix,
        "confidence": confidence,
        "source": "RULES",
        "latencyMs": 0,
        "warnings": list(dict.fromkeys(warnings)),
        "analysisMode": "STATIC_ONLY",
    }


def _story_step(
    *,
    title: str,
    explanation: str,
    highlight_lines: list[int] | None = None,
    variable_state: list[dict[str, Any]] | None = None,
    focus: str,
) -> dict[str, Any]:
    return {
        "title": title,
        "explanation": explanation,
        "highlightLines": list(dict.fromkeys(highlight_lines or [])),
        "variableState": variable_state or [],
        "focus": focus,
    }


def _variables_json(variables: list[Any]) -> list[dict[str, Any]]:
    scope_notes = {
        "parameter": "function parameter",
        "local": "local variable",
        "global": "module-level variable",
    }
    result = []
    for fact in variables:
        notes = []
        if fact.value.note:
            notes.append(fact.value.note)
        scope_note = scope_notes.get(fact.scope)
        if scope_note and all(scope_note not in note for note in notes):
            notes.append(scope_note)
        result.append(
            {
                "name": fact.name,
                "value": fact.value.display,
                "typeName": fact.value.type_name,
                "isKnown": fact.value.known,
                "note": "; ".join(notes) if notes else None,
            }
        )
    return result


def _call_stack_json(parsed: ParsedTraceback) -> list[dict[str, Any]]:
    return [
        {
            "file": frame.file,
            "line": frame.line,
            "function": frame.function,
            "codeLine": frame.code_line,
            "isFailingFrame": index == parsed.failing_frame_index,
        }
        for index, frame in enumerate(parsed.frames)
    ]


def _confidence(
    *,
    error_type: str,
    exception_name: str | None,
    syntax_issue: SyntaxIssue | None,
    failing_line: int | None,
    has_tree: bool,
    is_syntax_context: bool,
) -> str:
    if exception_name is None and syntax_issue is None:
        return "LOW"
    if failing_line is None:
        return "MEDIUM"
    if not has_tree:
        if is_syntax_context and syntax_issue is not None:
            return "HIGH"
        return "MEDIUM"
    if error_type == "UNKNOWN_ERROR":
        return "MEDIUM"
    return "HIGH"


def _internal_error_result(error_name: str) -> dict[str, Any]:
    return _make_result(
        error_type="UNKNOWN_ERROR",
        exception_name="",
        error_message="",
        plain_english=(
            "The analyzer hit an internal problem while reading this input. "
            "Your code was not executed."
        ),
        failing_line=None,
        failing_line_text=None,
        call_stack=[],
        steps=[
            _story_step(
                title="Analyzer could not finish",
                explanation=(
                    "Something inside the static analyzer failed for this input. Try a smaller "
                    "example or paste the traceback again. No user code was run."
                ),
                focus="OVERVIEW",
            )
        ],
        confidence="LOW",
        warnings=[f"Internal analyzer error ({error_name}). No user code was executed."],
    )


def _line_text(code_lines: list[str], line: int | None) -> str | None:
    if line is None or not 1 <= line <= len(code_lines):
        return None
    return code_lines[line - 1]


def _failing_file(parsed: ParsedTraceback) -> str:
    frame = parsed.failing_frame
    return frame.file if frame else "your file"


def _failing_function(parsed: ParsedTraceback) -> str:
    frame = parsed.failing_frame
    return frame.function if frame else "<module>"


def _first_quoted(text: str) -> str | None:
    match = _QUOTED_RE.search(text or "")
    return match.group(1) if match else None


def _attribute_name(message: str) -> str | None:
    match = re.search(r"has no attribute ['\"]([^'\"]+)['\"]", message or "")
    return match.group(1) if match else _first_quoted(message)


def _optional_line(line: int | None) -> list[int]:
    return [line] if line is not None and line > 0 else []


def _truncate_text(text: str, limit: int) -> str:
    return text if len(text) <= limit else text[: limit - 1].rstrip() + "…"


def _normalize(text: str) -> str:
    normalized = (text or "").replace("\r\n", "\n").replace("\r", "\n")
    return normalized.lstrip("\ufeff")


def _truncate_code(code: str) -> tuple[str, bool]:
    if len(code) <= MAX_CODE_CHARS:
        return code, False
    return code[:MAX_CODE_CHARS], True


def _truncate_traceback(traceback_text: str) -> tuple[str, bool]:
    # The exception line and deepest frames are at the end of a traceback.
    if len(traceback_text) <= MAX_TRACEBACK_CHARS:
        return traceback_text, False
    return traceback_text[-MAX_TRACEBACK_CHARS:], True
