---
id: folio-library-dock-blur-and-cover-stutter
status: done
created: 2026-12-20
branch: liquid-floating-rail
---
# Library dock blur boundary and cover entry stutter

연우's report, 2026-12-20, on .12.80. A photo of his device is in the
repo at `tasks/reference/library-dock-blur-boundary.jpg.b64`
(base64-decode it to a jpg and look at it). Two problems:

1. In the App Library, the side dock bar's blur and the background blur
   differ in degree, so a visible boundary line shows where they meet
   (right side of the photo). The two should read as one continuous
   blurred surface, the way Duo's does in the recordings from
   `tasks/folio-library-duo-match.md`.
2. Library entry stutters on the cover posture only.

**Confirm both problems yourself, infer the causes, and fix them.**
There is no diagnosis to follow — the photo and the code are the spec.

연우's standing constraint: resources. If a fix would use too much, it
shows up as heat and stutter — that trade is not acceptable. Prefer the
cheap mechanism that looks the same, keep per-frame work bounded, and
state battery/heat/frame cost in the commit message for anything that
adds recurring work. If part of it cannot be fixed within a sane
budget, say which part and why in the commit message instead of
silently dropping it or shipping the expensive version.

Current version is `27.b.8.12.80`. Bump to `27.b.8.12.81` and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 81 -->`
markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Set this file's status to done in the
same push.

## Constraints

- Do not break what 연우 has confirmed: tap dim, scroll-tap selection,
  diagonal-swipe arbitration, folder create/reorder, long-press grow
  and grey, the remove-type dialog, landscape settle retention,
  widget-page and home editing, and the .12.78–.12.80 library search,
  entry, scroll and wallpaper blur. Geometry values are 연우's measured
  numbers — do not retune placement to fit.
- `LauncherScreen.kt`: avoid touching it; if truly needed, smallest
  possible gate, said in the commit message (VerifyError history, CI
  cannot catch it).
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.
