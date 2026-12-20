"""Traceback text parser.

The parser never imports or executes the code named in a traceback. It only
reads the text printed by CPython and converts it into frames plus an exception
summary.
"""

from __future__ import annotations

import re

from .models import Frame, ParsedTraceback, is_library_file

_FILE_RE = re.compile(
    r'^\s*File "(?P<file>.+)", line (?P<line>\d+)(?:, in (?P<function>.+))?\s*$'
)
_EXCEPTION_LINE_RE = re.compile(
    r"^(?P<name>[A-Za-z_]\w*(?:\.[A-Za-z_]\w*)*)(?::\s?(?P<message>.*))?$"
)
_ANSI_RE = re.compile(r"\x1b\[[0-9;]*m")
_CARET_RE = re.compile(r"^[\s~^]+$")

_TRACEBACK_HEADER = "Traceback (most recent call last)"
_SYNTAX_ERROR_NAMES = {"SyntaxError", "IndentationError", "TabError"}
_EXCEPTION_SUFFIXES = ("Error", "Exception", "Interrupt", "Exit", "Warning", "Iteration", "Group")
_EXTRA_EXCEPTION_NAMES = {
    "StopIteration",
    "StopAsyncIteration",
    "KeyboardInterrupt",
    "SystemExit",
    "GeneratorExit",
}


def parse_traceback(text: str, code_lines: tuple[str, ...] | list[str] = ()) -> ParsedTraceback:
    """Parse traceback text, favouring the last traceback in a chained error."""
    cleaned = _ANSI_RE.sub("", text or "")
    lines = cleaned.replace("\r\n", "\n").replace("\r", "\n").split("\n")
    if not cleaned.strip():
        return ParsedTraceback(None, "", (), None, False, ())

    start = _last_traceback_header_index(lines)
    exception_index, exception_name, message = _find_exception(lines, start)

    frames = _extract_frames(lines, start, exception_index if exception_index is not None else len(lines))
    failing_index = _choose_failing_frame(frames, code_lines)

    warnings: list[str] = []
    if exception_name is None:
        warnings.append("No exception line was found in the traceback.")
    if not frames:
        warnings.append("No stack frames were found in the traceback.")

    if frames and code_lines and failing_index is not None:
        failing_frame = frames[failing_index]
        if failing_frame.line is not None:
            if not 1 <= failing_frame.line <= len(code_lines):
                warnings.append(
                    f"The traceback points to line {failing_frame.line}, but the pasted code "
                    f"has only {len(code_lines)} lines."
                )
            else:
                source_line = code_lines[failing_frame.line - 1].strip()
                traceback_line = (failing_frame.code_line or "").strip()
                if traceback_line and source_line != traceback_line:
                    warnings.append(
                        "The code line in the traceback does not match the pasted code. "
                        "The traceback may come from a different version of the file."
                    )

    user_indices = [index for index, frame in enumerate(frames) if not frame.is_library]
    if failing_index is not None and user_indices and frames[-1].is_library:
        warnings.append(
            "The error was ultimately raised inside library code. The highlighted frame "
            "is the last frame in your own code."
        )

    is_syntax_error = (exception_name or "") in _SYNTAX_ERROR_NAMES
    return ParsedTraceback(
        exception_name=exception_name,
        message=message,
        frames=tuple(frames),
        failing_frame_index=failing_index,
        is_syntax_error=is_syntax_error,
        warnings=tuple(dict.fromkeys(warnings)),
    )


def _last_traceback_header_index(lines: list[str]) -> int:
    start = 0
    for index, line in enumerate(lines):
        if line.strip().startswith(_TRACEBACK_HEADER):
            start = index
    return start


def _find_exception(lines: list[str], start: int) -> tuple[int | None, str | None, str]:
    for index in range(len(lines) - 1, start - 1, -1):
        stripped = lines[index].strip()
        if not stripped:
            continue
        match = _EXCEPTION_LINE_RE.match(stripped)
        if not match:
            continue
        name = match.group("name")
        if not _looks_like_exception(name):
            continue
        message = (match.group("message") or "").strip()
        return index, name, message
    return None, None, ""


def _looks_like_exception(name: str) -> bool:
    last_component = name.rsplit(".", 1)[-1]
    return (
        last_component.endswith(_EXCEPTION_SUFFIXES)
        or last_component in _EXTRA_EXCEPTION_NAMES
    )


def _extract_frames(lines: list[str], start: int, end: int) -> list[Frame]:
    frames: list[Frame] = []
    for index in range(start, end):
        match = _FILE_RE.match(lines[index])
        if not match:
            continue
        line_number = int(match.group("line"))
        function = (match.group("function") or "<module>").strip()
        file_name = match.group("file")
        code_line = _extract_code_line(lines, index, end)
        frames.append(
            Frame(
                file=file_name,
                line=line_number,
                function=function,
                code_line=code_line,
            )
        )
    return frames


def _extract_code_line(lines: list[str], frame_index: int, end: int) -> str | None:
    """Return the source line printed under a File line, if present."""
    for index in range(frame_index + 1, min(end, frame_index + 4)):
        raw = lines[index]
        stripped = raw.strip()
        if not stripped:
            continue
        if _CARET_RE.match(raw):
            continue
        if _FILE_RE.match(raw):
            break
        exception_match = _EXCEPTION_LINE_RE.match(stripped)
        if exception_match and _looks_like_exception(exception_match.group("name")):
            break
        if raw[:1].isspace():
            return stripped
        break
    return None


def _choose_failing_frame(
    frames: list[Frame],
    code_lines: tuple[str, ...] | list[str],
) -> int | None:
    if not frames:
        return None

    user_indices = [index for index, frame in enumerate(frames) if not frame.is_library]
    candidates = user_indices or list(range(len(frames)))

    if code_lines:
        matching = []
        for index in candidates:
            frame = frames[index]
            if frame.line is None or not 1 <= frame.line <= len(code_lines):
                continue
            source_line = code_lines[frame.line - 1].strip()
            if frame.code_line and source_line == frame.code_line.strip():
                matching.append(index)
        if matching:
            return matching[-1]

    return candidates[-1]
