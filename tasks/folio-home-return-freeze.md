---
id: folio-home-return-freeze
status: done
created: 2026-12-19
branch: liquid-floating-rail
---
# Whole Home screen frozen for seconds after returning from an app

Device report from 연우, 2026-12-19, with video, on 27.b.8.12.56: after
swiping Home from an app, the whole screen does not respond for a few
seconds — taps do not select and page scrolling does not move either. This
is not the first-tap-eaten issue .12.56 addressed; the entire surface is
unresponsive, which points at the main thread being busy (or input being
held) during the return to Home.

Current version is `27.b.8.12.56`. Bump once to `27.b.8.12.57` and add a
CHANGELOG Unreleased line in the existing format (`<!-- beta 57 -->`
marker).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Set this file's status to done in the same
push.

## Find the mechanism first — do not guess

Audit everything that runs synchronously on the return path, in code, and
state what you found with file and line in the commit message:

- `MainActivity.onRestart` / `onStart` / `onResume` /
  `onWindowFocusChanged` / `onNewIntent`, and everything they call on the
  main thread: widget host listening and refresh, appearance refresh,
  diagnostics checkpoint, software-update check, `model.syncFocus()`,
  receiver registration, dev-build check.
- Composition work triggered by returning: state flows that re-emit on
  resume and force a full Home recomposition, icon bitmap loading or cache
  invalidation while stopped, badge recounts, app-list refresh, wallpaper
  or glass backdrop re-capture.
- Anything that waits: locks, synchronous IPC (widget host, notification
  listener, package manager queries), disk I/O, or a `runBlocking`/join on
  the main thread.

If the code audit alone cannot prove which item eats the seconds, add
timing instrumentation around the return path (elapsed-time log lines per
step, cheap when idle) in the same push, and say in the commit message
which step you suspect and what log would confirm it. Do not present a
guess as the cause.

## Goal

Home answers the finger immediately after returning from an app: page
swipes move and taps select with no multi-second freeze. Whatever work the
return path needs either moves off the main thread, is deferred until
after the first frames, or is skipped when nothing changed — behaviour
(widgets current, badges current, appearance current) stays the same, just
not blocking input.

## Constraints

- `LauncherScreen.kt`: avoid touching it. If the fix truly needs it, keep
  the change to the smallest possible gate and say so in the commit
  message — that file has a history of ART VerifyError crashes from capture
  changes that CI cannot catch, so it gets a separate APK check before
  install.
- Do not break the .12.55 scroll-tap behaviour, the .12.56 home-return
  selection handoff, the diagonal-swipe arbitration, long-press, drag, or
  edit-mode entry.
- State the battery/heat/frame cost of the change in the commit message if
  it adds recurring work; removing or deferring work should say what no
  longer runs.
- Verification scope: run only the tests related to what you changed, plus
  confirm the APK builds and the version bump. Do not run the full unit
  suite or full lint — CI runs those.
- Follow `tasks/CODING-RULES.md`.
