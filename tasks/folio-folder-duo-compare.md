---
id: folio-folder-duo-compare
status: done
created: 2026-12-21
branch: liquid-floating-rail
---
# Folder open/close and panel design: Folio vs Duo, compared

연우's request, 2026-12-21. Two recordings are in the repo
(base64-decode each to an mp4 and watch them frame by frame; extract
frames with ffmpeg if that is how you see video):

- Duo (bright background): `tasks/reference/folder-compare-duo.mp4.b64`
- Folio on 연우's phone (dark background):
  `tasks/reference/folder-compare-folio.mp4.b64`

This is an analysis task first. Compare the two recordings and the
current Folio code, and write the report to
`tasks/folio-folder-duo-compare-report.md`, pushed directly to
`liquid-floating-rail` (no pull request). Do not change app code in
this task unless 연우 asks after reading the report.

The report answers, in Korean, with frame evidence from both recordings:

1. What differs between Folio and Duo in folder opening and closing —
   timing, curve, what grows from where, what the background does.
2. What differs in the folder panel's design — refraction at the edges,
   rim light / light band, depth and shadow, tint and opacity, corner
   shape, and the background blur degree behind the panel.
3. For each difference, what approach would make Folio match Duo.
4. For each approach, the resource difference — per-frame work, blur
   passes and their pixel counts, battery/heat/stutter risk on 연우's
   device. 연우's standing constraint: heavy resource use shows up as
   heat and stutter and is not acceptable, so rank the approaches by
   cost and mark which ones stay within a sane budget.

Current version is `27.b.8.12.92`; this task does not bump it. Set this
file's status to done in the same push as the report.

## Constraints

- Geometry values are 연우's measured numbers — treat them as given,
  not as something to retune.
- Follow `tasks/CODING-RULES.md`.
