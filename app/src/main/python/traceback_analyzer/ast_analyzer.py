"""AST-based static inspection.

Security boundary: this module calls ``ast.parse`` only. It never compiles or
executes the submitted source, and it never imports modules named by the user.
Variable values are extracted only when they are literals visible in the source.
"""

from __future__ import annotations

import ast

from .models import StaticValue, SyntaxIssue, VariableFact

MAX_DISPLAY_CHARS = 90
MAX_CONTAINER_ITEMS = 8
MAX_LITERAL_DEPTH = 3
MAX_VISIBLE_VARIABLES = 20

_CONSTRUCTOR_TYPES = {
    "int": "int",
    "float": "float",
    "str": "str",
    "bool": "bool",
    "bytes": "bytes",
    "list": "list",
    "dict": "dict",
    "set": "set",
    "tuple": "tuple",
    "len": "int",
    "sum": "int",
    "min": "unknown",
    "max": "unknown",
    "input": "str",
    "open": "file",
}


def parse_source(code: str) -> tuple[ast.Module | None, SyntaxIssue | None]:
    """Parse source without running it, returning a friendly syntax problem."""
    if not code.strip():
        return None, None
    try:
        return ast.parse(code), None
    except SyntaxError as error:
        text = error.text.strip() if error.text else None
        return None, SyntaxIssue(
            name=type(error).__name__,
            message=error.msg,
            line=error.lineno,
            column=error.offset,
            text=text,
        )
    except (ValueError, RecursionError) as error:
        return None, SyntaxIssue(
            name="SyntaxError",
            message=str(error)[:200],
            line=1,
            column=None,
            text=None,
        )


def enclosing_function(tree: ast.Module, line: int) -> ast.FunctionDef | ast.AsyncFunctionDef | None:
    """Return the innermost function whose body contains ``line``."""
    candidates = [
        node
        for node in ast.walk(tree)
        if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef))
        and node.lineno <= line <= (node.end_lineno or node.lineno)
    ]
    if not candidates:
        return None
    return max(candidates, key=lambda node: node.lineno)


def visible_variables(tree: ast.Module, failing_line: int | None) -> list[VariableFact]:
    """Collect names that are statically visible immediately before a line.

    Inside a function, only module names defined before the ``def`` keyword are
    included: later module assignments may not have run yet, so claiming them
    would be a guess. Local variables and parameters always win over globals.
    """
    if failing_line is None or failing_line < 1:
        return []

    module_facts = _collect_scope(tree.body, failing_line, "global")
    function = enclosing_function(tree, failing_line)

    candidates: list[VariableFact]
    if function is None:
        candidates = module_facts
    else:
        module_visible = [fact for fact in module_facts if fact.line < function.lineno]
        local_facts = parameter_facts(function) + _collect_scope(
            function.body, failing_line, "local"
        )
        candidates = module_visible + local_facts

    merged: dict[str, VariableFact] = {}
    for fact in sorted(candidates, key=lambda item: item.line):
        merged[fact.name] = fact

    ordered = list(merged.values())
    ordered.sort(key=lambda fact: (0 if fact.scope != "global" else 1, fact.line, fact.name))
    return ordered[:MAX_VISIBLE_VARIABLES]


def parameter_facts(function: ast.FunctionDef | ast.AsyncFunctionDef) -> list[VariableFact]:
    """Function parameters have runtime values, so they are always unknown."""
    arguments = function.args
    names = list(arguments.posonlyargs) + list(arguments.args)
    names += list(arguments.kwonlyargs)
    if arguments.vararg:
        names.append(arguments.vararg)
    if arguments.kwarg:
        names.append(arguments.kwarg)

    return [
        VariableFact(
            name=argument.arg,
            scope="parameter",
            line=function.lineno,
            value=StaticValue(
                display="<runtime value>",
                type_name="unknown",
                known=False,
                note="function parameter",
            ),
        )
        for argument in names
    ]


def static_value(node: ast.AST) -> StaticValue | None:
    """Return a safe display for literal values, or None if not static."""
    if not _is_static_literal(node):
        return None
    try:
        text = ast.unparse(node)
    except Exception:  # pragma: no cover - ast.unparse is very reliable
        return None
    truncated = _truncate(text)
    note = "display truncated for readability" if len(text) > MAX_DISPLAY_CHARS else None
    return StaticValue(
        display=truncated,
        type_name=_literal_type_name(node),
        known=True,
        note=note,
    )


