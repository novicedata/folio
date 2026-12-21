---
id: folio-folder-open-feel
status: open
created: 2026-12-21
branch: liquid-floating-rail
---
# Folder open: slow to react, pops instead of growing

연우's report, 2026-12-21, on .12.89. A recording of his device is in
the repo at `tasks/reference/folder-open.mp4.b64` (base64-decode it to
an mp4 and watch it; extract frames with ffmpeg if that is how you see
video). Two problems, in 연우's words:

1. 폴더 클릭시 반응 느림 — tapping a folder reacts slowly.
2. 폴더 클릭 후 폴더가 커지는 느낌보다는 팝업으로 한번에 나오는 느낌이
   강함 — after the tap, the folder feels like a popup appearing all at
   once rather than growing open from the folder itself.

**Confirm both from the recording and the code, infer the causes, and
fix them.** There is no diagnosis to follow — the recording is the
spec. The folder should answer the tap immediately and visibly grow
from its own tile into the open folder, the way Duo's does.

연우's standing constraint: resources. If a fix would use too much, it
shows up as heat and stutter — that trade is not acceptable. Prefer the
cheap mechanism that looks the same, keep per-frame work bounded, and
state battery/heat/frame cost in the commit message for anything that
adds recurring work.

Current version is `27.b.8.12.89`. Bump to `27.b.8.12.90` and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 90 -->`
markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Set this file's status to done in the
same push.

## Constraints

- Do not break what 연우 has confirmed: folder create/reorder, folder
  child long-press grow and grey, tap dim, scroll-tap selection,
  diagonal-swipe arbitration, the remove-type dialog, landscape settle
  retention, widget-page and home editing, library search/entry/scroll.
  Geometry values are 연우's measured numbers — do not retune placement
  to fit.
- `LauncherScreen.kt`: avoid touching it; if truly needed, smallest
  possible gate, said in the commit message (VerifyError history, CI
  cannot catch it).
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.
