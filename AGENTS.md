# AGENTS.md — Engineering Guide

This file documents how TraceBack Visualizer is built, how to run it, and the
rules that every contributor (human or AI) must follow.

## 1. Project status

**All six phases are complete.** The app is feature-complete and release-ready
(unsigned) for the scope defined in the project brief.

Delivered across Phases 1–6:

- Gradle/Android project with Jetpack Compose, Material 3 and Chaquopy.
- Static-only Python analyzer: traceback parser, AST inspector, ten-error rule
  engine with conservative fixes, typed JSON.
- Kotlin domain models, result validator and Chaquopy bridge.
- Full UI: onboarding, home, input, six-step story player, history and settings,
  with light/dark themes and a bottom navigation bar.
- Room history, DataStore settings and an optional, user-keyed LLM assistant.
- Python and Kotlin unit tests, plus a real 50-case evaluation harness.
- Debug and release APKs built successfully.

Measured result on the current tree:

```
50-case evaluation: classification 50/50, failing line 50/50,
                    safe fix coverage 45/50, expected-fix cases 41/41
Python: 43 tests passed
JVM:    29 tests passed, run for both debug and release variants
        (58 executions, 0 failures, 0 skipped)
```

Future work is tracked in `README.md` (signing config, provider coverage,
broader variable tracking). Do not add a new feature phase unless the project
owner explicitly says "continue".

## 2. Toolchain

| Tool | Version | Notes |
| --- | --- | --- |
| JDK | 17 | Android Gradle Plugin 8.13 requires JDK 17 |
| Gradle | 8.13 (wrapper) | Do not bump without checking Chaquopy support |
| Android Gradle Plugin | 8.13.0 | compileSdk 36, targetSdk 36, minSdk 24 |
| Kotlin | 2.2.20 | Compose compiler plugin is versioned with Kotlin |
| Compose BOM | 2025.09.00 | Stable Material 3 |
| Chaquopy | 17.2.0 | Embeds CPython 3.10 |
| Host Python | 3.10.x | `buildPython` must match the app's Python major.minor |
| Android SDK | Platform 36, Build Tools 36.1.0 | Platform 35 also works |

Chaquopy constraint: if the app runtime is Python 3.10, the build machine must
have Python 3.10 on PATH (`py -3.10` or `python`). Override the interpreter with
`-PpythonExecutable=C:/path/to/python.exe` for Gradle and, if necessary, add
`buildPython(...)` in `app/build.gradle.kts`.

ABIs are limited to `arm64-v8a` (real phones) and `x86_64` (emulator) to keep
builds small. Add `armeabi-v7a` only if supporting 32-bit devices is required.

## 3. Commands

Windows (PowerShell):

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat test
.\gradlew.bat :app:pythonTest    # Python tests only
.\gradlew.bat installDebug
```

macOS/Linux:

```bash
./gradlew assembleDebug
./gradlew test
```

`test` depends on `pythonTest`, so one command checks both languages. The debug
APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## 4. Security invariants (never break these)

1. **Never execute submitted Python code.** No `exec`, `eval`, `compile`,
   `runpy`, `importlib.import_module`, or subprocess calls on user input.
2. Analysis uses `ast.parse` and plain text parsing only. `ast` is not executed.
3. Never `import` a module named by the user. Import facts are textual only.
4. Cap inputs before analysis (100,000 code chars, 50,000 traceback chars). Keep
   the *end* of an oversized traceback because the exception lives there.
5. Never hardcode, log, or print API keys. Settings will store the key in
   DataStore and the network layer must not log request headers.
6. LLM output is untrusted: validate the typed result before display, never mark
   an LLM fix as verified, and never assign HIGH confidence to an LLM result.
7. Always label results as `RULES` or `LLM` in the UI.

There is an automated test proving that a submitted file-writing statement is not
executed: `test_analyzer.py::test_analyzer_never_executes_submitted_code`.

## 5. Architecture

MVVM with a layered flow:

```
Compose UI
   ↓ StateFlow / user events
ViewModel
   ↓ interface
AnalysisEngine (domain)
   ↓ implementation
ChaquopyAnalysisEngine (data)
   ↓ JSON contract
