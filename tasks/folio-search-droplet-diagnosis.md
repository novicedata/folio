---
id: folio-search-droplet-diagnosis
status: todo
created: 2026-12-15
branch: liquid-floating-rail
---

# Folio search droplet: find why the drop does not apply (diagnosis ONLY)

## Goal

Find the CAUSE only. Do NOT change any code, do NOT fix anything, do NOT open a PR.
Report the mechanism with file:line evidence: why does the search capsule show NO
droplet animation at all on the owner's Fold, even though the code implements one?

## The symptom (owner's words, 2026-12-15 01:14 KST)

After updating to 27.b.8.12.4, the owner tested search on his Galaxy Z Fold8 (cover
screen) and said: "변함없어. 적용안된거같아." — "No change. Seems like it wasn't
applied." The capsule simply appears at full size; no droplet detaches from the top,
no small dot, no fall, no horizontal stretch. The search otherwise works (panel,
keyboard, Home all normal).

This is a NEW symptom. In 27.b.8.12.1 the owner DID see a drop on device (a small
rectangle growing into a big rectangle — wrong shape, but the motion was visible).
In 27.b.8.12.4 he sees no motion at all.

## Reference videos (permanent links, valid until 2026-12-17 01:18 KST)

- Duo reference (what the motion must look like): https://muse.ai/files/1427352083796715/1092063973895028/6u92fse3g93rp2lsik1ytfkc/3458d35db99d76afa6e3b26250a8226e10eac2ae937f77e7a8b729dadd2b6609.mp4
- Owner's 27.b.8.12.4 video (no visible change): https://muse.ai/files/1427352083796715/2596164020870706/7mkxmh34ovjy6jwv6s08ubsv/913e1ba4029ea6e1a9bd7d32566d30803d250101246b6202c623fb955d8487d2.mp4

## The required motion (owner's words)

- 2026-12-14 18:33 KST: "검은 알약만 위에서 물방울 처럼 내려오게 하는 그 애니메이션만
  넣고싶은거야 다른 요소는 지금 그대로가 좋아." — only the black capsule drops like
  a water droplet from above; everything else stays exactly as it is.
- 2026-12-14 21:27 KST: "화면 위에 검은 물방울(엄청 작음)이 물에서 떨어져나가는거 처럼
  한방울 뚝 하고 떨어져 내려오면서 물과 분리되는 동시에 가로로 길어지고 그대로 검색
  알약 넓이로 커지고 그러는데" — a very small black droplet at the top detaches
  with a "ttuk" and falls, and the moment it separates it lengthens horizontally and
  grows to the capsule's full width. The panel appears first, the capsule lands on it.
- 2026-12-14 23:58 KST: "유리 경로를 고칠 필요는 없어. 유리는 지금처럼 한장만 찍는거고
  그냥 그 이미지를 방울 모양으로 애니메이션 주는거만 구현할거야" — do NOT fix the
  glass path. The glass takes a single snapshot as it does now; animate THAT one
  image as a droplet.

## Current code (27.b.8.12.4, remote head a6aecd00, branch liquid-floating-rail)

File: `app/src/main/java/com/mccal/folio/Spotlight.kt`

- `SpotlightOverlay` receives `progress: () -> Float` from `MainActivity.kt` — the
  shared overlay spring `rememberSettlingProgress(..., MotionSpeed.spring(.86f,
  Spring.StiffnessMediumLow))`. The outer Box fades with `alpha = progress()`; the
  inner Box lifts `translationY = -24.dp * (1f - p)` and scales `.96f + .04f * p`.
- The capsule Row is wrapped in a parent `Box(Modifier.fillMaxWidth().height(88.dp))`.
  The drop `graphicsLayer` sits on the PARENT Box, so the Box's layer holds the
  capsule's full rendering (glass snapshot + tint + words + mic) and transforms it as
  one image. The Row itself has no drop `graphicsLayer`; it keeps `pillSurface`,
  `clip(pillShape)`, `clickable`, `padding`.
