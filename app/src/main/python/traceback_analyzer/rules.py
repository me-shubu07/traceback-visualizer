"""Error-specific rule engine.

Every rule works from text that CPython printed plus the source parsed by
``ast``. Nothing here executes submitted code. Code suggestions are hypotheses:
they are always marked unverified and are deliberately conservative.
"""

from __future__ import annotations

import ast
import difflib
import re
from dataclasses import dataclass
from typing import Any

from .models import StaticValue, VariableFact

_QUOTED_RE = re.compile(r"['\"‘]([^'\"’”]+)['\"’]")
_OPERAND_RE = re.compile(
    r"unsupported operand type\(s\) for (?P<op>[^:]+): "
    r"'(?P<left>[^']+)' and '(?P<right>[^']+)'"
)
_CONCAT_RE = re.compile(
    r"can only concatenate (?P<left>[A-Za-z_][\w.]*) \(not \"(?P<right>[^\"]+)\"\) to (?P<target>[A-Za-z_][\w.]*)"
)
_ATTRIBUTE_RE = re.compile(r"'([^']+)' object has no attribute '([^']+)'")
_NO_LEN_RE = re.compile(r"object of type '([^']+)' has no len\(\)")
_NOT_CALLABLE_RE = re.compile(r"'([^']+)' object is not callable")

_DISCLAIMER = (
    "This suggestion is not guaranteed to work. Review it and run the corrected code yourself."
)

_PACKAGE_NAMES = {
    "cv2": "opencv-python",
    "PIL": "Pillow",
    "bs4": "beautifulsoup4",
    "sklearn": "scikit-learn",
    "skimage": "scikit-image",
    "yaml": "PyYAML",
    "dotenv": "python-dotenv",
    "Crypto": "pycryptodome",
    "jwt": "PyJWT",
    "serial": "pyserial",
    "OpenSSL": "pyOpenSSL",
    "dateutil": "python-dateutil",
}

_STDLIB_HINT = (
    "This looks like a standard-library module. Check the spelling and the Python version: "
    "some modules were added or renamed in newer releases."
)

_STR_METHODS = ("append", "push", "add", "insert", "extend")


@dataclass(frozen=True)
class RuleInsight:
    """Extra, rule-specific content layered on top of the generic story."""

    explanation: str | None = None
    evidence: str | None = None
    fix: dict[str, Any] | None = None
    fix_hint: str | None = None
    warnings: tuple[str, ...] = ()


@dataclass(frozen=True)
class _Subscript:
    node: ast.Subscript
    container: ast.AST
    container_source: str
    index_source: str | None
    index_value: int | str | None


@dataclass(frozen=True)
class _BinOp:
    node: ast.BinOp
    left_source: str
    right_source: str
    operator: str


def build_rule_insight(
    *,
    error_type: str,
    exception_name: str | None,
    message: str,
    code: str,
    code_lines: list[str],
    failing_line: int | None,
    failing_line_text: str | None,
    tree: ast.Module | None,
    variables: list[VariableFact],
) -> RuleInsight:
    """Return the best rule-specific explanation and optional safe suggestion."""
    context = _Context(
        error_type=error_type,
        exception_name=exception_name,
        message=message,
        code=code,
        code_lines=code_lines,
        failing_line=failing_line,
        failing_line_text=failing_line_text,
        tree=tree,
        variables=variables,
    )
    builders = {
        "NAME_ERROR": _name_error,
        "TYPE_ERROR": _type_error,
        "INDEX_ERROR": _index_error,
        "KEY_ERROR": _key_error,
        "VALUE_ERROR": _value_error,
        "ATTRIBUTE_ERROR": _attribute_error,
        "ZERO_DIVISION_ERROR": _zero_division_error,
        "INDENTATION_ERROR": _indentation_error,
        "SYNTAX_ERROR": _syntax_error,
        "MODULE_NOT_FOUND_ERROR": _module_not_found_error,
    }
    builder = builders.get(error_type)
    return builder(context) if builder else RuleInsight()


@dataclass(frozen=True)
class _Context:
    error_type: str
    exception_name: str | None
    message: str
    code: str
    code_lines: list[str]
    failing_line: int | None
    failing_line_text: str | None
    tree: ast.Module | None
    variables: list[VariableFact]

    @property
    def line_text(self) -> str:
        return (self.failing_line_text or "").strip()


