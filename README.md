# TraceBack Visualizer

**Turn scary Python tracebacks into a visual, step-by-step debugging story.**

An Android app for first-year engineering students and Python beginners. Paste your code and the red error message; the app finds the failing line, explains the error in plain English, shows the variables it can determine without running your code, and walks you through the call stack one step at a time.

![Kotlin](https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-SDK%2036-3DDC84?style=flat-square&logo=android&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.09-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Python](https://img.shields.io/badge/Python-3.10%20embedded-3776AB?style=flat-square&logo=python&logoColor=white)
![Tests](https://img.shields.io/badge/tests-72%20passing-2EA44F?style=flat-square)
![Status](https://img.shields.io/badge/status-v0.1.0-2563EB?style=flat-square)

> **Project status:** all six build phases are complete. The static-analysis core, the ten-error rule engine, the full Compose UI (onboarding, home, input, story player, history and settings), the optional AI assistant, accessibility work and the debug/release builds are in place and tested on an emulator.

---

## The problem

A Python beginner sees something like this:

```text
Traceback (most recent call last):
  File "main.py", line 3, in <module>
    print(student["score"])
KeyError: 'score'
```

The important information is buried in technical vocabulary. Which line? What is a `KeyError`? What was inside `student` at that moment? Most tutorials explain errors in general; this app explains *this* error, in *this* code, one step at a time.

## What the app does

- **On-device static analysis.** Python 3.10 is embedded with Chaquopy. The traceback and source are parsed with `ast.parse` and plain text. Submitted code is **never executed**.
- **Ten error families**, each with a dedicated rule: `NameError`, `TypeError`, `IndexError`, `KeyError`, `ValueError`, `AttributeError`, `ZeroDivisionError`, `IndentationError`, `SyntaxError`, `ModuleNotFoundError`. Anything else is reported explicitly as `UNKNOWN_ERROR` rather than guessed.
- **A six-step story**: the failing line, what the error means, evidence in the code, variables at that point, the call stack, and a conservative before/after fix. Every fix is labelled as unverified.
- **Honest unknowns.** Values that only exist at runtime are marked `<unknown>` / `<runtime value>` with `isKnown: false`; the analyzer never invents a value.
- **Ten worked examples** bundled in the app, one per error family.
- **History** of past analyses stored locally in Room, with re-open and deletion.
- **Settings** for theme (System / Dark / Light), save-history and the optional AI assistant.
- **Optional AI assistance.** Off by default. If the user enables it and enters their own API key and endpoint, the app can ask an LLM for extra explanation. AI output is validated, capped at `MEDIUM` confidence, always labelled `AI-assisted`, and never marks a fix as verified.
- **Light and dark themes** with a purpose-built semantic palette.

## Measured results

The 50-case evaluation fixture lives at `app/src/test/python/fixtures/evaluation_cases.json` and is run by `test_evaluation.py`:

```text
50-case evaluation: classification 50/50, failing line 50/50,
                    safe fix coverage 45/50, expected-fix cases 41/41
Python: 43 tests passed
JVM:    29 tests passed, run for both debug and release variants
        (58 executions, 0 failures, 0 skipped)
Build:  assembleDebug and assembleRelease both successful
```

The debug APK is ~49 MB and the unsigned release APK is ~42 MB (Chaquopy embeds a full CPython runtime per ABI, which dominates the size).

## Screens

Verified on the `Medium_Phone_API_37.0` emulator (1080×2400) in both light and dark modes:

- **Onboarding** — a three-page introduction to tracebacks and the privacy model.
- **Home** — hero call-to-action, example cards for all ten errors, recent analyses.
- **Input** — example selector, code editor with live character count, traceback editor, and a privacy reminder.
- **Story player** — six steps with a progress bar, syntax-highlighted code and a highlighted failing line, variable evidence, call stack and fix panel.
- **History** — saved analyses, per-item delete, and a confirmed "clear all".
- **Settings** — theme, history toggle, AI configuration with validation, and an about/evaluation footer.

<!-- Add real emulator screenshots before publishing:
| Home | Story player | History |
| --- | --- | --- |
| ![Home](docs/screenshots/home.png) | ![Story](docs/screenshots/story.png) | ![History](docs/screenshots/history.png) |
-->

## Architecture

```mermaid
flowchart TD
    UI["Compose UI (Material 3)"] --> VM["ViewModel + StateFlow"]
    VM --> Engine["AnalysisEngine interface"]
    Engine --> Bridge["ChaquopyAnalysisEngine (Dispatchers.IO)"]
    Bridge --> Py["Embedded CPython 3.10"]
    Py --> Parser["traceback_parser.py"]
    Py --> AST["ast_analyzer.py (ast.parse only)"]
    Py --> Rules["rules.py (ten families + fixes)"]
    Parser --> Orchestrator["analyzer.py"]
    AST --> Orchestrator
    Rules --> Orchestrator
    Orchestrator --> JSON["Typed JSON contract"]
    JSON --> Validator["AnalysisValidator"]
    Validator --> VM
    VM --> Room["Room history"]
    VM -. optional, user-enabled .-> LLM["Retrofit + OkHttp LLM"]
```

Key decisions, in plain language:

- **Python does the analysis.** Python already has a built-in AST parser, so a small Python module is the most accurate and honest way to inspect Python code.
- **Chaquopy embeds Python inside the APK.** No server is needed and code never leaves the device unless the optional AI assistant is explicitly enabled.
- **Kotlin owns the app and the types.** The Python side returns JSON; Kotlin validates it before any screen sees it.
- **Static means static.** The analyzer reads source text and tracebacks. It does not run user code, so values that require execution are marked `UNKNOWN` instead of being guessed.

## Technology stack

Kotlin · Jetpack Compose · Material 3 · Navigation Compose · MVVM · StateFlow · Hilt (KSP) · Room · DataStore · Chaquopy · Python 3.10 AST · Retrofit · OkHttp · kotlinx.serialization · Coroutines · androidx.core:splashscreen.

Pinned versions: AGP 8.13.0, Kotlin 2.2.20, KSP 2.2.20-2.0.4, Compose BOM 2025.09.00, Hilt 2.57.2, Room 2.8.5, DataStore 1.3.0, Navigation 2.9.8, Retrofit 3.0.0, OkHttp 4.12.0, Chaquopy 17.2.0, core-splashscreen 1.2.0.

## Project structure

```text
app/src/main/java/com/tracebackvisualizer/
├── MainActivity.kt              # splash, theme mode, nav host
├── TraceBackApplication.kt      # Hilt + PyApplication
├── data
│   ├── analyzer                 # Chaquopy bridge + shared JSON config
│   ├── database                 # Room entity, DAO, database
│   ├── preferences              # DataStore settings + ThemeMode
│   ├── remote                   # LLM API, prompt builder, sanitizer, enhancer
│   ├── repository               # HistoryRepository
│   └── session                  # in-memory AnalysisSession
├── di                           # Hilt modules
├── domain
│   ├── analyzer                 # engine interface, validator, limits
│   └── model                    # AnalysisResult, enums, ErrorType
└── presentation
    ├── components               # shared Compose UI, code view, bottom bar
    ├── navigation               # routes, nav host, root view model
    ├── onboarding
    ├── home
    ├── input                    # input screen, examples, view model
    ├── story                    # story player + AI enhance
    ├── history
    ├── settings
    └── theme                    # Material theme + light/dark AppPalette

app/src/main/python/traceback_analyzer/
├── __init__.py
├── models.py                    # frozen dataclasses
├── traceback_parser.py          # text → frames + exception
├── ast_analyzer.py              # ast.parse → variables/literals/scope
├── rules.py                     # ten-error rule engine + conservative fixes
├── analyzer.py                  # orchestrator + JSON entry point
└── cli.py                       # host/test/eval runner
```

## Requirements

- Android Studio (tested with Android Studio AI-262, Android SDK 36)
- JDK 17
- Android SDK Platform 36 and Build Tools 36.1.0
- Python **3.10.x** on the build machine (Chaquopy requires the same major.minor version as the embedded runtime)
- Internet access for the first Gradle build

The Gradle wrapper (8.13) downloads itself; a separate Gradle installation is not required.

## Build and run

```powershell
# Windows
.\gradlew.bat assembleDebug
.\gradlew.bat test
.\gradlew.bat assembleRelease
.\gradlew.bat installDebug
```

```bash
# macOS / Linux
./gradlew assembleDebug
./gradlew test
./gradlew assembleRelease
```

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK (unsigned): `app/build/outputs/apk/release/app-release-unsigned.apk`

If Python is installed under a non-standard command:

```powershell
.\gradlew.bat test -PpythonExecutable=C:/path/to/python.exe
```

## Tests

- Python analyzer: `app/src/test/python/` — run automatically by `test`, or via `.\gradlew.bat :app:pythonTest`.
- Kotlin models, validation, input limits, examples, LLM sanitizer, routes and settings defaults: `app/src/test/java/`.
- `PythonBridgeContractTest` runs the actual Python CLI and decodes its JSON with the production Kotlin models.
- The 50-case evaluation harness prints the classification, failing-line, safe-fix and expected-fix metrics above.
- Unit tests do not require an emulator; Chaquopy is exercised on-device.

## Manual verification (emulator)

1. Install the debug APK and launch. Complete the three onboarding pages.
2. On Home, tap an example card (e.g. `NameError`); the input screen loads the code and traceback.
3. Tap **Build my debugging story**; step through all six steps and confirm the failing line is highlighted and the fix is labelled unverified.
4. Tap **Done**, open **History**, and confirm the analysis was saved. Re-open it from history, then use the trash icon / **Clear all** to delete.
5. Open **Settings**, switch between System / Dark / Light, toggle save-history, enable the AI assistant, enter an invalid base URL and confirm the validation message, then save valid settings.

## Security and privacy

- User code is **never executed**. There is no `eval`, `exec`, `compile` or subprocess call in the analysis path.
- All analysis happens on-device. No network request is made unless the user enables the optional AI assistant.
- Inputs are length-capped before they cross the Kotlin/Python bridge (100,000 code chars, 50,000 traceback chars; oversized tracebacks keep their tail).
- Results are structurally validated; unknown values are explicit.
- API keys are never hardcoded or logged. They are stored in DataStore and sent only to the provider the user configures. AI results are always marked `AI-assisted`, capped below `HIGH`, and never mark a fix as verified.

There is an automated test proving that submitted file-writing code is not executed: `test_analyzer.py::test_analyzer_never_executes_submitted_code`.

## Limitations

- Variable state covers literals, parameters and local/early-global names. Values computed at runtime are intentionally marked `UNKNOWN`; closure analysis and interprocedural value tracking are out of scope.
- Only the pasted code is analysed. If the traceback comes from a different file version, line numbers may not match (the app warns about this).
- Fixes are conservative suggestions, not guaranteed corrections.
- The release APK is unsigned; add a signing config before publishing.
- The LLM path is optional and untested against every provider; it assumes an OpenAI-compatible chat-completions endpoint.

## Roadmap

| Phase | Scope | Status |
| --- | --- | --- |
| 1 | Chaquopy, AST analyzer, traceback parser, typed models | ✅ Complete |
| 2 | Ten-error rule engine, 10 examples, 50-case evaluation | ✅ Complete |
| 3 | Material 3 theme, navigation, onboarding, input screen | ✅ Complete |
| 4 | Story player, highlighting, variables, call-stack UI | ✅ Complete |
| 5 | Optional LLM assistant, Room history, settings | ✅ Complete |
| 6 | Accessibility, splash, screenshots, README, release APK | ✅ Complete |

**Next steps:** signed release build, Play Store internal testing track, more error families, and support for pasting a full project file.

## Disclaimer

TraceBack Visualizer is an educational debugging aid. It does not guarantee that a diagnosis or suggested fix is complete or correct. Always read the code, keep backups, and test fixes yourself.

## Author

**Shubham R. Jadhav**
B.Tech Artificial Intelligence & Machine Learning · Maharashtra, India

- GitHub: [@me-shubu07](https://github.com/me-shubu07)
- Project: [TraceBack Visualizer](https://github.com/me-shubu07/traceback-visualizer)

## License

License to be added before the public GitHub release.
