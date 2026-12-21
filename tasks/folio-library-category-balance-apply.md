---
id: folio-library-category-balance-apply
status: open
created: 2026-12-21
branch: liquid-floating-rail
---
# Apply the category-balance report's recommended plan as written

연우's direction, 2026-12-21: 권장안대로 하는데 보관함 들어갈때마다
새로 자원쓰진않나? 계산하는데?

Implement the recommended plan exactly as written in
`tasks/folio-library-category-balance-report.md` — the report you
produced for `tasks/folio-library-category-balance.md`. Follow its
stated order. This spec deliberately does not restate or reinterpret
the recommendations; the report is the instruction.

연우's resource concern, answered from the code before this task: the
per-app category data is already cached (`LibraryAppDataCache`, keyed
on the installed package list), so classification does not rerun on
every Library entry — only when the installed set changes. Keep it
that way: **no new per-entry work, no per-frame reclassification, no
periodic store queries.** The mapping-table lookup and empty-category
filtering must ride the existing cached classification. State the
battery/heat/frame cost in the commit message.

Current version is `27.b.8.12.97`. Bump to `27.b.8.12.98` for the first
landed stage (further stages bump the patch each time) and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 98 -->`
markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Land in shippable stages with separate
commits per stage if the report's order implies stages. Set this file's
status to done in the final push. If any recommended item cannot be
applied as written, say which and why in the commit message instead of
silently substituting a different approach.

## Constraints

- 연우's standing constraint: resources. Heavy resource use shows up as
  heat and stutter and is not acceptable.
- Do not break what 연우 has confirmed: library category open/close
  (.12.97), library search/entry/scroll and its glass, folder
  open/close feel (.12.90–.12.96), folder create/reorder, tap dim,
  scroll-tap selection, diagonal-swipe arbitration, the remove-type
  dialog, landscape settle retention, widget-page and home editing.
  Geometry values are 연우's measured numbers — do not retune
  placement to fit. Hiding empty categories changes the box count;
  keep the existing layout rules for however many boxes remain.
- `LauncherScreen.kt`: avoid touching it; if truly needed, smallest
  possible gate, said in the commit message (VerifyError history, CI
  cannot catch it).
- Verification scope: related tests only in the commit, no local build
  or local test runs — CI verifies (연우's direction, 2026-12-21).
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.