def _name_error(context: _Context) -> RuleInsight:
    name = _first_quoted(context.message)
    if not name:
        return RuleInsight()

    local = (context.exception_name or "").rsplit(".", 1)[-1] == "UnboundLocalError"
    visible_names = [fact.name for fact in context.variables]
    close = difflib.get_close_matches(name, visible_names, n=1, cutoff=0.72)
    later_assignment = _first_assignment_after(context, name)

    explanation = (
        f"The name '{name}' was used before Python had a value for it. "
        if not local
        else f"The local variable '{name}' exists in this function, but it had no value yet. "
    )
    if local:
        explanation += (
            "Python marks a name as local when it is assigned anywhere in the function. "
            "Reading it before that assignment raises UnboundLocalError."
        )
    elif later_assignment is not None:
        explanation += (
            f"An assignment to '{name}' appears later on line {later_assignment.lineno}, "
            "but Python runs lines from top to bottom."
        )
    elif close:
        explanation += (
            f"The closest name visible here is '{close[0]}', which suggests a possible typo."
        )
    else:
        explanation += (
            "It may be misspelled, created in another scope, or imported only inside a branch."
        )

    evidence_parts = []
    if close:
        evidence_parts.append(f"Did you mean '{close[0]}'? It is visible before this line.")
    if later_assignment is not None:
        evidence_parts.append(
            f"'{name}' is assigned on line {later_assignment.lineno}: "
            f"{_source_line(context, later_assignment.lineno)}"
        )
    if local:
        assignments = _assignments_inside_function(context, name)
        if assignments:
            evidence_parts.append(
                "Assignments inside this function: lines "
                + ", ".join(str(node.lineno) for node in assignments)
                + "."
            )
    evidence = " ".join(evidence_parts) if evidence_parts else None

    fix = None
    if close and context.line_text:
        fixed_line = _replace_identifier(context.line_text, name, close[0])
        if fixed_line != context.line_text:
            fix = _fix(
                context.line_text,
                _indent_like(fixed_line, context.failing_line_text or ""),
                f"Replace the misspelled name with '{close[0]}', which is visible at this point.",
            )
    elif later_assignment is not None and context.failing_line is not None:
        block = _node_lines(context, later_assignment)
        current = _indent_like(context.line_text, context.failing_line_text or "")
        if block and current:
            after = block + "\n" + current
            fix = _fix(
                context.line_text,
                after,
                f"Move the assignment to '{name}' above the line that reads it.",
            )
    elif local:
        assignments = _assignments_inside_function(context, name)
        if assignments and context.failing_line is not None:
            first = assignments[0]
            block = _node_lines(context, first)
            current = _indent_like(context.line_text, context.failing_line_text or "")
            if block and current and first.lineno > context.failing_line:
                fix = _fix(
                    context.line_text,
                    block + "\n" + current,
                    f"Give the local variable '{name}' a value before it is read.",
                )

    return RuleInsight(
        explanation=explanation,
        evidence=evidence,
        fix=fix,
        fix_hint=(
            "Define the name before this line, correct the spelling, or pass the value into "
            "the function as a parameter."
        ),
    )


def _type_error(context: _Context) -> RuleInsight:
    match = _OPERAND_RE.search(context.message)
    if match:
        left_type = match.group("left")
        right_type = match.group("right")
        operator = match.group("op")
        binop = _binop_at_line(context)
        explanation = (
            f"Python cannot apply '{operator}' to {left_type} and {right_type}. "
            "The value types do not fit this operation."
        )
        fix = None
        if binop is not None and operator.strip() == "+":
            left = binop.left_source
            right = binop.right_source
            if left_type == "str" and right_type != "str":
                after_expression = f"{left} + str({right})"
            elif right_type == "str" and left_type != "str":
                after_expression = f"str({left}) + {right}"
            else:
                after_expression = f"str({left}) + str({right})"
            fixed_line = context.line_text.replace(
                f"{left} + {right}", after_expression, 1
            )
            if fixed_line != context.line_text:
                fix = _fix(
                    context.line_text,
                    fixed_line,
                    "Convert the non-text operand to text before joining the values.",
                )
        evidence = None
        if binop is not None:
            evidence = (
                f"The failing expression is `{binop.left_source} {binop.operator} "
                f"{binop.right_source}`. Its operands are {left_type} and {right_type}."
            )
        elif left_type and right_type:
            evidence = f"The traceback reports {left_type} and {right_type} for this operation."
        return RuleInsight(
            explanation=explanation,
            evidence=evidence,
            fix=fix,
            fix_hint=(
                "Make both operands the same kind of value, or convert explicitly with "
                "str(), int() or float() when that conversion is meaningful."
            ),
        )

    concat = _CONCAT_RE.search(context.message)
    if concat:
        right_type = concat.group("right")
        binop = _binop_at_line(context)
        explanation = (
            f"Python can join text to text, but not text to {right_type}. "
            f"The value on the right is a {right_type}, so '+' is ambiguous here."
        )
        fix = None
        evidence = None
        if binop is not None:
            evidence = (
                f"The failing expression is `{binop.left_source} + {binop.right_source}`."
            )
            fixed_line = context.line_text.replace(
                f"{binop.left_source} + {binop.right_source}",
                f"{binop.left_source} + str({binop.right_source})",
                1,
            )
            if fixed_line != context.line_text:
                fix = _fix(
                    context.line_text,
                    fixed_line,
                    f"Convert the {right_type} to text before joining it.",
                )
        return RuleInsight(
            explanation=explanation,
            evidence=evidence,
            fix=fix,
            fix_hint=(
                f"Convert the {right_type} with str() before joining, or use an f-string "
                "so Python formats the value as text."
            ),
        )

    no_len = _NO_LEN_RE.search(context.message)
    if no_len:
        value_type = no_len.group(1)
        call = _outer_call_at_line(context, "len")
        fix = None
        if call is not None and call.args:
            argument = _source(context, call.args[0])
            if argument:
                fixed = context.line_text.replace(
                    f"len({argument})", f"len(str({argument}))", 1
                )
                if fixed != context.line_text:
                    fix = _fix(
                        context.line_text,
                        fixed,
                        "Convert the value to text first, or use the collection that length "
                        "should be measured from.",
                    )
        return RuleInsight(
            explanation=(
                f"len() asks for the number of items in a collection, but this value is "
                f"{value_type}. Python cannot measure its length."
            ),
            evidence=f"The traceback identifies the argument type as {value_type}.",
            fix=fix,
            fix_hint=(
                "Call len() on a string, list, tuple, dictionary or set. If you need the "
                "text length of a number, convert it with str() first."
            ),
        )

    not_callable = _NOT_CALLABLE_RE.search(context.message)
    if not_callable:
        value_type = not_callable.group(1)
        call = _call_at_line(context)
        fix = None
        if call is not None and isinstance(call.func, ast.Name):
            fixed = context.line_text.replace(f"{call.func.id}(", call.func.id, 1)
            if fixed != context.line_text:
                fix = _fix(
                    context.line_text,
                    fixed,
                    f"'{call.func.id}' is a {value_type} value here, not a function, so remove "
                    "the call parentheses.",
                )
        return RuleInsight(
            explanation=(
                f"The code tries to call a {value_type} value as if it were a function. "
                "Only functions, methods and classes can be called."
            ),
            fix=fix,
            fix_hint="Remove the parentheses or assign a function to that name.",
        )

    return RuleInsight(
        explanation=(
            "The operation received a value of an unexpected type. Python refuses to guess "
            "how the two types should interact."
        ),
        fix_hint=(
            "Inspect the values on the failing line, then convert or validate them before "
            "the operation."
        ),
    )


