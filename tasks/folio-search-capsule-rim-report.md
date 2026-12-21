---
id: folio-search-capsule-rim-report
status: open
created: 2026-12-22
branch: liquid-floating-rail
---
# Search pill white rim too thick while descending — analysis only

연우's words, 2026-12-22, about .13.2 with a recording of his phone:
이제 애니메이션도 좋고 다 좋은데. 내려올때 검색 알약의 하얀 테두리가
너무 두껍게 잘보여서 좀 이상해. 이거 해결안 알려달라해. 그리고 내말
이해했는지도 알아와.

Recording: `tasks/reference/search-capsule-rim-folio.mp4.b64`
(base64-decode to mp4, watch frame by frame). The Duo target is
`tasks/reference/search-capsule-duo.mp4.b64`.

**Analysis only — do not change app code in this task.** Write
`tasks/folio-search-capsule-rim-report.md` (Korean, for 연우) and push
only that report plus this file's status. No version bump.

The report must contain:

1. **Restate what 연우 is pointing at, in your own words**, from the
   recording: what happens, when in the descent it is visible, and
   what looks wrong. 연우 explicitly wants to check you understood —
   this section is that check, so be specific about the frames.
2. The mechanism, from the code: what draws that white rim, why it
   reads thicker/more visible during the descent than at rest (scale,
   stroke width under transform, alpha, blur, background contrast —
   whatever the code and frames actually show; no guessing, cite
   file and line).
3. How the Duo recording handles the same moment.
4. Solution options with trade-offs, including resource cost
   (battery/heat/frame) for each, and your recommendation. 연우's
   standing constraint: heavy resource use causing heat/stutter is
   not acceptable. The droplet and fixed rim (.12.10) and the .13.2
   synchronized landing are confirmed-good — options must not break
   them, or must say plainly what they would change.

**Push directly to `liquid-floating-rail`. Do not open a pull
request.** Set this file's status to done in the same push. Follow
`tasks/CODING-RULES.md`.
