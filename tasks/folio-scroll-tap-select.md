---
id: folio-scroll-tap-select
status: done
created: 2026-12-19
branch: liquid-floating-rail
---
# One tap after scrolling selects the app, and a tapped icon dims

Reported by 연우 on device, 2026-12-19: scrolling and then selecting an app
does not work in one go. He confirmed every variant applies:

- App Library: scroll the list, tap an app — the first tap does not launch.
- Home: swipe to another page, tap an app right after — the tap does not launch.
- Both while the scroll is still moving and after it has stopped, a second
  tap is needed.

Second issue, same day: a tapped app icon and its badge do not grey/dim the
way Duo's do. Duo dims both to about .72 of their brightness the moment the
finger lands (measured frame by frame from 연우's Duo video, 19 Dec 2026).
27.b.8.12.54 already tried: `PressFeedback.DIP_ALPHA` .9 → .75, the alpha
moved off the slow grow spring onto the quick spring (`PressFeedback.kt`,
dock `slotAlphas` in `HomeTiles.kt`), and the dock's ripple indication
removed (it greyed the whole cell). 연우 installed .12.54 and reports the
tap dim still does not show. Find why — in code, with file and line — before
changing anything: whether `pressed` ever becomes true on a quick tap
through `rememberIconGestures`, whether the alpha layer is overridden or
never reached, or whether the launch covers it. Then fix the mechanism so
the dim is actually visible on Home, dock, folder and Library icons,
badge included.

The diagonal-swipe arbitration from .12.54 is confirmed perfect on device —
do not touch it.

Current version is `27.b.8.12.54`. Bump once to `27.b.8.12.55` and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 55 -->`
markers). If the causes turn out separate per surface, make separate commits
per surface so each can be reverted alone.

## Goal

One tap on an app launches it, immediately after a scroll or page swipe, on
Home and in the App Library — the way Duo behaves. A tap that lands while
the surface is still moving should select the app under the finger (stopping
the motion is fine; swallowing the tap is the bug). A tap right after the
motion settles must not be eaten either.

And a tapped icon plus its badge visibly dim to about .72–.75 brightness
while the finger is down and while the app starts, on every surface. The
long-press grow-and-grey (.70 alpha, 1.16x, slow spring) and the menu-open
restore keep working as they do now; the whole-cell grey must not come back
(no ripple indication on icon cells).

## Known starting points (verify, then fix the mechanism — do not guess)

- `PageGestures.kt` (`onePageGestures`) deliberately catches a touch on a
  still-moving page: `caught` consumes the down and the comment says "that
  touch does not open the app under it." That was an earlier iOS reading;
  연우's device report overrides it. The catch itself (stopping the page
  under the finger) may stay; the tap must still reach the app.
- The Library list is a scrollable; a tap during its fling is consumed to
  stop the scroll, and something may also eat the first tap after it stops.
  Find what, in code, before changing anything.
- Check whether the pager's own settling/fling, or a gesture layer above the
  tiles, intercepts the first tap after a page swipe on Home.

State the mechanism you found for each surface in the commit message or PR
description, with file and line. If a surface turns out to already work,
say so and leave it alone.

## Constraints

- `LauncherScreen.kt`: avoid touching it. If a fix truly needs it, keep the
  change to the smallest possible gate and say so in the PR description —
  that file has a history of ART VerifyError crashes from capture changes
  that CI cannot catch, so it gets a separate APK check before install.
- Do not change scroll physics, page settle feel, or the diagonal-swipe
  arbitration landed in 27.b.8.12.54 (`PageGestures.kt` decisive-lean rule).
- Long-press, drag, and edit-mode entry must keep working exactly as now; a
  tap that becomes a hold is not a launch.
- Verification scope: run only the tests related to what you changed, plus
  confirm the APK builds, the version bump and the commit split. Do not run
  the full unit suite or full lint — CI runs those on the PR.
- Follow `tasks/CODING-RULES.md`. Open a pull request against
  `liquid-floating-rail` when done, and set this file's status to done in
  the same PR.