def _index_error(context: _Context) -> RuleInsight:
    subscript = _subscript_at_line(context)
    index = subscript.index_value if subscript else None
    index_text = subscript.index_source if subscript else None
    sequence = subscript.container_source if subscript else None
    length = _sequence_length(context, subscript) if subscript else None

    explanation = "Python tried to read a position that is outside the sequence."
    evidence_parts = []
    if sequence and index_text:
        evidence_parts.append(f"The lookup is `{sequence}[{index_text}]`.")
    if length is not None:
        evidence_parts.append(f"`{sequence}` has {length} item(s), so valid positions are 0 to {length - 1}.")
        if index is not None and index >= length:
            evidence_parts.append(f"Requested position {index} is one or more steps beyond the end.")
        if index is not None and index < -length:
            evidence_parts.append(f"Negative position {index} is before the start of the sequence.")
    else:
        evidence_parts.append(
            "The sequence length is created at runtime, so the exact valid range is not known "
            "without executing the program."
        )

    fix = None
    if (
        subscript is not None
        and sequence
        and index is not None
        and context.line_text
        and length is not None
    ):
        guard = f"len({sequence}) > {index}" if index >= 0 else f"len({sequence}) >= {abs(index)}"
        original = _indent_like(context.line_text, context.failing_line_text or "")
        after = (
            f"if {guard}:\n"
            f"    {original}\n"
            f"else:\n"
            f"    print(\"Index {index} is out of range for a sequence of length {length}\")"
        )
        fix = _fix(
            context.line_text,
            after,
            "Check the length before indexing so the out-of-range case has a deliberate result.",
        )

    return RuleInsight(
        explanation=explanation,
        evidence=" ".join(evidence_parts),
        fix=fix,
        fix_hint=(
            "Check the sequence length first. Valid positive positions run from 0 to "
            "length - 1, and negative positions count backward from -1."
        ),
    )


