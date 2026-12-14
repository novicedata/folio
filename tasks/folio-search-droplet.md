---
id: folio-search-droplet
status: done
created: 2026-12-14
branch: liquid-floating-rail
---

# Goal

Find WHY the search capsule's water-droplet drop animation never shows on the device, and fix it. This is a diagnosis task first, a fix second. Do NOT just change the animation numbers again — six builds (.94 through .12.0) already tried different numbers and none of them showed the droplet on the device. Find the mechanism that prevents the drop from rendering, prove it, then fix that mechanism.

# The target motion (the owner's words)

The search capsule must drop exactly like the iPhone Duo's search in the reference video: a VERY SMALL black droplet at the top of the screen detaches with a "ttuk" and falls, and the moment it separates it lengthens horizontally and grows to the capsule's full width, landing as the black search capsule ("검색 또는 물어보기") at the top. The frosted panel with recommended apps appears first; the capsule lands on top of it. Nothing else changes: the panel, the words inside the capsule, the keyboard and Home stay exactly as they are.

# Reference videos — WATCH THESE FIRST

Download both immediately; the links expire 60 minutes after upload (2026-12-14 ~22:22 KST). If a link is dead, fall back to the frame measurements below — they are the quantitative record of the same motion.

- Duo reference (the target motion, 4.7s, compressed to 720p): https://tmpfiles.org/wkAQCjYTJw25/duo-ref-small.mp4
- Folio 27.b.8.12.0 on the owner's Fold (the failure, 2.7s): https://tmpfiles.org/wMArCMY85R3G/5dd326420c2677e9fef1daf7b8eed12638d559289c4c67cf76dc2c06fe923535.mp4

Duo frame measurements (30fps extraction of the reference, pixel-scanned):
- f_019: droplet confined to the top strip — a tiny dot at the top edge (no dark pixels in the center band at y=100-200; only a small blob at y=60).
- f_020: droplet width 431 vs f_022 landed capsule 652 (0-1000 coords) = 0.66x mid-fall.
- f_022: the full capsule landed.
- The Duo's fall is ~100-200ms by frame count (f_019 to f_022 = 3 frames at 30fps).
- Earlier 15fps measurement: mid-fall blob 0.76x landed width, height nearly constant, top moves down ~36px.

# What the owner sees (the failure, confirmed by frame extraction)

On the device, when search opens, the capsule just appears at its final position at full size. The owner says "only the search text and mic icon ever apply" — no droplet, no drop, no growth is ever visible. This has been true for every build since the drop was introduced.

Latest evidence, 27.b.8.12.0 video at 30fps (1080x1708):
- h_005 (t~0.13s): home screen, search not yet open.
- h_008 (t~0.23s): search opening; the capsule area already shows a large translucent dark shape spanning ~800px of the 1080px width — NOT a tiny dot. The panel below is fading in.
- h_012 (t~0.37s): capsule settled at final position, full-width black capsule with "검색" text and mic icon.

So even in .12.0 the capsule is already wide the moment it first becomes visible. The tiny-dot phase is never seen.

# History (so you do not repeat it)

