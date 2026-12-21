---
id: folio-search-capsule-duo-match
status: blocked
created: 2026-12-21
branch: liquid-floating-rail
---
# Search pill and search field match the Duo recording

Blocked on release numbering (2026-12-21). The requested `27.b.8.12.100`
fails the `0..99` check in `app/build.gradle.kts`. Removing that check
would give this release the same version code (27081300) as `27.b.8.13.0`
in both Gradle and `SoftwareUpdate.versionCodeOf`. Confirm the rollover
or a change to the release scheme before implementing.

연우's direction, 2026-12-21: 듀오 영상확인하고(4초짜리) 내 꺼랑
비교해서 검색 알약 크기, 모양, 진입 애니메이션. 검색창 크기, 모양,
애니메이션. 똑같이 만들어달라해.

Two recordings are in the repo (base64-decode to mp4 and watch frame by
frame; extract frames with ffmpeg if that is how you see video):

- `tasks/reference/search-capsule-duo.mp4.b64` — the Duo (target)
- `tasks/reference/search-capsule-folio.mp4.b64` — 연우's phone now

Goal: compare the two and make Folio's match the Duo's — the search
pill's size and shape and its entry animation, and the opened search
field's size, shape and animation. **Watch both recordings and do the
rest yourself**: infer the differences, measure size/shape/motion,
select what to change, and implement it. There is no transcript to
follow — the recordings are the spec.

연우's standing constraint: resources. If matching the recording would
use too much, it shows up as heat and stutter — that trade is not
acceptable. Prefer the cheap mechanism that looks the same, keep
per-frame work bounded, and state battery/heat/frame cost in the
commit message for anything that adds recurring work. (Known open
item, parked by 연우: cover heat on search-open, cause unproven — do
not assert a cause, and do not add recurring work to the search-open
path.)

Current version is `27.b.8.12.99`. Bump to `27.b.8.12.100` for the
first landed stage (further stages bump the patch each time) and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 100 -->`
markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Land in shippable stages with separate
commits per stage if it is large. Set this file's status to done in the
final push.

## Constraints

- Do not break what 연우 has confirmed: the search droplet and fixed
  rim (.12.10), diagonal-swipe arbitration into search, library
  category open/balance (.12.97–.12.99), folder open/close feel
  (.12.90–.12.96), folder create/reorder, tap dim, scroll-tap
  selection, the remove-type dialog, landscape settle retention,
  widget-page and home editing. Geometry values outside the search
  pill/field are 연우's measured numbers — do not retune placement to
  fit.
- `LauncherScreen.kt`: avoid touching it; if a stage truly needs it,
  smallest possible gate, said in the commit message (VerifyError
  history, CI cannot catch it).
- Verification scope: related tests only in the commit, no local build
  or local test runs — CI verifies (연우's direction, 2026-12-21).
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.