def _key_error(context: _Context) -> RuleInsight:
    key = _first_quoted(context.message)
    subscript = _subscript_at_line(context)
    container = subscript.container_source if subscript else None
    keys = _known_dict_keys(context, container) if container else []

    explanation = "Python looked up a dictionary key that is not present."
    if key:
        explanation = f"The dictionary has no key named '{key}'."
    evidence_parts = []
    if key and keys:
        formatted = ", ".join(repr(item) for item in keys[:8])
        if len(keys) > 8:
            formatted += ", …"
        evidence_parts.append(f"Available keys in `{container}`: {formatted}.")
        close = difflib.get_close_matches(str(key), [str(item) for item in keys], n=1, cutoff=0.6)
        if close and close[0] != key:
            evidence_parts.append(f"Closest key: {close[0]!r}.")
    elif container:
        evidence_parts.append(
            f"The exact keys inside `{container}` are created at runtime, so they are not guessed."
        )
    if not evidence_parts:
        evidence_parts.append(
            "A safe check is `if key in data` before reading the value."
        )

    fix = None
    if key and container and subscript is not None and context.line_text:
        safe_line = _replace_subscript_with_get(
            context, subscript, container, str(key)
        )
        if safe_line and safe_line != context.line_text:
            fix = _fix(
                context.line_text,
                safe_line,
                f"Use dict.get() so a missing '{key}' returns None instead of raising KeyError.",
            )
        elif keys:
            close = difflib.get_close_matches(str(key), [str(item) for item in keys], n=1, cutoff=0.6)
            if close:
                fixed_key = str(close[0])
                after = context.line_text.replace(repr(key), repr(fixed_key)).replace(
                    f'"{key}"', f'"{fixed_key}"'
                )
                if after != context.line_text:
                    fix = _fix(
                        context.line_text,
                        after,
                        f"Replace '{key}' with the available key '{fixed_key}'.",
                    )

    return RuleInsight(
        explanation=explanation,
        evidence=" ".join(evidence_parts),
        fix=fix,
        fix_hint=(
            "Compare the key you requested with the keys that actually exist. Use "
            "dict.get() when the key may legitimately be absent."
        ),
    )


def _value_error(context: _Context) -> RuleInsight:
    call = _conversion_call_at_line(context)
    explanation = (
        "The value had the right overall type, but its contents were not acceptable "
        "for this operation."
    )
    evidence = None
    fix = None
    if call is not None and call.args:
        function_name = _call_name(call)
        argument = _source(context, call.args[0])
        if function_name and argument and isinstance(call.args[0], ast.Constant):
            value = call.args[0].value
            if isinstance(value, str):
                explanation = (
                    f"{function_name}() received the text {value!r}, which is not a valid "
                    f"{function_name} value."
                )
                evidence = (
                    f"The argument is a string literal. {function_name}() accepts text that "
                    "can be parsed completely as a number."
                )
                stripped = value.strip()
                if function_name == "int" and re.fullmatch(r"[+-]?\d+\.\d+", stripped):
                    fixed = context.line_text.replace(
                        f"int({argument})", f"int(float({argument}))", 1
                    )
                    fix = _fix(
                        context.line_text,
                        fixed,
                        "Convert to float first when the text represents a decimal number.",
                    )
                elif function_name == "float" and re.fullmatch(r"[+-]?(\d+(\.\d*)?|\.\d+)", stripped):
                    fixed = context.line_text.replace(
                        f"float({argument})", f"float({stripped})", 1
                    )
                    fix = _fix(
                        context.line_text,
                        fixed,
                        "Use a numeric argument; the current text is not a number.",
                    )
                else:
                    original = _indent_like(context.line_text, context.failing_line_text or "")
                    after = (
                        "try:\n"
                        f"    {original}\n"
                        "except ValueError:\n"
                        f"    print(\"Expected a valid {function_name} value, got {value!r}\")"
                    )
                    fix = _fix(
                        context.line_text,
                        after,
                        "Handle the invalid value explicitly instead of letting the program stop.",
                    )
    if evidence is None:
        evidence = (
            "The type is accepted, but the value is outside what this operation allows. "
            "Inspect the value before parsing or converting it."
        )
    return RuleInsight(
        explanation=explanation,
        evidence=evidence,
        fix=fix,
        fix_hint=(
            "Validate the value first. Catch ValueError only where an invalid value is a "
            "normal possibility, and decide what the program should do next."
        ),
    )


