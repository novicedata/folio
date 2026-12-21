---
id: folio-folder-open-hitch
status: open
created: 2026-12-21
branch: liquid-floating-rail
---
# One-frame hitch mid folder grow/shrink

연우's report, 2026-12-21, on .12.90. A recording of his device is in
the repo at `tasks/reference/folder-open-hitch.mp4.b64` (base64-decode
it to an mp4 and watch it frame by frame; extract frames with ffmpeg if
that is how you see video).

In 연우's words: 폴더마다 커지고 작아지고 과정 중간에 한프레임 정도
뭔가 탁 걸리는 부분이 있어 — in every folder's growing and shrinking,
midway through the motion there is about a one-frame catch, a visible
hitch, before it continues.

**Confirm it from the recording, infer the cause, and fix it.** There is
no diagnosis to follow — the recording is the spec. The grow and shrink
should run smooth end to end with no catch in the middle.

연우's standing constraint: resources. If a fix would use too much, it
shows up as heat and stutter — that trade is not acceptable. Prefer the
cheap mechanism that looks the same, keep per-frame work bounded, and
state battery/heat/frame cost in the commit message for anything that
adds recurring work.

Current version is `27.b.8.12.90`. Bump to `27.b.8.12.91` and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 91 -->`
markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Set this file's status to done in the
same push.

## Constraints

- Do not break what 연우 has confirmed: the .12.90 immediate folder
  touch response and grow-from-tile, folder create/reorder, folder
  child long-press grow and grey, tap dim, scroll-tap selection,
  diagonal-swipe arbitration, the remove-type dialog, landscape settle
  retention, widget-page and home editing, library
  search/entry/scroll. Geometry values are 연우's measured numbers —
  do not retune placement to fit.
- `LauncherScreen.kt`: avoid touching it; if truly needed, smallest
  possible gate, said in the commit message (VerifyError history, CI
  cannot catch it).
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.
