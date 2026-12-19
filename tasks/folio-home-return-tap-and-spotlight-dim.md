---
id: folio-home-return-tap-and-spotlight-dim
status: done
created: 2026-12-19
branch: liquid-floating-rail
---
# First tap after returning Home selects; Spotlight icons dim on tap

Two device reports from 연우, 2026-12-19, right after 27.b.8.12.55 landed
(scroll-tap selection and the tap dim both confirmed working on Home, dock,
folder and Library). Separate commits per part.

Current version is `27.b.8.12.55`. Bump once to `27.b.8.12.56` and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 56 -->`
markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19: PR branch CI plus merge plus branch CI meant
two build waits). Set this file's status to done in the same push.

## Part 1 — Tap right after swiping Home from an app does not select

While using an app, 연우 swipes up to go Home (gesture navigation) and
immediately taps an icon; the first tap does not select/launch, a second
tap is needed. This is the same family as the .12.55 scroll-tap fix but a
different surface: the launcher window returning to the foreground.

Find the mechanism in code before changing anything, and state it with file
and line in the commit message. Candidates to verify or rule out: the touch
landing while the Home transition is still running and being consumed by
it; the first touch after `onResume`/window focus being eaten by a gesture
layer (for example the page-gesture catch in `PageGestures.kt`, or a
return-home animation/overlay intercepting input); icon touch recovery
(`iconTouch`/`onScrollTap` from .12.55) not covering this path because the
down was never delivered to the tile.

Goal: the first tap after returning Home launches the app under the finger,
the way Duo behaves. Do not break the .12.55 scroll-tap behaviour, the
diagonal-swipe arbitration, long-press, drag, or edit-mode entry.

## Part 2 — Spotlight result icons do not dim on tap

In search (Spotlight, pulled down from Home), tapping an app icon shows no
grey dim. Cause is visible in `Spotlight.kt`: result rows, top-hit and
suggestion icons render plain `AppIcon` with a bare `clickable` — the
`iconTouch`/`iconDim` treatment from .12.55 was never applied there.

Goal: Spotlight app icons dim on touch-down like Home icons (icon and badge
to about .72–.75 brightness, from touch-down through launch). Apply the
same mechanism, not a copy of it. Row-level tap targets keep working;
tapping anywhere on a result row still launches, and the dim should read on
the icon the way it does on Home. If a row press should also shade the row,
match Duo's list behaviour only if it is obvious; otherwise icon-only.

## Constraints

- `LauncherScreen.kt`: avoid touching it. If Part 1 truly needs it, keep the
  change to the smallest possible gate and say so in the commit message —
  that file has a history of ART VerifyError crashes from capture changes
  that CI cannot catch, so it gets a separate APK check before install.
- Verification scope: run only the tests related to what you changed, plus
  confirm the APK builds, the version bump and the commit split. Do not run
  the full unit suite or full lint — CI runs those.
- Follow `tasks/CODING-RULES.md`.