def _attribute_error(context: _Context) -> RuleInsight:
    match = _ATTRIBUTE_RE.search(context.message)
    object_type = match.group(1) if match else None
    attribute = match.group(2) if match else _attribute_from_generic(context.message)
    attribute_node = _attribute_at_line(context, attribute) if attribute else None
    attribute_call = _attribute_call_at_line(context, attribute) if attribute else None
    object_node = (
        attribute_call.func.value
        if attribute_call is not None
        else attribute_node.value
        if attribute_node is not None
        else None
    )
    object_source = _source(context, object_node) if object_node is not None else None

    explanation = (
        "Python tried to use an attribute or method that this object does not have."
    )
    if object_type and attribute:
        explanation = f"A {object_type} value does not have an attribute named '{attribute}'."

    evidence_parts = []
    if object_source and object_type:
        evidence_parts.append(f"`{object_source}` is a {object_type} at this point.")
    if object_type == "NoneType":
        evidence_parts.append(
            "A None value usually means a function returned nothing or an optional value "
            "was never set."
        )
    elif object_type == "str":
        evidence_parts.append(
            "Strings are immutable. Methods such as append() and add() do not exist; "
            "build a new string instead."
        )
    elif object_type == "list" and attribute in ("add", "push"):
        evidence_parts.append("Lists grow with append() or extend(), not add() or push().")
    elif object_type == "dict" and attribute in ("append", "push"):
        evidence_parts.append(
            "Dictionaries store values by key: use data[key] = value or update()."
        )

    fix = None
    if object_source and attribute and object_type and context.line_text:
        args = list(attribute_call.args) if attribute_call is not None else []
        if object_type == "str" and attribute in _STR_METHODS and args:
            arg = _source(context, args[0])
            if arg:
                after = f"{object_source} = {object_source} + {arg}"
                if context.line_text.strip().startswith("return "):
                    after = f"return {object_source} + {arg}"
                fix = _fix(
                    context.line_text,
                    after,
                    "Strings are immutable, so create a new string instead of calling append().",
                )
        elif object_type == "list" and attribute in ("add", "push") and args:
            arg = _source(context, args[0])
            if arg:
                after = context.line_text.replace(f".{attribute}(", ".append(", 1)
                fix = _fix(
                    context.line_text,
                    after,
                    "Use append() to add one item to a list.",
                )
        elif object_type == "dict" and attribute in ("append", "push") and len(args) == 2:
            key = _source(context, args[0])
            value = _source(context, args[1])
            if key and value:
                after = f"{object_source}[{key}] = {value}"
                fix = _fix(
                    context.line_text,
                    after,
                    "Dictionaries are updated by assigning a value to a key.",
                )
        elif object_type == "NoneType" and context.failing_line:
            after = (
                f"# Give '{object_source}' a real value before using it.\n"
                f"{object_source} = ...\n"
                f"{context.line_text}"
            )
            fix = _fix(
                context.line_text,
                after,
                "None has no attributes. Assign the expected object before this line.",
            )

    return RuleInsight(
        explanation=explanation,
        evidence=" ".join(evidence_parts) if evidence_parts else None,
        fix=fix,
        fix_hint=(
            "Check the object's real type and the spelling of the attribute. Print type(obj) "
            "when the value comes from input, JSON or another function."
        ),
    )


def _zero_division_error(context: _Context) -> RuleInsight:
    binop = _binop_at_line(context)
    denominator = binop.right_source if binop else None
    operator = binop.operator if binop else "/"
    explanation = (
        f"The {operator} operation tried to divide by zero. Python cannot calculate a "
        "result for that expression."
    )
    evidence = None
    if denominator:
        evidence = f"The divisor on the failing line is `{denominator}`."
        fact = _fact_for_expression(context, denominator)
        if fact and fact.value.known:
            evidence += f" The source shows its value as `{fact.value.display}`."

    fix = None
    if denominator and context.line_text:
        original = _indent_like(context.line_text, context.failing_line_text or "")
        literal_zero = denominator.strip() in ("0", "0.0")
        if literal_zero:
            after = (
                "# A literal zero can never be a valid divisor.\n"
                f"# Replace the 0 with the real non-zero value.\n"
                f"{context.line_text}"
            )
            why = "A literal zero divisor is always invalid; choose the value the program should really use."
        else:
            after = (
                f"if {denominator} != 0:\n"
                f"    {original}\n"
                "else:\n"
                "    print(\"Cannot divide by zero\")"
            )
            why = "Check the divisor before dividing and decide what should happen when it is zero."
        fix = _fix(context.line_text, after, why)

    return RuleInsight(
        explanation=explanation,
        evidence=evidence,
        fix=fix,
        fix_hint=(
            "Guard the division or make an empty group impossible before calculating an "
            "average. Decide what a sensible result is when the divisor is zero."
        ),
    )


def _indentation_error(context: _Context) -> RuleInsight:
    line = context.failing_line
    text_lines = context.code_lines
    if line is None or not 1 <= line <= len(text_lines):
        return RuleInsight(
            explanation=(
                "Python uses indentation to group statements into blocks. The indentation "
                "in this file is inconsistent."
            ),
            fix_hint="Use four spaces per level and never mix tabs with spaces.",
        )

    current = text_lines[line - 1]
    stripped = current.strip()
    previous = _previous_code_line(text_lines, line)
    expected = None
    reason = ""
    message = context.message.lower()

    if "expected an indented block" in message:
        base = _leading_spaces(previous) if previous is not None else 0
        expected = " " * (base + 4) + stripped
        reason = "Indent the body of the block by four spaces."
    elif "unexpected indent" in message:
        base = _previous_statement_indent(text_lines, line)
        expected = " " * base + stripped
        reason = "Remove the extra indentation so this line lines up with its block."
    elif "unindent does not match" in message:
        base = _previous_statement_indent(text_lines, line)
        expected = " " * base + stripped
        reason = "Align this line with an existing indentation level."
    elif "inconsistent use of tabs" in message or "\t" in current:
        base = _previous_statement_indent(text_lines, line)
        expected = " " * base + stripped
        reason = "Replace tabs with spaces so every line uses the same indentation."

    if expected is not None and expected != current:
        fix = _fix(current, expected, reason)
    else:
        fix = None

    return RuleInsight(
        explanation=(
            "Python uses indentation to decide which lines belong to the same block, and "
            "this file's spacing does not form a valid block structure."
        ),
        evidence=(
            f"Line {line} is indented by {_leading_spaces(current)} spaces"
            + (
                f"; the line above is indented by {_leading_spaces(previous)} spaces."
                if previous is not None
                else "."
            )
        ),
        fix=fix,
        fix_hint=(
            "Use four spaces for each level, align statements that belong together, and "
            "never mix tabs with spaces."
        ),
    )


