---
id: folio-search-capsule-rim-apply
status: open
created: 2026-12-22
branch: liquid-floating-rail
---
# Apply the rim report's recommendation as written

연우 approved applying the recommendation exactly as written
(2026-12-22): 권장안대로 적용해줘.

The recommendation is in `tasks/folio-search-capsule-rim-report.md`.
**Apply it as written — do not reinterpret it.** This file does not
restate the recommendation; the report is the spec.

Current version is `27.b.8.13.2`. Bump the patch (.13.3) and add
CHANGELOG Unreleased lines in the existing format.

**Push directly to `liquid-floating-rail`. Do not open a pull
request.** Set this file's status to done in the final push.

## Constraints

- Do not break what 연우 has confirmed: the search droplet, the
  .13.2 synchronized landing of pill and panel, diagonal-swipe
  arbitration, library category open/balance, folder feel, tap dim,
  the remove-type dialog, landscape settle, home/widget editing.
- Resources: no new recurring per-frame work; state cost in the
  commit message if any is added.
- `LauncherScreen.kt`: avoid touching it.
- Verification: related tests only, no local build or test runs — CI
  verifies. New strings need Korean and Chinese in the same push.
- Follow `tasks/CODING-RULES.md`.