Python traceback_analyzer (embedded CPython 3.10)
```

Package layout:

```
com.tracebackvisualizer
├── MainActivity.kt              # splash, theme mode, nav host
├── TraceBackApplication.kt      # Hilt + PyApplication, starts Python once
├── data
│   ├── analyzer                 # Chaquopy bridge + shared Json config
│   ├── database                 # Room entity, DAO, database
│   ├── preferences              # DataStore settings + ThemeMode
│   ├── remote                   # LLM API, prompt builder, sanitizer, enhancer
│   ├── repository               # HistoryRepository
│   └── session                  # in-memory AnalysisSession
├── di
│   ├── AppContainer.kt          # thin manual container kept for the bridge
│   └── AppModule.kt             # Hilt providers (engine, Room, OkHttp, DataStore)
├── domain
│   ├── analyzer
│   │   ├── AnalysisEngine.kt      # boundary interface
│   │   ├── AnalysisException.kt
│   │   ├── AnalysisValidator.kt
│   │   └── InputLimits.kt
│   └── model
│       ├── AnalysisResult.kt
│       ├── Enums.kt
│       └── ErrorType.kt
└── presentation
    ├── components               # shared Compose UI, code view, bottom bar
    ├── navigation               # routes, nav host, root view model
    ├── onboarding
    ├── home
    ├── input                    # input screen, examples, view model
    ├── story                    # story player + AI enhance
    ├── history
    ├── settings
    ├── smoke                    # retained Phase 1 diagnostic screen
    └── theme                    # Material theme + light/dark AppPalette
```

The bespoke surfaces read colours from `LocalAppPalette` (`theme/Palette.kt`),
which switches between `DarkPalette` and `LightPalette`; Material components use
the matching `darkColorScheme`/`lightColorScheme`.

Python layout:

```
app/src/main/python/traceback_analyzer/
├── __init__.py
├── models.py              # frozen dataclasses
├── traceback_parser.py    # text → frames + exception
├── ast_analyzer.py        # ast.parse → variables/literals/scope
├── rules.py               # ten-error rule engine + conservative fixes
├── analyzer.py            # orchestrator + JSON entry point
└── cli.py                 # host/test/eval runner
```

## 6. JSON contract

Kotlin and Python communicate through one JSON object per analysis. The source
of truth is `AnalysisResult.kt`; Python must use the exact same camelCase keys.

- `schemaVersion`: currently `1`.
- `errorType`: one of the ten `*_ERROR` enum names or `UNKNOWN_ERROR`.
- `source`: `RULES` or `LLM`.
- `confidence`: `HIGH`, `MEDIUM`, `LOW`. `LLM` may not use `HIGH`.
- `fix.verified` is always `false`; suggestions are not guaranteed.
- `latencyMs` is measured in Kotlin around the whole bridge call; Python's own
  timing is informational only.
- `steps[].focus` is one of `OVERVIEW`, `CODE`, `VARIABLES`, `CALL_STACK`, `FIX`.
- Unknown values use `<unknown>` / `<runtime value>` and `isKnown: false`.

`AnalysisValidator` rejects malformed results before they reach the UI. Add
validation tests whenever the model changes.

## 7. Testing

- Python: `app/src/test/python/`, stdlib `unittest`, no third-party packages.
  Includes the 50-case evaluation harness (`test_evaluation.py`).
- Kotlin JVM: `app/src/test/java/`, JUnit 4 + `kotlin.test`. Covers models,
  validation, input limits, error examples, the routes, settings defaults and
  the LLM result sanitizer.
- Fixture: `app/src/test/resources/fixtures/key_error_result.json` is produced
  by the real Python analyzer; the evaluation fixture is
  `app/src/test/python/fixtures/evaluation_cases.json`.
- `PythonBridgeContractTest` launches the Python CLI with the host interpreter
  and decodes stdout with the production models. It is skipped only when Python
  is unavailable.
- Unit tests must not require an emulator. Chaquopy itself is exercised on-device.

Current measured result:

```
50-case evaluation: classification 50/50, failing line 50/50,
                    safe fix coverage 45/50, expected-fix cases 41/41
Python: 43 tests passed
JVM:    29 tests passed, run for both debug and release variants
        (58 executions, 0 failures, 0 skipped)
```

## 8. Kotlin conventions

- Kotlin official style, 4-space indentation, trailing commas.
- Small single-purpose functions and composables.
- UI state is an immutable data class exposed as `StateFlow`; UI observes with
  `collectAsStateWithLifecycle()`.
- Business logic lives in `domain`/`data`, never inside composables.
- Use `@Serializable` models; configure JSON once in `AnalysisJson`.
- Catch expected failures as `AnalysisException` and show a friendly message.
- No wildcard imports in new files unless they are Compose layout imports where
  the file would otherwise be dominated by one-line imports.
- Minimum touch target 48dp, content descriptions on meaningful icons, no
  colour-only meaning (Phase 3+).

## 9. Python conventions

- Python 3.10 syntax, `from __future__ import annotations`.
- Type hints on public functions; `dataclass(frozen=True)` for value objects.
- Standard library only; no third-party packages without approval.
- Keep the analyzer pure and side-effect free; no file/network access.
- Prefer explicit unknown over a guessed value.
- Comments explain *why* (especially security and heuristic decisions).

## 10. Change workflow

All six phases are delivered. For any further change:

1. Keep the change scoped to the request.
2. Run `assembleDebug` and `test` (and `assembleRelease` if packaging changed).
3. Report files touched, build status, test results, known issues and manual
   verification steps.
4. Do not silently change unrelated files or upgrade dependencies.

If a build fails, report the exact error, file, likely cause and fix.