def _syntax_error(context: _Context) -> RuleInsight:
    line = context.failing_line
    if line is None or not 1 <= line <= len(context.code_lines):
        return RuleInsight(
            explanation=(
                "Python found code that breaks its grammar, so the file did not run at all."
            ),
            fix_hint="Check the reported line and the line before it for missing punctuation.",
        )

    current = context.code_lines[line - 1]
    stripped = current.strip()
    message = context.message.lower()
    previous = _previous_code_line(context.code_lines, line)
    fix = None
    evidence = f"Python rejected line {line}: `{stripped}`."

    if "expected ':'" in message or "expected ':'" in context.message:
        block_start = re.compile(
            r"^(if|elif|else|for|while|def|class|try|except|finally|with|match|case)\b"
        )
        if previous is not None and block_start.match(previous.strip()):
            target = previous
        elif block_start.match(stripped):
            target = current
        else:
            target = current
        if not target.rstrip().endswith(":"):
            corrected = target.rstrip() + ":"
            fix = _fix(target, corrected, "Add the colon that opens this block.")
    elif "was never closed" in message or "unexpected eof" in message:
        closers = {"(": ")", "[": "]", "{": "}"}
        for opener, closer in closers.items():
            if current.count(opener) > current.count(closer):
                fix = _fix(current, current.rstrip() + closer, f"Close the unclosed {opener}.")
                break
    elif "unterminated string" in message or "eol while scanning string" in message:
        quote = "'" if current.count("'") % 2 == 1 else '"'
        fix = _fix(current, current.rstrip() + quote, "Close the string literal.")
    elif re.search(r"\bif\b.*[^=!<>]=[^=].*:", current) and "invalid syntax" in message:
        corrected = re.sub(r"(?<![=!<>])=(?!=)", "==", current, count=1)
        fix = _fix(current, corrected, "Use == for comparison; a single = assigns a value.")
    elif "invalid syntax" in message and previous is not None and not previous.rstrip().endswith(":"):
        if re.match(r"^(if|elif|else|for|while|def|class|try|except|finally|with)\b", previous.strip()):
            corrected = previous.rstrip() + ":"
            fix = _fix(previous, corrected, "The block statement above needs a colon.")
    elif "invalid decimal literal" in message:
        fix = None

    return RuleInsight(
        explanation=(
            "Python found code that breaks its grammar, so the file did not run. "
            "The reported location is often one character after the real mistake."
        ),
        evidence=evidence,
        fix=fix,
        fix_hint=(
            "Look at the reported line and the line before it. Check brackets, quotes, "
            "colons and commas."
        ),
    )


def _module_not_found_error(context: _Context) -> RuleInsight:
    module = _first_quoted(context.message) or _module_from_import(context)
    if not module:
        return RuleInsight(
            explanation="Python could not find a module that the code tried to import.",
            fix_hint=(
                "Check the spelling, then install the package in the same environment used "
                "to run the program."
            ),
        )

    top_level = module.split(".", 1)[0]
    package = _PACKAGE_NAMES.get(top_level)
    explanation = f"Python could not find a module named '{module}'."
    if package:
        explanation += (
            f" The import name '{top_level}' is provided by the package '{package}'."
        )
    else:
        explanation += (
            " It may be misspelled, missing from this environment, or a local file that is "
            "not next to the script."
        )

    evidence_parts = [f"The failing import asks for `{module}`."]
    import_line = _import_source(context, top_level)
    if import_line:
        evidence_parts.append(f"The import line is `{import_line.strip()}`.")
    if top_level in _PACKAGE_NAMES:
        evidence_parts.append(
            f"Install command: pip install {_PACKAGE_NAMES[top_level]}"
        )
    else:
        evidence_parts.append(_STDLIB_HINT)

    fix = None
    if import_line and context.line_text:
        if package:
            after = (
                f"# Install the distribution, then run the program again:\n"
                f"# pip install {package}\n"
                f"{context.line_text}"
            )
            why = f"The import name is correct, but the package must first be installed as '{package}'."
        else:
            after = (
                f"# Check that the module exists and is installed in this environment.\n"
                f"# For a third-party package: pip install {top_level}\n"
                f"{context.line_text}"
            )
            why = "Install the missing package or correct the module name in the same environment."
        fix = _fix(context.line_text, after, why)

    return RuleInsight(
        explanation=explanation,
        evidence=" ".join(evidence_parts),
        fix=fix,
        fix_hint=(
            "Install the package in the same Python environment used to run the program, "
            "then check that the import name matches the package documentation."
        ),
    )


def _fix(before: str, after: str, why: str) -> dict[str, Any]:
    return {
        "before": before,
        "after": after,
        "why": why,
        "verified": False,
        "disclaimer": _DISCLAIMER,
    }


