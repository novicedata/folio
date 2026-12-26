---
id: folio-search-capsule-rim-report
status: done
created: 2026-12-22
branch: liquid-floating-rail
---

# 내려오는 검색 알약에 흰 테두리가 유독 두껍게 보이는 이유

2026-12-22 · Folio 27.b.8.13.2 · 커버 화면 · 분석 및 제안

## 연우님이 짚으신 장면

**화면 위에서 물방울이 내려와 옆으로 길어질 때, 검은 알약보다 그 주위를 두른 흰 띠가 먼저 눈에 들어옵니다.** 처음에는 밑변이 하얗게 강조되고, 위쪽까지 화면 안에 들어오는 순간에는 ‘검색’ 글자와 마이크를 굵은 흰 선으로 한 바퀴 둘러친 것처럼 보입니다. 그러다 알약과 추천 앱 패널이 한창 내려오는 중에 흰 띠만 툭 사라집니다. 두 요소가 함께 내려와 살짝 튕기고 자리 잡는 움직임은 그대로 두고, **내려오는 동안 잠깐 생기는 흰 띠의 존재감만 줄여 달라**는 말씀으로 이해했습니다.

[연우님이 보내신 녹화](reference/search-capsule-rim-folio.mp4.b64)에서 처음 검색을 여는 장면을 한 프레임씩 보면 차이가 뚜렷합니다. 두 영상 모두 첫 프레임을 0으로 셌고, 프레임 간격이 일정하지 않아 파일에 기록된 표시 시각을 썼습니다. F는 Folio, D는 Duo입니다.

| 프레임 | 재생 시각 | 화면에서 보이는 변화 |
|---|---|---|
| F12 → F13 | 0.167 → 0.175초 | 남색 배경 위로 검은 물방울 아랫부분이 보이기 시작합니다. 아래쪽 흰 선은 약 4px입니다. |
| F18 → F21 | 0.217 → 0.242초 | 윗부분은 아직 화면 밖에 있습니다. 양쪽 곡선과 이어진 U자 밑변이 약 10px에서 13px로 두꺼워집니다. 그 아래 추천 앱 패널의 윗선은 훨씬 가늡니다. |
| F22 → **F26** | 0.250 → **0.283초** | 위쪽 흰 선도 드러납니다. F26에서는 알약이 화면 상단에서 완전히 떨어집니다. 밝은 띠가 위아래는 각각 약 **13px**, 양옆은 약 **9px** 두께로 알약을 감쌉니다. |
| **F27** → F76 | **0.292초** → 0.742초 | 바로 다음 프레임에 굵은 띠가 사라집니다. 이후 알약은 더 넓어지고 패널과 함께 안착합니다. 정지한 F76에는 가느다란 유리 반사광이 남습니다. |

나머지 세 번도 **F152 → F153**(1.825 → 1.833초), **F270 → F271**(3.200 → 3.208초), **F388 → F389**(4.600 → 4.608초)에서 같은 변화가 보입니다. 네 번 모두 사라지기 직전 위아래 띠는 약 13px입니다.

## 같은 순간 Duo에서 보이는 것

[Duo 녹화](reference/search-capsule-duo.mp4.b64)에서는 D33(0.550초)에 검은 점이 보이고, D36–D39(0.600–0.650초)에는 검은 밑면이 둥글게 늘어납니다. F26과 폭이 비슷한 **D41(0.683초)**에서도 옆면은 배경에서 바로 검은색으로 넘어갑니다. D42(0.700초)에 알약 윗변과 화면 상단 사이에 틈이 생겨도 굵은 흰 고리가 보이지 않습니다. D48–D60(0.800–1.000초)에는 아래쪽으로 날씨와 달력이 비치고 가장자리에 가는 빛이 남습니다. 두 번째와 세 번째로 열 때도 같은 모습입니다(D140–D144, D229–D233).

두 영상은 배경 밝기가 다릅니다. 그래도 왼쪽 끝을 가로질러 **배경 → 가장자리 → 알약 안쪽** 순으로 밝기(0–255)를 읽으면 F26은 **18 → 166 → 1**, D41은 **121 → 0 → 0**입니다. Folio에서는 양쪽보다 밝은 선이 한 번 더 끼어 있습니다. Duo 쪽은 영상에서 확인되는 모양까지만 비교했습니다.

<details>
<summary>영상에서 두께와 밝기를 잰 방법</summary>

