# CODING-RULES.md — Folio (novicedata/folio, branch liquid-floating-rail)

Coding-agent rules for this repo. Read this file before writing any code.
Task specs live in `tasks/`; the task file is the single source of truth for
that task. If the spec is ambiguous or contradicts the code, stop and say so
in the task file / commit message instead of guessing.

(Note: this file is named CODING-RULES.md, not AGENTS.md, because the
upstream repo's .gitignore excludes AGENTS.md. The one-liner that starts a
task names this file explicitly.)

## Project
- Folio launcher fork. Branch: `liquid-floating-rail`.
- Version scheme: `27.b.8.11.<patch>` (patch 0–99). Every code change bumps
  the patch version in `app/build.gradle.kts` and adds a CHANGELOG entry in
  the existing format.
- Kotlin + Jetpack Compose. CI runs unit tests, lint and debug build.

## Hard rules
- **LauncherScreen.kt: do not touch.** It holds a giant lambda (~120 captures);
  changing its captures can produce an ART VerifyError at runtime that JVM unit
  tests cannot catch. If a task needs it, stop and report instead.
- **Never guess an API signature.** Open the actual receiver type and its call
  sites first.
- **Measurements are per-posture** (cover / portrait / landscape separately),
  absolute distances from the screen centre. Never average across postures,
  never use % of screen height.
- **The user's measured numbers are authoritative.** Check units only.
- **Ask before changing scope.** Implement exactly what the task file says —
  no extra refactors, no drive-by cleanups.

## Working
- Implement the task file, run the relevant unit tests and lint, and report
  exact failure lines if anything fails. Do not diagnose by guessing.
- Commit to `liquid-floating-rail` with message `<version>: <what changed>`.
- In the same push, set the task file's frontmatter `status: done`
  (or `status: blocked` with the reason if you stopped).
- A separate verification pass reviews the change before it is called done;
  your job is implementation + tests, not the final verdict.