def _first_quoted(text: str) -> str | None:
    match = _QUOTED_RE.search(text or "")
    return match.group(1) if match else None


def _attribute_from_generic(message: str) -> str | None:
    match = re.search(r"has no attribute ['\"]([^'\"]+)['\"]", message or "")
    return match.group(1) if match else _first_quoted(message)


def _module_from_import(context: _Context) -> str | None:
    if not context.tree or context.failing_line is None:
        return None
    for node in ast.walk(context.tree):
        if isinstance(node, (ast.Import, ast.ImportFrom)) and node.lineno <= context.failing_line:
            if isinstance(node, ast.Import) and node.names:
                return node.names[0].name
            if isinstance(node, ast.ImportFrom) and node.module:
                return node.module
    return None


def _import_source(context: _Context, top_level: str) -> str | None:
    if not context.tree:
        return None
    for node in ast.walk(context.tree):
        if isinstance(node, ast.Import):
            for alias in node.names:
                if alias.name.split(".", 1)[0] == top_level:
                    return _source(context, node)
        if isinstance(node, ast.ImportFrom) and (node.module or "").split(".", 1)[0] == top_level:
            return _source(context, node)
    return None


def _source(context: _Context, node: ast.AST) -> str | None:
    try:
        segment = ast.get_source_segment(context.code, node)
    except Exception:  # pragma: no cover - defensive
        segment = None
    if segment:
        return " ".join(segment.split())
    try:
        return ast.unparse(node)
    except Exception:  # pragma: no cover - defensive
        return None


def _source_line(context: _Context, line: int) -> str:
    if 1 <= line <= len(context.code_lines):
        return context.code_lines[line - 1].strip()
    return ""


def _node_lines(context: _Context, node: ast.AST) -> str:
    start = getattr(node, "lineno", None)
    end = getattr(node, "end_lineno", start)
    if start is None or end is None:
        return ""
    return "\n".join(context.code_lines[start - 1 : end])


def _indent_like(text: str, reference: str) -> str:
    if not text:
        return text
    indent = reference[: len(reference) - len(reference.lstrip())]
    return indent + text.strip()


def _leading_spaces(text: str | None) -> int:
    if not text:
        return 0
    return len(text) - len(text.lstrip(" "))


def _previous_code_line(lines: list[str], line: int) -> str | None:
    for index in range(line - 2, -1, -1):
        if lines[index].strip():
            return lines[index]
    return None


def _previous_statement_indent(lines: list[str], line: int) -> int:
    previous = _previous_code_line(lines, line)
    if previous is None:
        return 0
    indent = _leading_spaces(previous)
    if previous.rstrip().endswith(":"):
        indent += 4
    return indent


def _replace_identifier(line: str, old: str, new: str) -> str:
    return re.sub(rf"\b{re.escape(old)}\b", new, line, count=1)


def _nodes_on_line(context: _Context, types: tuple[type, ...]) -> list[ast.AST]:
    if not context.tree or context.failing_line is None:
        return []
    result = []
    for node in ast.walk(context.tree):
        if not isinstance(node, types):
            continue
        start = getattr(node, "lineno", None)
        end = getattr(node, "end_lineno", start)
        if start is None or end is None:
            continue
        if start <= context.failing_line <= end:
            result.append(node)
    return result


def _subscript_at_line(context: _Context) -> _Subscript | None:
    nodes = _nodes_on_line(context, (ast.Subscript,))
    if not nodes:
        return None
    node = max(nodes, key=lambda item: getattr(item, "col_offset", 0))
    index_source = _source(context, node.slice)
    index_value: int | str | None = None
    if isinstance(node.slice, ast.Constant):
        if isinstance(node.slice.value, (int, str)):
            index_value = node.slice.value
    elif (
        isinstance(node.slice, ast.UnaryOp)
        and isinstance(node.slice.op, (ast.USub, ast.UAdd))
        and isinstance(node.slice.operand, ast.Constant)
        and isinstance(node.slice.operand.value, int)
    ):
        value = node.slice.operand.value
        index_value = -value if isinstance(node.slice.op, ast.USub) else value
    container_source = _source(context, node.value)
    if not container_source:
        return None
    return _Subscript(node, node.value, container_source, index_source, index_value)


def _binop_at_line(context: _Context) -> _BinOp | None:
    nodes = _nodes_on_line(context, (ast.BinOp,))
    if not nodes:
        return None
    node = max(nodes, key=lambda item: getattr(item, "col_offset", 0))
    left = _source(context, node.left)
    right = _source(context, node.right)
    if not left or not right:
        return None
    operator = {
        ast.Add: "+",
        ast.Sub: "-",
        ast.Mult: "*",
        ast.Div: "/",
        ast.FloorDiv: "//",
        ast.Mod: "%",
        ast.Pow: "**",
    }.get(type(node.op), "operation")
    return _BinOp(node, left, right, operator)