- The drop splits into two motions (27.b.8.12.4):
  - `fallFrac = ((progress() - .5f) / .5f).coerceIn(0f, 1f)` drives
    `translationY = -dropPx * (1f - fallFrac)` — the droplet descends over the
    overlay's second half.
  - `growFrac = ((progress() - .75f) / .25f).coerceIn(0f, 1f)` drives
    `scaleX = .025f + .975f * growFrac` and `scaleY = .14f + .86f * growFrac` — the
    droplet stays a ~12dp dot while falling and only stretches into the full capsule
    as it lands.
  - `dropPx = pillTop` (no +13dp). `transformOrigin = TransformOrigin(.5f, 0f)`.
  - Reduce Motion (`still`) skips the drop transform.
- A `LaunchedEffect(active)` fires `HapticFeedbackType.LongPress` once when search opens.
- `LauncherScreen.kt` is untouched. The panel, words, keyboard and Home are untouched
  by the drop change.

## History (what was tried, what the device showed)

- .94: capsule Row `translationY` + uniform 0.85→1.0 scale on the shared spring.
  Device: no fall visible.
- .95/.96: text-only rolling (the words rolled down). Device: the text roll WAS
  visible. This is the key clue — an inner child Box's animation shows on device,
  but the capsule Row's own drop never has.
- .97: capsule drop restored, separate `Animatable`, 600ms, from above the screen.
  Device: still no droplet.
- .98: 250ms, scaleX 0.76→1.0 only. Device: capsule popped in full-size, no
  intermediate frames. Owner: "아이 똑같잖아.. 아예 변한게 없는데."
- .99: tiny dot start (scaleX .08, scaleY .3, 350ms), `dropPx = pillTop + 88dp + 24dp`
  (fully off-screen start). Device: only the text/mic moved, capsule stayed full-width.
  Owner: "계속 검색이랑 마이크 아이콘만 적용된다고!!!"
- .12.0 (5f0fc8ed): start moved to half-visible at the top edge
  (`dropPx = pillTop + 13dp`, 250ms). Device: capsule already ~800px wide at first
  appearance, no dot. Owner: "안된다고 제발....... 하 그냥 코덱스한테 넘겨."
