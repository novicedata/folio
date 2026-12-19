---
id: folio-touch-grey-area-and-landscape-settle
status: open
created: 2026-12-19
branch: liquid-floating-rail
---
# Remove the grey touch area; fix the landscape settle hitch

Two device reports from 연우, 2026-12-19, each with video. Separate
commits per part.

Current version is `27.b.8.12.57`. Bump once to `27.b.8.12.58` and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 58 -->`
markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Set this file's status to done in the same
push.

## Part 1 — Grey rounded area appears where the finger touches

In the 3-second video (unfolded landscape Home), touching the empty area
below the icon grid draws a large translucent grey rounded rectangle
around the touch point. It reads as a ripple/indication on some container
that covers the empty Home ground — the same family as the dock cell
greying whole before .12.54, but on the page background.

Remove it: touching empty Home ground shows no grey area, in every posture.
Find which clickable/indication draws it, in code, and state it with file
and line in the commit message. Check the other surfaces for the same
leftover (widget page ground, Library ground, folder panel ground) and
remove it there too if present.

**Do not touch the icon tap dim from .12.55/.12.56** (`iconTouch` /
`iconDim`, icon and badge dimming to about .72–.75 on touch-down). 연우
explicitly said that stays exactly as it is. The grey area and the icon
dim are different things; only the area goes.

## Part 2 — Frame hitch just before a landscape page settles

Previously reported and parked; 연우 asked for it now. In unfolded
landscape, swiping between Home pages, the motion hitches/stutters in the
last frames just before the page lands (안착) — visible in the second
video as a catch right before settle completes.

Find the mechanism before changing anything, and state it with file and
line in the commit message. Candidates to verify or rule out: settle
spring parameters handing off to a snap at the end; a state change at
settle completion forcing recomposition of the incoming page (widget
inflation, icon loading, backdrop re-capture) on the landing frame; page
content attaching/detaching at the settle boundary; the band/stretch layer
resetting. If the code alone cannot prove it, add cheap frame timing
around settle completion in the same push and say what log would confirm
the suspect — do not present a guess as the cause.

Goal: landscape page swipes settle smoothly to the last frame, no visible
catch before landing. Portrait/cover paging feel stays as it is.

## Constraints

- `LauncherScreen.kt`: avoid touching it. If a fix truly needs it, keep the
  change to the smallest possible gate and say so in the commit message —
  that file has a history of ART VerifyError crashes from capture changes
  that CI cannot catch, so it gets a separate APK check before install.
- Do not break the .12.55 scroll-tap behaviour, the tap dim, the .12.56
  home-return selection handoff, the diagonal-swipe arbitration,
  long-press, drag, or edit-mode entry.
- State the battery/heat/frame cost in the commit message if Part 2 adds
  recurring work.
- Verification scope: run only the tests related to what you changed, plus
  confirm the APK builds, the version bump and the commit split. Do not run
  the full unit suite or full lint — CI runs those.
- Follow `tasks/CODING-RULES.md`.