두 파일의 Base64 인코딩을 풀고 FFmpeg로 화면 상단을 확대·축소 없이 추출한 뒤, Pillow의 회색조(단일 채널 L)로 읽었습니다. Folio는 720×1138px, Duo는 720×1048px입니다. 위아래 두께는 Folio 화면 중앙에서 좌우 10px 안의 21열을 행마다 중앙값으로 읽고, 해당 경계에서 밝기 100 이상이 이어지는 길이를 셌습니다. F26에서 화면 중심보다 위로 544–556px와 405–417px에 각각 13px가 잡힙니다. F27과 F76의 윗선은 최고 밝기가 각각 68, 84라 같은 기준으로는 굵은 띠가 잡히지 않습니다.

양옆은 화면 중심에서 위로 Folio 481px, Duo 436px 지점의 위아래 2px를 포함한 5행의 중앙값으로 읽었습니다. F26에서 같은 기준을 넘는 양 끝은 각각 9px입니다. 밝기는 각 화면 중심에서 왼쪽으로 256, 242, 230px 떨어진 세 곳에서 읽었습니다. 이 값은 압축된 영상에서 밝은 부분을 구분하기 위한 근삿값입니다. 코드의 dp와 영상의 px는 구분했습니다.

</details>

## 내려오는 동안 테두리가 두드러지는 이유