- Codex diagnosis (PR #6, 7d722b94, DO NOT merge): Backdrop 2.0.1 draws the tint
  BEFORE `drawContent()`, so a drop `graphicsLayer` placed after `pillSurface` only
  moved the text/mic inside a static full-width capsule. Codex moved the drop into
  the surface layer (`drawBackdrop` `layerBlock` + flat-path `graphicsLayer`).
  INDEPENDENT VERIFICATION FAIL (2026-12-14 23:54 KST): the compiled Backdrop 2.0.1
  bytecode shows `layerBlock` is only used for inverse backdrop SAMPLING
  (1/scaleX, 1/scaleY), never as a forward transform on the visible layer; the tint
  is still painted untransformed. The Fold uses the glass path, so on device the
  capsule would still appear full-width. PR #6 must NOT be merged as-is.
- .12.1 (e38cbc3c, Selena, NOT the PR #6 .12.1): parent-Box approach — the drop
  `graphicsLayer` moved from the Row to a parent Box wrapping it, so the Box's layer
  holds the whole capsule rendering as one image. Drop gated on `progress() >= .75f`,
  250ms tween, start scaleX .08 / scaleY .3. INDEPENDENT VERIFICATION PASS
  (2026-12-15 00:04 KST). Device: the whole capsule DID move (small capsule growing
  into a big one was visible). Owner's feedback (00:20 KST): (1) "not a dot — just a
  small rectangle growing into a big rectangle," (2) "the pill and the search window
  fully appear at different times — in the Duo the timing is the same," (3) "add a
  strong short haptic when opening search."
- .12.2 (3557100e): dot start scaleX .025 / scaleY .14 (~12dp circle), drop driven
  by parent progress ((progress-.75)/.25, lands at progress 1.0), LongPress haptic.
  INDEPENDENT VERIFICATION FAIL (00:30 KST): the 12dp dot was never seen — `dropPx =
  pillTop + 13dp` (kept from .12.1's 26dp dot) put its bottom 6.8dp above the top edge
  at the .75f gate, so it first appeared already ~40dp wide.
- .12.3 (51f57667): `dropPx = pillTop`, dot's top on the top edge, bottom 6.3dp
  clears the edge at .75f. INDEPENDENT VERIFICATION PASS (00:33 KST). Device
  (00:52 KST): (1) "Mine is too fast. It comes down very quickly. The Duo is smooth
  and chewy." — measured: .12.3 drop 6 frames at 60fps = 100ms, Duo fall 7 frames
  at 30fps = 233ms. (2) "The search window still settles before the pill."
- .12.4 (a6aecd00): fall/grow split (fall .5→1.0, growth .75→1.0).
  INDEPENDENT VERIFICATION PASS (01:01 KST, all 9 items). Device (01:14 KST):
  NO CHANGE AT ALL. The capsule appears at full size with no droplet motion.

## What to investigate (diagnosis only)

Do NOT guess from the code comments — verify each claim against the actual code,
the call sites, and the compiled behavior where possible. Do NOT change any file.

1. Is the .12.4 drop code actually reached on the owner's device? Trace the exact
   path: does `SpotlightOverlay` receive the same `progress` lambda that drives the
   overlay, is the parent Box's `graphicsLayer` block executed, and do `fallFrac` /
   `growFrac` actually change over the open animation? Look for anything that could
   make the drop a no-op: a `still` (Reduce Motion) flag stuck on, the `graphicsLayer`
   block early-returning, `progress()` returning a constant, or the Box being
   recomposed in a way that resets the transform.
2. Is the drop perhaps running but INVISIBLE for a geometric reason? Recompute the
   dot's on-screen position at every progress value from the actual `pillTop`
   (cover vs inner), `dropPx`, the parent lift (24dp), and the fall/grow split.
   Check whether the capsule is fully off-screen, fully opaque from the first frame,
   or clipped by an ancestor (`FoldAvoidingBox`, the inner Box, the Column) during
   the fall. The .99/.12.0/.12.2 history shows off-screen starts hiding the dot —
   check whether .12.4 reintroduced one.
3. Is the parent-Box layer itself the problem? The .12.1 device video PROVED the
   parent-Box layer moves the whole capsule (small→big was visible). What changed
   between .12.1 and .12.4 that could have broken that? Compare the .12.1 drop block
   (e38cbc3c) with the .12.4 block (a6aecd00) line by line: the gate, the fraction
   mapping, the `graphicsLayer` placement, and anything else in `Spotlight.kt` that
   moved. Do NOT assume the split is innocent — check it.
4. Could the installed build be stale? Check whether anything in the repo (version
   code, `folioVersion`, CHANGELOG, CI) suggests the owner's device may not actually
   be running a6aecd00 / 27.b.8.12.4. Do NOT assert this without evidence — look for
   a concrete signal.
5. Rank the candidate causes by likelihood, with the file:line evidence for each,
   and state what single device-side observation would confirm or kill the top
   candidate (e.g. a specific frame to capture, a value to read). Do NOT propose a
   fix, do NOT write code, do NOT open a PR.

## Files to touch

- NONE. Read-only diagnosis. Do not modify any file.

## Do NOT touch

- `LauncherScreen.kt` (VerifyError risk — see repo history).
- Any file outside reading. No commits, no branches, no PRs.

## Constraints

- Diagnosis only. A fix comes later, decided by the owner after reading your report.
- Do NOT re-explain the requirement in both places; this file is the single source.
- Do NOT guess a mechanism without code/trace/measurement evidence. If you cannot
  establish a cause, say so and name what evidence is missing.
- The owner reads this on his phone. Keep the report short, plain, and conclusive:
  the cause, the evidence, and the one check that would confirm it.

## Acceptance criteria

- A report (as a reply, not a code change) naming the single most likely cause of
  "no droplet motion at all on device in 27.b.8.12.4", with file:line evidence.
- Each candidate cause ranked, with what would confirm or kill it.
- Explicitly states what you verified and what you could NOT verify.
