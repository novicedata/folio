---
id: folio-library-category-open
status: done
created: 2026-12-21
branch: liquid-floating-rail
---
# App Library category folder opens like the SE3 recording

연우's direction, 2026-12-21. Tapping a category folder in Folio's App
Library currently does nothing — it is not implemented at all. A
reference recording (iPhone SE3) is in the repo at
`tasks/reference/library-category-open-se3.mp4.b64` (base64-decode it
to an mp4 and watch it frame by frame; extract frames with ffmpeg if
that is how you see video).

Goal: implement category-folder opening in the App Library the way the
recording shows — how it opens from the category tile, what the opened
state looks like (title, app grid, background), how it closes, and how
apps inside behave. **Watch the recording and do the rest yourself**:
infer the behaviour, measure the layout and motion, select what to
change, and implement it. There is no transcript to follow — the
recording is the spec.

연우's standing constraint: resources. If matching the recording would
use too much, it shows up as heat and stutter — that trade is not
acceptable. Prefer the cheap mechanism that looks the same, keep
per-frame work bounded, and state battery/heat/frame cost in the commit
message for anything that adds recurring work.

Current version is `27.b.8.12.96`. Bump to `27.b.8.12.97` for the first
landed stage (further stages bump the patch each time) and add CHANGELOG
Unreleased lines in the existing format (`<!-- beta 97 -->` markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Land in shippable stages with separate
commits per stage if it is large. Set this file's status to done in the
final push.

## Constraints

- Do not break what 연우 has confirmed: folder open/close feel
  (.12.90–.12.96), folder create/reorder, tap dim, scroll-tap selection,
  diagonal-swipe arbitration, the remove-type dialog, landscape settle
  retention, widget-page and home editing, library
  search/entry/scroll and its glass. Geometry values are 연우's
  measured numbers — do not retune placement to fit.
- `LauncherScreen.kt`: avoid touching it; if a stage truly needs it,
  smallest possible gate, said in the commit message (VerifyError
  history, CI cannot catch it).
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.
