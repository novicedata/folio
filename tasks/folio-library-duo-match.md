---
id: folio-library-duo-match
status: done
created: 2026-12-20
branch: liquid-floating-rail
---
# App Library entry, scroll and search match Duo in every posture

연우's direction, 2026-12-20. Six reference recordings are in the repo
(base64-decode each to an mp4 and watch them; extract frames with ffmpeg
if that is how you see video):

- Duo (the target): `tasks/reference/library-duo-cover.mp4.b64`,
  `tasks/reference/library-duo-portrait.mp4.b64`,
  `tasks/reference/library-duo-landscape.mp4.b64`
- Folio today (for comparison): `tasks/reference/library-folio-cover.mp4.b64`,
  `tasks/reference/library-folio-portrait.mp4.b64`,
  `tasks/reference/library-folio-landscape.mp4.b64`

Each recording shows App Library entry, scrolling and search in that
posture. **Watch all six and do the rest yourself**: infer the
behaviour, measure the layout and motion, select what to change, and
implement it so Folio matches Duo in cover, portrait and landscape.
There is no transcript to follow — the recordings are the spec.

One hard constraint from 연우: **resources**. If matching Duo would use
too much, it shows up as heat and stutter on his device — that trade is
not acceptable. Prefer the cheap mechanism that looks the same, keep
per-frame work bounded, and state battery/heat/frame cost in the commit
message for anything that adds recurring work. If some part of the Duo
behaviour cannot be matched within a sane budget, say which part and
why in the commit message instead of silently dropping it or shipping
the expensive version.

Current version is `27.b.8.12.77`. Bump to `27.b.8.12.78` for the first
landed stage (further stages bump the patch each time) and add CHANGELOG
Unreleased lines in the existing format (`<!-- beta 78 -->` markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Land in shippable stages with separate
commits per stage if it is large. Set this file's status to done in the
final push.

## Constraints

- Do not break what 연우 has confirmed: tap dim, scroll-tap selection,
  diagonal-swipe arbitration, folder create/reorder, long-press grow
  and grey, the remove-type dialog, landscape settle retention,
  widget-page and home editing. Library geometry values are 연우's
  measured numbers — do not retune placement to fit.
- `LauncherScreen.kt`: avoid touching it; if a stage truly needs it,
  smallest possible gate, said in the commit message (VerifyError
  history, CI cannot catch it).
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.
