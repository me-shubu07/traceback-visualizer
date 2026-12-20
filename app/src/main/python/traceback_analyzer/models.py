"""Internal data structures shared by the parser and AST analyzer.

These are plain Python dataclasses; the Kotlin side receives JSON dictionaries
built in ``analyzer.py``. Keeping them frozen makes the analysis pipeline easy
to test and reason about.
"""

from __future__ import annotations

from dataclasses import dataclass

# Paths which usually belong to Python itself or to installed packages. When a
# traceback contains both user and library frames, the user frame is the one
# beginners need to see.
_LIBRARY_MARKERS = (
    "site-packages",
    "dist-packages",
    "/lib/python",
    "<frozen",
    "<string>",
    "<stdin>",
)


def is_library_file(path: str) -> bool:
    normalized = path.replace("\\", "/").lower()
    if normalized.startswith("<"):
        return True
    return any(marker in normalized for marker in _LIBRARY_MARKERS)


@dataclass(frozen=True)
class Frame:
    """One stack frame parsed from a traceback."""

    file: str
    line: int | None
    function: str = "<module>"
    code_line: str | None = None

    @property
    def is_library(self) -> bool:
        return is_library_file(self.file)


@dataclass(frozen=True)
class StaticValue:
    """A value that may or may not be determined without running the code."""

    display: str
    type_name: str = "unknown"
    known: bool = False
    note: str | None = None


@dataclass(frozen=True)
class VariableFact:
    """A name that is visible in a particular scope."""

    name: str
    scope: str  # "global", "local", or "parameter"
    line: int
    value: StaticValue


@dataclass(frozen=True)
class SyntaxIssue:
    """The compile-time problem reported by ``ast.parse``."""

    name: str
    message: str
    line: int | None
    column: int | None
    text: str | None


@dataclass(frozen=True)
class ParsedTraceback:
    """Structured form of a pasted traceback."""

    exception_name: str | None
    message: str
    frames: tuple[Frame, ...]
    failing_frame_index: int | None
    is_syntax_error: bool
    warnings: tuple[str, ...] = ()

    @property
    def failing_frame(self) -> Frame | None:
        if self.failing_frame_index is None:
            return None
        if 0 <= self.failing_frame_index < len(self.frames):
            return self.frames[self.failing_frame_index]
        return None
