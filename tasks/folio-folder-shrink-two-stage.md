---
id: folio-folder-shrink-two-stage
status: done
created: 2026-12-21
branch: liquid-floating-rail
---
# Folder stutter got worse; shrink still reads as two stages

연우's report, 2026-12-21, on .12.91. A recording of his device is in
the repo at `tasks/reference/folder-shrink-two-stage.mp4.b64`
(base64-decode it to an mp4 and watch it frame by frame; extract frames
with ffmpeg if that is how you see video).

In 연우's words: 버벅임이 더 심해졌으며 아직도 폴더 작아지는
애니메이션이 두단계로 나뉘는 듯한 느낌이 유지됨 — the stutter got
worse, and the folder shrinking animation still feels split into two
stages.

**Confirm both from the recording, infer the causes, and fix them.**
There is no diagnosis to follow — the recording is the spec. Folder
open and close should run smooth end to end as one continuous motion,
with no catch and no two-stage feel. Note .12.91's change made the
stutter worse on 연우's device; treat that as evidence about what the
real cost is, not as a foundation to keep.

연우's standing constraint: resources. If a fix would use too much, it
shows up as heat and stutter — that trade is not acceptable. Prefer the
cheap mechanism that looks the same, keep per-frame work bounded, and
state battery/heat/frame cost in the commit message for anything that
adds recurring work.

Current version is `27.b.8.12.91`. Bump to `27.b.8.12.92` and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 92 -->`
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