def guess_type_name(node: ast.AST | None) -> str:
    """Best-effort type hint used only for labels, never for values."""
    if node is None:
        return "unknown"
    if isinstance(node, ast.Constant):
        return _constant_type_name(node.value)
    if isinstance(node, (ast.List, ast.ListComp)):
        return "list"
    if isinstance(node, (ast.Tuple, ast.Dict, ast.DictComp)):
        return "dict" if isinstance(node, (ast.Dict, ast.DictComp)) else "tuple"
    if isinstance(node, (ast.Set, ast.SetComp)):
        return "set"
    if isinstance(node, ast.JoinedStr):
        return "str"
    if isinstance(node, (ast.Compare, ast.BoolOp)):
        return "bool"
    if isinstance(node, ast.BinOp):
        if isinstance(node.op, ast.Div):
            return "float"
        return "unknown"
    if isinstance(node, ast.Lambda):
        return "function"
    if isinstance(node, ast.Call):
        if isinstance(node.func, ast.Name):
            return _CONSTRUCTOR_TYPES.get(node.func.id, "unknown")
        if isinstance(node.func, ast.Attribute):
            return node.func.attr
    return "unknown"


def _collect_scope(
    statements: list[ast.stmt],
    before_line: int,
    scope: str,
) -> list[VariableFact]:
    collector = _ScopeCollector(before_line=before_line, scope=scope)
    for statement in statements:
        collector.visit(statement)
    return collector.facts


class _ScopeCollector(ast.NodeVisitor):
    """Walks statements in one scope without entering nested scopes."""

    def __init__(self, before_line: int, scope: str) -> None:
        self.before_line = before_line
        self.scope = scope
        self.facts: list[VariableFact] = []

    def _record(
        self,
        name: str,
        node: ast.AST,
        value: StaticValue,
        scope: str | None = None,
        end_line: int | None = None,
    ) -> None:
        if not name:
            return
        end = end_line if end_line is not None else (getattr(node, "end_lineno", None) or node.lineno)
        if end >= self.before_line:
            return
        self.facts.append(
            VariableFact(
                name=name,
                scope=scope or self.scope,
                line=node.lineno,
                value=value,
            )
        )

    def visit_Assign(self, node: ast.Assign) -> None:
        value = _describe_assignment(node.value)
        for target in node.targets:
            self._add_target(target, node, value)

    def visit_AnnAssign(self, node: ast.AnnAssign) -> None:
        if node.value is not None:
            value = _describe_assignment(node.value)
        else:
            value = StaticValue(
                display="<declared, not assigned>",
                type_name=guess_type_name(node.annotation) or "unknown",
                known=False,
                note="annotation only",
            )
        self._add_target(node.target, node, value)

    def visit_AugAssign(self, node: ast.AugAssign) -> None:
        value = StaticValue(
            display="<unknown>",
            type_name=guess_type_name(node.value),
            known=False,
            note="updated with an operator at runtime",
        )
        self._add_target(node.target, node, value)

    def visit_NamedExpr(self, node: ast.NamedExpr) -> None:
        if isinstance(node.target, ast.Name):
            self._record(node.target.id, node, _describe_assignment(node.value))

    def visit_For(self, node: ast.For) -> None:
        self._add_target(
            node.target,
            node,
            StaticValue(
                display="<runtime value>",
                type_name="unknown",
                known=False,
                note="loop variable",
            ),
        )
        self.generic_visit(node)

    def visit_AsyncFor(self, node: ast.AsyncFor) -> None:
        self.visit_For(node)  # type: ignore[arg-type]

    def visit_With(self, node: ast.With) -> None:
        for item in node.items:
            if item.optional_vars is not None:
                self._add_target(
                    item.optional_vars,
                    node,
                    StaticValue(
                        display="<runtime value>",
                        type_name="unknown",
                        known=False,
                        note="context manager value",
                    ),
                )
        self.generic_visit(node)

    def visit_AsyncWith(self, node: ast.AsyncWith) -> None:
        self.visit_With(node)  # type: ignore[arg-type]

    def visit_ExceptHandler(self, node: ast.ExceptHandler) -> None:
        if node.name:
            self._record(
                node.name,
                node,
                StaticValue(
                    display="<runtime value>",
                    type_name="exception",
                    known=False,
                    note="exception object",
                ),
            )
        self.generic_visit(node)

    def visit_Import(self, node: ast.Import) -> None:
        for alias in node.names:
            bound_name = alias.asname or alias.name.split(".")[0]
            self._record(
                bound_name,
                node,
                StaticValue(
                    display=f"<imported module {alias.name}>",
                    type_name="module",
                    known=False,
                    note="available only if the import succeeds",
                ),
            )

    def visit_ImportFrom(self, node: ast.ImportFrom) -> None:
        for alias in node.names:
            if alias.name == "*":
                continue
            bound_name = alias.asname or alias.name
            self._record(
                bound_name,
                node,
                StaticValue(
                    display=f"<imported name {alias.name}>",
                    type_name="imported name",
                    known=False,
                    note="available only if the import succeeds",
                ),
            )

    def visit_FunctionDef(self, node: ast.FunctionDef) -> None:
        self._record(
            node.name,
            node,
            StaticValue(
                display=f"<function {node.name}>",
                type_name="function",
                known=True,
                note="defined in this scope",
            ),
            end_line=node.lineno,
        )
        # Do not descend: nested functions own their local namespace.

    def visit_AsyncFunctionDef(self, node: ast.AsyncFunctionDef) -> None:
        self.visit_FunctionDef(node)  # type: ignore[arg-type]

    def visit_ClassDef(self, node: ast.ClassDef) -> None:
        self._record(
            node.name,
            node,
            StaticValue(
                display=f"<class {node.name}>",
                type_name="class",
                known=True,
                note="defined in this scope",
            ),
            end_line=node.lineno,
        )
        # Class bodies have their own namespace, so skip their assignments.

    def visit_Delete(self, node: ast.Delete) -> None:
        for target in node.targets:
            if isinstance(target, ast.Name):
                self.facts = [fact for fact in self.facts if fact.name != target.id]

    def _add_target(
        self,
        target: ast.AST | None,
        node: ast.AST,
        value: StaticValue,
    ) -> None:
        if target is None:
            return
        if isinstance(target, ast.Name):
            self._record(target.id, node, value)
            return
        if isinstance(target, ast.Starred):
            self._add_target(target.value, node, value)
            return
        if isinstance(target, (ast.Tuple, ast.List)):
            unpacked = StaticValue(
                display="<unknown>",
                type_name="unknown",
                known=False,
                note="unpacked from a runtime value",
            )
            for element in target.elts:
                self._add_target(element, node, unpacked)
            # Attribute and subscript targets (obj.attr, items[0]) are not
            # standalone names, so they are intentionally ignored.


