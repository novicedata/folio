# tasks/ — Muse ↔ GPT/Claude handoff

Muse (Selena) writes the spec. GPT (Codex) or Claude (Claude Code) writes the
code. This folder is the shared surface. The human only pastes one line.

Obsidian: open this repo checkout as a vault to read/edit task files — the
vault and the repo are the same folder.

## Flow
1. 연우 tells Muse what to change (in any chat).
2. Muse measures, mocks up, and writes `tasks/folio-<slug>.md` with
   `status: todo`, then pushes it to `liquid-floating-rail`.
3. 연우 pastes one line to the coding agent (below).
4. The coding agent implements it exactly, runs tests, commits to
   `liquid-floating-rail`, and marks the task `status: done`.
5. Muse verifies the change (separate verification pass) and reports to 연우.

## One-liners (paste as-is)
- **Codex (GPT):** `Read tasks/folio-<slug>.md in novicedata/folio (branch liquid-floating-rail) and implement it exactly. Follow tasks/CODING-RULES.md. Commit and push to the same branch.`
- **Claude Code:** `In your checkout of novicedata/folio on branch liquid-floating-rail, read tasks/folio-<slug>.md and implement it exactly. Follow tasks/CODING-RULES.md. Commit and push.`

## Lifecycle
- `status: todo` — spec written, not started.
- `status: doing` — coding agent picked it up.
- `status: done` — implemented, tested, pushed.
- `status: blocked` — stopped; reason in the file. Never guess past a block.

## Naming
`tasks/folio-<short-slug>.md`, e.g. `tasks/folio-cover-stutter.md`.
Files starting with `_` are not tasks (template, notes).

## Task template
```markdown
---
id: folio-<slug>
status: todo
created: 2026-12-14
branch: liquid-floating-rail
---
# <title>

## Goal
<one or two sentences: what changes and why>

## Requirements
- <exact, checkable requirement>
- ...

## Files to touch
- <path> — <what changes there>

## Do NOT touch
- <path> — <why>

## Constraints
- <repo rule that binds this task, e.g. LauncherScreen no-touch>

## Acceptance criteria
- [ ] <checkable outcome>
- [ ] <tests / lint pass>

## Notes for the coding agent
<anything ambiguous, or "ask Muse via 연우 if unclear">
```