1. **흰 선을 따로 그립니다.** [Spotlight.kt 417–441행](../app/src/main/java/com/mccal/folio/Spotlight.kt#L417-L441)의 알약 레이어 안에서 유리와 글자를 담은 `Row` 다음에 [같은 크기의 `Spacer`가 흰 선을 그립니다](../app/src/main/java/com/mccal/folio/Spotlight.kt#L475-L492). 두께는 8dp와 짧은 변 절반 중 작은 값입니다. [커버 화면의 알약 높이 92dp](../app/src/main/java/com/mccal/folio/Spotlight.kt#L398-L400)에서는 8dp가 그대로 적용됩니다. 선 중심을 두께의 절반만큼 안으로 넣어 선 전체가 검은 알약 안에 그려집니다.
2. **선의 불투명도는 0.65로 고정됩니다.** [표시 조건과 레이어 불투명도](../app/src/main/java/com/mccal/folio/Spotlight.kt#L417-L430)를 보면 일반 동작으로 열 때 알약 레이어의 불투명도는 진행값 `p`가 1/12에 이르면 이미 1입니다. 이후 흰 선은 옅어지지 않습니다. `showRim`은 `p < 0.75`일 때만 참이므로 F26 → F27처럼 선이 한 번에 사라집니다. 여기서 `p`는 [알약과 패널에 함께 전달되는](../app/src/main/java/com/mccal/folio/MainActivity.kt#L608-L609) [스프링 진행값](../app/src/main/java/com/mccal/folio/MainActivity.kt#L423-L428)입니다. ‘동작 줄이기’에서는 이 선을 처음부터 그리지 않습니다.
3. **고정한 선도 알약과 함께 늘어납니다.** [가로·세로 성장식](../app/src/main/java/com/mccal/folio/Spotlight.kt#L99-L105)과 [24dp 물방울에서 출발하는 변환](../app/src/main/java/com/mccal/folio/Spotlight.kt#L431-L440)을 적용하면 위아래 선의 두께는 `8dp × scaleY`, 양 끝 중앙은 `8dp × scaleX`입니다. 커버에서 `scaleY = 24/92 + (1 − 24/92) × p(3 − 2p)`이므로 위아래는 `p = 0.5`에 벌써 8dp, 0.75 직전에 약 8.74dp입니다. 이때 가로 배율은 아직 1보다 작아 양옆이 더 얇습니다. 세로 확대가 기본 8dp에 더하는 두께는 최대 약 9%입니다. F26의 알약 높이 약 152px에 원래 선과 알약 높이의 비율을 적용하면 한쪽 두께는 `152 × 8/92 ≈ 13.2px`로 관찰값과 맞습니다. 결국 **8dp짜리 선이 알약 윗변까지 드러날 때도 불투명도 0.65를 유지하는 점**이 가장 크게 작용합니다.
4. **어두운 바탕 위로 선이 또렷하게 남습니다.** [알약 표면](../app/src/main/java/com/mccal/folio/Spotlight.kt#L407-L412)은 [배경에 블러를 적용](../app/src/main/java/com/mccal/folio/StatusRail.kt#L256-L273)하고 [검은색을 위에서 아래로 0.96 → 0.88 → 0.32로 입힙니다](../app/src/main/java/com/mccal/folio/Spotlight.kt#L629-L631). 뒤에 그린 흰 선에는 이 블러가 걸리지 않습니다. 검은 내부와 짙은 남색 배경 사이에서 더 도드라집니다. 안착 뒤에도 남는 [0.5dp 하이라이트](../app/src/main/java/com/mccal/folio/StatusRail.kt#L604-L612)와 [유리 가장자리 효과](../app/src/main/java/com/mccal/folio/StatusRail.kt#L943-L948)는 별도입니다. 유리 효과를 쓸 수 없을 때도 [기본 1dp 선](../app/src/main/java/com/mccal/folio/FolioGlass.kt#L44-L45) 위에 같은 임시 흰 선이 추가됩니다.

## 해결안과 추천

**먼저 [Spotlight.kt 481행](../app/src/main/java/com/mccal/folio/Spotlight.kt#L481)의 고정 두께만 8dp에서 2dp로 줄여 비교해 보길 권합니다.** 불투명도 0.65와 사라지는 시점 0.75는 그대로 둡니다. F26과 같은 크기에서 위아래 약 3px, 양옆 약 2px로 예상합니다. 어두운 배경에서 작은 물방울을 알아볼 단서를 남기면서 흰 띠의 면적을 줄일 수 있습니다. 2dp는 비교를 위한 시작값이며 변경 후 실측값은 없습니다.

| 선택지 | 보이는 차이와 단점 | 프레임 비용과 배터리·발열 예상 |
|---|---|---|
| **① 고정 두께만 2dp로** | 폭을 직접 줄입니다. 처음 물방울이 보일 때 밑선이 약 1px로 가늘어져 어두운 배경에서 놓칠 수 있습니다. | 기존처럼 선을 한 번 그려 두고 진행값 0.75에서 제거합니다. 프레임마다 추가 계산이나 레이어가 없어 전력·발열 증가 요인이 작습니다. |
| ② 8dp를 유지하고 고정 불투명도만 0.25로 | 흰빛은 약해집니다. 넓은 회색 띠와 갑자기 사라지는 변화가 남고, 초기 대비도 낮아집니다. | 색상 상수만 바뀝니다. 그리기 횟수와 면적이 같아 전력·발열은 현 수준으로 예상합니다. |
| ③ 8dp와 0.65를 유지하고 0.5에서 제거 | 처음 보이는 물방울을 보존하고 완전한 흰 고리가 되기 전에 끊습니다. 두꺼운 U자 밑변은 남고 사라지는 순간이 더 빨라집니다. 기존 0.75 시점을 바꿉니다. | 표시 조건이 바뀌는 횟수는 같고 선이 보이는 구간만 짧아집니다. 프레임당 작업이 늘지 않으며 전력·발열 절감량은 알 수 없습니다. |
| ④ 별도 레이어에서 서서히 투명하게 | 끊기는 느낌은 줄지만 [.12.10에서 확정한 고정 방식](../CHANGELOG.md#L123-L128)을 포기하고 .12.6 방식으로 돌아갑니다. | 매 프레임 불투명도 갱신과 추가 레이어 합성이 필요합니다. 프레임 지연과 전력·발열 부담이 늘 수 있어 권하지 않습니다. |

네 가지 모두 [알약 밑변](../app/src/main/java/com/mccal/folio/Spotlight.kt#L435-L439)과 [패널 윗변](../app/src/main/java/com/mccal/folio/Spotlight.kt#L522-L531)에 같은 이동량을 주는 .13.2의 스프링과 반동, 두 요소 사이 간격은 그대로 둡니다. ①은 .12.10의 물방울과 고정 선을 유지하면서 두께만 바꿉니다. 새 블러나 화면 캡처도 필요 없습니다. 각 안의 비용은 코드 구조에 따른 예상이며 배터리·발열·프레임 시간은 측정하지 않았습니다.

확인할 때는 같은 남색 배경에서 **F13의 작은 물방울은 보이고, F26의 흰 고리와 F27에서 사라지는 변화는 덜 눈에 띄는지**를 먼저 봅니다. 처음에 물방울이 너무 흐리면 고정 두께 3dp까지 비교할 수 있습니다. [뒤로 가기 미리보기](../app/src/main/java/com/mccal/folio/PredictiveBack.kt#L38-L46)와 닫기에서도 같은 조건을 지나므로 ①을 적용하면 이때 보이는 선도 함께 가늘어집니다. 이 보고서에서는 앱을 변경하지 않았습니다.

---

<details>
<summary>작업 요청 원문</summary>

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

</details>