def _describe_assignment(value: ast.AST) -> StaticValue:
    literal = static_value(value)
    if literal is not None:
        return literal
    return StaticValue(
        display="<unknown>",
        type_name=guess_type_name(value),
        known=False,
        note="value depends on runtime data",
    )


def _is_static_literal(node: ast.AST, depth: int = 0) -> bool:
    if depth > MAX_LITERAL_DEPTH:
        return False
    if isinstance(node, ast.Constant):
        return not isinstance(node.value, complex)
    if isinstance(node, ast.UnaryOp):
        return (
            isinstance(node.op, (ast.USub, ast.UAdd))
            and isinstance(node.operand, ast.Constant)
            and isinstance(node.operand.value, (int, float))
            and not isinstance(node.operand.value, bool)
        )
    if isinstance(node, (ast.List, ast.Tuple, ast.Set)):
        return len(node.elts) <= MAX_CONTAINER_ITEMS and all(
            _is_static_literal(element, depth + 1) for element in node.elts
        )
    if isinstance(node, ast.Dict):
        if len(node.keys) > MAX_CONTAINER_ITEMS:
            return False
        for key, value in zip(node.keys, node.values):
            if key is None or not _is_static_literal(key, depth + 1):
                return False
            if not _is_static_literal(value, depth + 1):
                return False
        return True
    return False


def _literal_type_name(node: ast.AST) -> str:
    if isinstance(node, ast.Constant):
        return _constant_type_name(node.value)
    if isinstance(node, ast.UnaryOp):
        return _constant_type_name(node.operand.value)  # type: ignore[union-attr]
    if isinstance(node, ast.List):
        return "list"
    if isinstance(node, ast.Tuple):
        return "tuple"
    if isinstance(node, ast.Set):
        return "set"
    if isinstance(node, ast.Dict):
        return "dict"
    return "unknown"


def _constant_type_name(value: object) -> str:
    if value is None:
        return "None"
    if isinstance(value, bool):
        return "bool"
    if isinstance(value, int):
        return "int"
    if isinstance(value, float):
        return "float"
    if isinstance(value, str):
        return "str"
    if isinstance(value, bytes):
        return "bytes"
    return type(value).__name__


def _truncate(text: str, limit: int = MAX_DISPLAY_CHARS) -> str:
    if len(text) <= limit:
        return text
    return text[: limit - 1].rstrip() + "…"