def _call_at_line(context: _Context) -> ast.Call | None:
    nodes = _nodes_on_line(context, (ast.Call,))
    return max(nodes, key=lambda item: getattr(item, "col_offset", 0)) if nodes else None


def _outer_call_at_line(context: _Context, name: str) -> ast.Call | None:
    for node in _nodes_on_line(context, (ast.Call,)):
        if isinstance(node.func, ast.Name) and node.func.id == name:
            return node
    return None


def _conversion_call_at_line(context: _Context) -> ast.Call | None:
    for node in _nodes_on_line(context, (ast.Call,)):
        if isinstance(node.func, ast.Name) and node.func.id in ("int", "float", "complex"):
            return node
    return None


def _call_name(call: ast.Call) -> str | None:
    if isinstance(call.func, ast.Name):
        return call.func.id
    if isinstance(call.func, ast.Attribute):
        return call.func.attr
    return None


def _attribute_at_line(context: _Context, attribute: str | None) -> ast.Attribute | None:
    candidates = [
        node
        for node in _nodes_on_line(context, (ast.Attribute,))
        if attribute is None or node.attr == attribute
    ]
    return max(candidates, key=lambda item: getattr(item, "col_offset", 0)) if candidates else None


def _attribute_call_at_line(context: _Context, attribute: str | None) -> ast.Call | None:
    candidates = [
        node
        for node in _nodes_on_line(context, (ast.Call,))
        if isinstance(node.func, ast.Attribute)
        and (attribute is None or node.func.attr == attribute)
    ]
    return max(candidates, key=lambda item: getattr(item, "col_offset", 0)) if candidates else None


def _known_dict_keys(context: _Context, container: str | None) -> list[str]:
    fact = _fact_by_name(context, container)
    if fact is None or not fact.value.known:
        return []
    parsed = _parse_static_expression(fact.value.display)
    if isinstance(parsed, ast.Dict):
        keys = []
        for key in parsed.keys:
            if isinstance(key, ast.Constant) and isinstance(key.value, (str, int)):
                keys.append(key.value)
        return keys
    return []


def _sequence_length(context: _Context, subscript: _Subscript | None) -> int | None:
    if subscript is None:
        return None
    node = subscript.container
    if isinstance(node, (ast.List, ast.Tuple, ast.Set)):
        return len(node.elts)
    fact = _fact_by_name(context, subscript.container_source)
    if fact is None or not fact.value.known:
        return None
    parsed = _parse_static_expression(fact.value.display)
    if isinstance(parsed, (ast.List, ast.Tuple, ast.Set)):
        return len(parsed.elts)
    if isinstance(parsed, ast.Constant) and isinstance(parsed.value, str):
        return len(parsed.value)
    return None


def _fact_by_name(context: _Context, name: str | None) -> VariableFact | None:
    if not name:
        return None
    simple = name.strip()
    for fact in context.variables:
        if fact.name == simple:
            return fact
    return None


def _fact_for_expression(context: _Context, expression: str) -> VariableFact | None:
    return _fact_by_name(context, expression.strip())


def _parse_static_expression(text: str) -> ast.AST | None:
    try:
        return ast.parse(text, mode="eval").body
    except (SyntaxError, ValueError):
        return None


def _replace_subscript_with_get(
    context: _Context, subscript: _Subscript, container: str, key: str
) -> str | None:
    original = _source(context, subscript.node)
    if not original:
        return None
    replacement = f"{container}.get({subscript.index_source or repr(key)})"
    if original not in context.line_text:
        return None
    return context.line_text.replace(original, replacement, 1)


def _first_assignment_after(context: _Context, name: str) -> ast.Assign | ast.AnnAssign | None:
    if not context.tree or context.failing_line is None:
        return None
    candidates = []
    for node in ast.walk(context.tree):
        if not isinstance(node, (ast.Assign, ast.AnnAssign)):
            continue
        if node.lineno <= context.failing_line:
            continue
        targets = node.targets if isinstance(node, ast.Assign) else [node.target]
        if any(isinstance(target, ast.Name) and target.id == name for target in targets):
            candidates.append(node)
    return min(candidates, key=lambda item: item.lineno) if candidates else None


def _assignments_inside_function(context: _Context, name: str) -> list[ast.AST]:
    if not context.tree or context.failing_line is None:
        return []
    function = _enclosing_function(context.tree, context.failing_line)
    if function is None:
        return []
    assignments = []
    for node in ast.walk(function):
        if isinstance(node, (ast.Assign, ast.AnnAssign)):
            targets = node.targets if isinstance(node, ast.Assign) else [node.target]
            if any(isinstance(target, ast.Name) and target.id == name for target in targets):
                assignments.append(node)
    assignments.sort(key=lambda item: item.lineno)
    return assignments


def _enclosing_function(tree: ast.Module, line: int) -> ast.AST | None:
    candidates = [
        node
        for node in ast.walk(tree)
        if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef))
        and node.lineno <= line <= (node.end_lineno or node.lineno)
    ]
    return max(candidates, key=lambda node: node.lineno) if candidates else None
