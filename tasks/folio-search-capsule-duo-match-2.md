---
id: folio-search-capsule-duo-match-2
status: open
created: 2026-12-21
branch: liquid-floating-rail
---
# Search pill and field still do not match the Duo — second pass

연우's verdict on .13.0, 2026-12-21, with a recording of his phone:
검색 알약, 검색창 둘 사이즈도 다르고 듀오랑 너무 달라. 듀오처럼 검색
알약과 검색창 동시에 안착되지도 않고 애니메이션도 이상하고.

Recordings in the repo (base64-decode to mp4, watch frame by frame):

- `tasks/reference/search-capsule-duo.mp4.b64` — the Duo (target)
- `tasks/reference/search-capsule-folio-now.mp4.b64` — 연우's phone on
  .13.0 (the rejected result)
- `tasks/reference/search-capsule-folio.mp4.b64` — before .13.0

Goal: make Folio match the Duo — the search pill's size and shape, the
opened search field's size and shape, and the entry animation, in
particular the pill and the field **settling together at the same
time** the way they do on the Duo. 연우 says the two sizes are still
different from each other and both far from the Duo, and the
animation is wrong. **Watch the recordings and do the rest yourself**:
infer, measure, select, implement. The recordings are the spec; the
first pass's numbers are not — re-derive from the Duo recording.

연우's standing constraint: resources. Heat and stutter from heavy
resource use are not acceptable. Prefer the cheap mechanism that
looks the same, keep per-frame work bounded, state battery/heat/frame
cost in the commit message for anything recurring. (Cover heat on
search-open is parked, cause unproven — do not assert a cause, do not
add recurring work to the search-open path.)

Current version is `27.b.8.13.0`. Bump the patch for each landed stage
(.13.1, .13.2, ...) and add CHANGELOG Unreleased lines in the
existing format.

**Push directly to `liquid-floating-rail`. Do not open a pull
request.** Land in shippable stages, separate commits per stage. Set
this file's status to done in the final push.

## Constraints

- Do not break what 연우 has confirmed: the search droplet and fixed
  rim (.12.10), diagonal-swipe arbitration into search, library
  category open/balance (.12.97–.12.99), folder open/close feel
  (.12.90–.12.96), folder create/reorder, tap dim, scroll-tap
  selection, the remove-type dialog, landscape settle retention,
  widget-page and home editing. Geometry outside the search
  pill/field is 연우's measured numbers — do not retune placement.
- `LauncherScreen.kt`: avoid touching it; smallest possible gate only
  if truly needed, said in the commit message.
- Verification: related tests only, no local build or test runs — CI
  verifies. New strings need Korean and Chinese in the same push.
- Follow `tasks/CODING-RULES.md`.
