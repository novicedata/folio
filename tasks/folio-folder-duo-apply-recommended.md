---
id: folio-folder-duo-apply-recommended
status: open
created: 2026-12-21
branch: liquid-floating-rail
---
# Apply the folder comparison report's recommended plan as written

연우's direction, 2026-12-21: 권장안대로 코덱스 시켜줘. 권장안을 니가
해석해서 지시하지 말고 코덱스가 내놓은 권장안 그대로.

Implement the recommended plan exactly as written in
`tasks/folio-folder-duo-compare-report.md` — the report you produced
for `tasks/folio-folder-duo-compare.md`. Follow its stated order and
its recommended (권장) scope. This spec deliberately does not restate
or reinterpret the recommendations; the report is the instruction.

The conditional (조건부) items are not part of this task unless the
report's own order says to check them after the recommended items and
they are still visibly needed; the excluded (제외) items stay out.

Current version is `27.b.8.12.92`. Bump to `27.b.8.12.93` for the first
landed stage (further stages bump the patch each time) and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 93 -->`
markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Land in shippable stages with separate
commits per stage if the report's order implies stages. Set this file's
status to done in the final push. If any recommended item cannot be
applied as written, say which and why in the commit message instead of
silently substituting a different approach.

## Constraints

- 연우's standing constraint: resources. Heavy resource use shows up as
  heat and stutter and is not acceptable. State battery/heat/frame cost
  in the commit message for anything that adds recurring work.
- Do not break what 연우 has confirmed: the .12.90 immediate folder
  touch response and grow-from-tile, the .12.92 smooth folder close,
  folder create/reorder, folder child long-press grow and grey, tap
  dim, scroll-tap selection, diagonal-swipe arbitration, the
  remove-type dialog, landscape settle retention, widget-page and home
  editing, library search/entry/scroll. Geometry values are 연우's
  measured numbers — do not retune placement to fit.
- `LauncherScreen.kt`: avoid touching it; if truly needed, smallest
  possible gate, said in the commit message (VerifyError history, CI
  cannot catch it).
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.