- .94: first drop. Capsule Row with translationY + uniform scale 0.85->1.0, driven by the shared overlay spring. Owner: only the words inside rolled down; the droplet did not show.
- .95/.96: the words' roll was mistaken for the request and the drop was removed; .95/.96 animate only the text (32dp slide). Owner confirmed the text roll WAS visible on device. The text roll uses the same Animatable + LaunchedEffect pattern as the capsule drop. This is the key clue: the animation mechanism works for the text (a child Box inside the capsule Row) but has NEVER worked for the capsule Row itself.
- .97: drop restored as a separate Animatable, 600ms, uniform scale 0.85->1.0. Owner: still no droplet.
- .98: drop 250ms, scaleX 0.76->1.0 (from the Duo's mid-fall 0.76x measurement), scaleY fixed. Owner's video: capsule pops in at full size, no mid-drop frames. The 0.76 start was already nearly full width — there was no tiny-dot phase.
- .99: tiny dot start (scaleX 0.08, scaleY 0.3), 350ms, dropPx = pillTop + 88dp + 24dp (fully off-screen start). Owner: still nothing. Root cause found from the .99 video (30fps): the capsule DID fall, but the tiny-dot phase was hidden off-screen — by the time it descended into view it was already 94% wide (one frame after first appearing).
- .12.0 (current head, 5f0fc8ed): dropPx reduced to pillTop + 13dp so the tiny dot starts half-visible at the top edge (dot spans y=-13dp to +13.4dp from frame 1), duration 250ms. Owner: STILL does not work — h_008 above shows the capsule already wide when it first appears. So the off-screen start was NOT the (only) cause.

# Current code (27.b.8.12.0, commit 5f0fc8ed)

File: `app/src/main/java/com/mccal/folio/Spotlight.kt`, in `SpotlightContent` (the capsule Row, around line 400-430):

```kotlin
val still = LocalReduceMotion.current
val dropPx = with(LocalDensity.current) { (pillTop + 13.dp).toPx() }
val dropAnim = remember { Animatable(0f) }
LaunchedEffect(active) {
    if (active) dropAnim.animateTo(1f, tween(durationMillis = 250, easing = FastOutSlowInEasing))
    else dropAnim.snapTo(0f)
}
Row(Modifier.fillMaxWidth().height(88.dp).then(pillSurface).clip(pillShape)
    .graphicsLayer {
        if (still) return@graphicsLayer
        translationY = -dropPx * (1f - dropAnim.value)
        scaleX = .08f + .92f * dropAnim.value
        scaleY = .3f + .7f * dropAnim.value
        transformOrigin = TransformOrigin(.5f, 0f)
    }
    .clickable(...) { fieldScope.launch { raiseKeyboard() } }
    .padding(start = FolioSpace.XXL.dp, end = FolioSpace.SMALL.dp),
    verticalAlignment = Alignment.CenterVertically) {
    // Text "검색" (BasicTextField) + mic icon / clear button
}
```

- `pillSurface` is `Modifier.drawBackdrop(...)` from `com.kyant.backdrop` (glass) or a flat black background when glass is unavailable.
- `pillTop` is 14dp on inner screens, `maxOf(24.dp, cutoutFloor + 8.dp)` on the cover screen.
- The capsule Row sits inside: inner Column (weight(1f), top padding = pillTop) -> outer Column (fillMaxSize, imeAnimationTarget insets) -> `FoldAvoidingBox` (TopCenter) -> inner Box in `SpotlightOverlay` (shared-spring `progress()` graphicsLayer: alpha fade, translationY -24dp lift, scale 0.96->1.0) -> outer Box (alpha = progress()).
- `SpotlightOverlay(visible, progress, ...)` is called from `MainActivity.kt:671` with `spotlightProgress`, a `rememberSettlingProgress` spring (0->1 when visible). `SpotlightContent` receives only `active: Boolean` (= visible).
- The text roll (.96) that DID work on device animated a child Box inside this same Row with the same Animatable + LaunchedEffect(active) pattern. The capsule Row's own graphicsLayer has never shown an animation on device.

# Requirements

1. Diagnose WHY the capsule Row's drop animation never renders on device. Consider and rule in/out with code evidence (do not guess): whether `dropAnim`/`LaunchedEffect(active)` runs at all when the overlay opens; whether the Row's `graphicsLayer` transform (translationY/scaleX/scaleY) is applied or overridden by the modifier chain (`fillMaxWidth` + `then(pillSurface)`/`drawBackdrop` + `clip(pillShape)` + `graphicsLayer` + `clickable`); whether the parent overlay's `progress()` fade/lift hides or swallows the drop; whether `SpotlightContent` is recomposed/recreated in a way that resets or skips the Animatable; whether the capsule the owner sees is this Row at all. Read the actual code — `Spotlight.kt` (SpotlightOverlay, SpotlightContent, the capsule Row), `MainActivity.kt` (spotlightProgress, the SpotlightOverlay call site), `FoldAvoidance.kt` (FoldAvoidingBox), and the `drawBackdrop` library behavior — before concluding.
2. Fix the root cause you find, so the droplet is visible on device: a tiny black dot at the top edge that falls a short way and stretches horizontally to the full capsule width as it lands, over ~200-350ms. Keep the Duo's shape: start tiny, grow horizontally to full width, land at pillTop.
3. Change ONLY the capsule's drop. Do not touch the panel, the words inside, the keyboard, Home, or any other element. Do not change the capsule's final size, position, or appearance.
4. If the fix requires driving the drop from the shared `progress()` spring instead of a separate Animatable, that is acceptable — but only if your diagnosis shows the separate Animatable is the problem. Say so in the code comment and in your report.
5. Bump the version and CHANGELOG per the repo's release rules (read `tools/check-release-rules.sh` and `tasks/CODING-RULES.md`). The current version is 27.b.8.12.0; the versionCode rule requires each number 0-99, so the next build is 27.b.8.12.1.

# Files to touch

- `app/src/main/java/com/mccal/folio/Spotlight.kt` (the capsule drop; and `MainActivity.kt` only if the diagnosis requires passing `progress` into `SpotlightContent`)
- `app/build.gradle.kts` (version bump)
- `CHANGELOG.md` (entry describing the root cause found and the fix)

# Do NOT touch

- `LauncherScreen.kt` (VerifyError-sensitive; do not touch under any circumstance — see `tasks/CODING-RULES.md`).
- The panel, the words inside the capsule, the keyboard, Home, the dock, the grid, the rail, badges, icons, frost, or any other element.
- `tasks/CODING-RULES.md`, `tasks/README.md`, other task files.

# Constraints

- Read `tasks/CODING-RULES.md` and follow it (including the folio_ci_preflight skill it names, the release-rules check, and the no-guessing rule: do not state a mechanism as fact without code/trace/measurement behind it).
- No live CI monitoring. Push the fix; the owner checks on device. If CI fails, the owner will report it and the failure log will be read then.
- Keep the local tree clean after push (fetch + reset to the new remote head; `git status --porcelain` empty).
- The owner's device is a Galaxy Z Fold8 (SM-F971N, One UI 9, Android 17, 120Hz). The search opens on the inner screen in these videos (pillTop 14dp). Do not assume a different posture.

# Acceptance criteria

- [ ] The diagnosis is stated in the code comment and the CHANGELOG entry: the specific mechanism that prevented the drop from rendering, with file:line evidence.
- [ ] The capsule drop is implemented so the tiny droplet is visible from the first frame on device: a small black dot at the top edge that falls and stretches horizontally to the full capsule width, landing at pillTop.
- [ ] Only the capsule's drop changed (diff shows no panel/words/keyboard/Home changes).
- [ ] Version bumped to 27.b.8.12.1 with a matching CHANGELOG entry; release-rules local check passes except the standing REL-13/REL-14b exceptions.
- [ ] `LauncherScreen.kt` untouched.
- [ ] Pushed to branch `liquid-floating-rail`; local tree clean at the new head.
- [ ] Status in this file's frontmatter updated to `done` (or `blocked` with the reason if the cause cannot be determined from code alone).

# Notes

- The owner has been patient through six failed builds on this one animation. Do not burn another build on a value tweak. If the code cannot establish the cause, say `blocked` with exactly what device evidence is needed (e.g. a specific log, a specific on-device test) instead of pushing a guess.
- The text roll (.96) working on device while the capsule drop never does is the strongest lead. Explain it.
- The `.99` video's "94% wide one frame after appearing" and the `.12.0` video's "already ~800px wide at first appearance" are both consistent with the drop's scale not being applied at all, or the Animatable jumping straight to 1. Verify against the code.

# Diagnosis and verification

- `MainActivity.kt:671` opens the same `SpotlightOverlay` that contains the search field and mic. The overlay retains its content while open, and `FoldAvoidance.kt:124` applies hinge padding without changing the animation state.
- In beta 0, `Spotlight.kt:414–420` placed the drop layer inside the capsule surface. Backdrop 2.0.1 paints the tint before drawing the content beneath that layer (`DrawBackdropModifier.kt:316–325`). The words' roll in .96 used that inner position deliberately. This explains how the content could animate against a full-width capsule while the tween was running.
- The overlay's 24dp starting lift put the top-edge dot's bottom about 11dp above the window. The fix applies the existing tween to the outer surface and holds the starting pose until enough of the dot clears the top edge. The results panel keeps its own fade and lift.
- In local frame probes, the old Backdrop tint stayed 470px wide and the outer transform reduced it to 38px. On a simulated inner screen, the first visible dot measured 36px and the landed capsule measured 470px. The video downloads returned HTTP 403, so the device comparison used the frame measurements in this task. The Fold8 still needs the owner's verification.
