---
id: folio-claude-icon
status: blocked
created: 2026-12-14
branch: liquid-floating-rail
---
# Claude app icon renders inset with a dark rim

## Goal

The Claude app icon must fill its squircle tile edge-to-edge like every other app (Canva, next to it, does), with the baked glass light visible. Right now it sits small inside its tile with a dark rim around the orange, and two fix attempts (.90, .91) both left it unchanged. Find the actual cause from evidence and fix it.

## Evidence (measured, not guessed)

- Home-screen captures (owner's Galaxy Z Fold8, 1248x1933 screenshots): Claude tile bottom-left. Measured on a horizontal line through the tile middle (y≈1630): the orange spans x≈86–239, width **150px**; the tile itself spans x≈55–315, width ~260px. So the orange is **~58% of the tile width**. Canva, the neighbouring tile in the same captures, fills its squircle edge-to-edge with a clean bright rim.
- .90 (commit 368164cb) raised the legacy-icon `fillTile` alpha threshold 8→128. After installing .90 the orange measured **153px** — identical within noise. Conclusion from that measurement: the legacy branch never runs for Claude, so its icon is not a legacy drawable.
- .91 (commit 4829cfc3) ran the adaptive branch's composited bitmap through `fillTile(bitmap, 128)`. After installing .91 the owner reports the icon **still looks the same** (no new capture). So the adaptive `fillTile` also did not move it.
- **Version mismatch — the key new fact (2026-12-14 16:00): the owner checked the installed Claude app on the Fold: version `1.261211.51` (Dec 11, 2026 build). The APK Codex inspected was `1.260721.20` (Jul 21, 2026 build). Those are different versions, and a Material 3 Expressive redesign rolled out between them (Nov 2026). The icon structure may have changed. Inspect the `1.261211.51` APK, not `1.260721.20`.**
- Do not re-apply .90 or .91. Both are already in the tree and both demonstrably did nothing for this icon. The cause is something neither of them touched.

## Investigation so far (Codex, PR #2 / PR #3, blocked, no code change)

- Render path: `SharedHomeGrid` → `AppTile` → `AppIcon` → `AppEntry.icon`. For a fresh icon, `LauncherModel.activityEntry()` reads `LauncherActivityInfo.getBadgedIcon(0)`; Claude has no `IconSubstitution` entry. `LiveIcons` handles calendar and clock apps. A custom picture or icon pack can supply a different bitmap in `AppIcon`. The in-memory cache starts empty, the disk fingerprint includes Folio's version code, and `SavedIcons.read()` returns null before decoding the PNG when its first integer differs from `FORMAT`.
- APK `1.260721.20` (`aapt2 dump xmltree`): both launcher resources inflate as `AdaptiveIconDrawable` with the same `VectorDrawable` layers. The background covers the complete 108×108 viewport with an orange gradient `#ffdc6038` → `#ffd97757`, both stops alpha 255. The foreground is the star: an ~80×80 path scaled by 0.66, occupying ~49% of the layer on either axis before Android's adaptive-icon overscan.
- With those layers, .91's composited bitmap has alpha 255 to all four edges, so `fillTile(bitmap, 128)` returns it unchanged — the orange already fills the stock background. Those resources explain the .91 no-op but **cannot** account for the ~58% orange span on the Fold. There was no attached Android device to inspect `getBadgedIcon(0)` or which bitmap `AppIcon` actually selected on that phone.
- Blocked pending the installed Claude APK from the affected Fold or a runtime capture of the selected icon source, drawable class, and layer bounds and alpha on that device. **The version finding above (installed `1.261211.51` vs inspected `1.260721.20`) is the first lead that may resolve the block: re-inspect against the installed version before asking for device evidence.**

### December APK comparison

- The public release index for `com.anthropic.claude` lists the signed base APK `1.261211.19` (version code `26121119`). Its APK signature matches the July build's signing certificate. The archive does not list the Fold's `1.261211.51` build. [APK archive and release index](https://github.com/wyrtensi/wystore-library/releases/tag/com.anthropic.claude-library)
- In `1.261211.19`, both launcher resources declare an adaptive icon and now both include a monochrome layer. The XML for the color layers, including their referenced gradients, matches July after normalizing resource IDs. The background still covers the entire 108 × 108 viewport with an opaque orange gradient. The star still occupies about 49% of the layer before adaptive icon overscan. Folio's current bake draws the background and foreground, so its alpha crop leaves the color bitmap unchanged for this build.
- The Fold's exact APK is still needed to check its resource configuration. The public app store and APK mirror requests returned HTTP 403 from the Cloud environment, and Android Debug Bridge listed no attached phone. A capture from the Fold showing the icon source, drawable class, and layer bounds and alpha would also resolve the evidence gap.

## Requirements

- Determine, from the code and (if needed) the actual Claude drawable, why the icon renders inset. Do not guess a mechanism and build it — pin the cause first. Useful checks, in order:
  1. **Inspect the installed version's APK first: `com.anthropic.claude` version `1.261211.51` (the version on the owner's Fold), not `1.260721.20`.** Compare its launcher resources against the `1.260721.20` analysis in "Investigation so far" above: does its adaptive background still cover the full 108×108 viewport opaque, or is it transparent / inset / a different shape? What are the foreground bounds? If the `1.261211.51` icon differs from `1.260721.20`, that difference is the prime suspect for the ~58% orange span.
  2. Trace the render path from the home grid to `launcherIcon` and confirm that function is what draws the Claude tile. If the tile comes from another path (a different cache, `IconSubstitution`, `LiveIcons`, an in-memory cache), say so and fix that path.
  3. Determine the real structure of the Claude drawable (`com.anthropic.claude`): its runtime class, and for an adaptive icon whether the background is opaque or transparent and how large the foreground artwork is relative to the layer. A diagnostic log line or an APK inspection both count as evidence; a guess does not.
  4. Explain why .91's adaptive `fillTile` was a no-op for this icon. The hypothesis from the `1.260721.20` analysis: `fillTile` returns the bitmap unchanged when the visible bounding box is already the full canvas — if Claude's background is an opaque colour filling the canvas, the bounding box is full-canvas and the inset foreground is never scaled. Test that hypothesis against the **installed version's** actual background alpha before building anything else. If the installed version's background is NOT opaque full-bleed, the hypothesis is wrong for this device and the fix follows from whatever the installed icon actually looks like.
- Implement the fix that follows from the pinned cause, so the Claude tile fills its squircle edge-to-edge with the glass light visible, matching Canva.
- A normal adaptive icon with an opaque full-bleed background (Canva, Instagram, YouTube) must render exactly as it does now. A legacy icon must render exactly as it does now. Do not change the squircle clip, the glass-light bake, the grid, the badges, or any other icon's appearance to fix this one.
- Bump the patch version to `27.b.8.11.92` in `app/build.gradle.kts` and add a CHANGELOG entry in the existing format. If the fix changes how `launcherIcon` draws icons, bump `SavedIcons.FORMAT` (currently 13) so saved icons are redrawn — and confirm from `SavedIcons.read()` that a FORMAT mismatch discards the saved icon.

## Files to touch

- `app/src/main/java/com/mccal/folio/LauncherModel.kt` — `launcherIcon()`, `fillTile()`, and whatever the pinned cause points to.
- `app/src/main/java/com/mccal/folio/SavedIcons.kt` — `FORMAT`, only if the fix changes how icons are drawn.
- `app/build.gradle.kts` — version `27.b.8.11.92`.
- `CHANGELOG.md` — new entry, existing format (`<!-- beta 92 -->`).
- Any other file the pinned cause actually implicates (icon loading/caching path). Name it in the commit message if you add one.

## Do NOT touch

- `app/src/main/java/com/mccal/folio/LauncherScreen.kt` — it holds a giant lambda (~120 captures); changing its captures can produce an ART VerifyError at runtime that JVM unit tests cannot catch. If the fix needs it, stop and mark this task `status: blocked` with the reason instead.

## Constraints

- Never guess an API signature. Open the actual receiver type and its call sites first.
- Implement exactly what this task says — no extra refactors, no drive-by cleanups.
- Run the relevant unit tests and lint; report exact failure lines if anything fails. Do not diagnose by guessing.
- Commit to `liquid-floating-rail` with message `27.b.8.11.92: <what changed>`, and in the same push set this file's frontmatter `status: done` (or `status: blocked` with the reason if you stopped).

## Acceptance criteria

- [ ] The cause is pinned from evidence (render path traced, Claude drawable structure determined) and stated in the commit message or the task file — not a guessed mechanism.
- [ ] The Claude tile fills its squircle edge-to-edge with the glass light visible, matching Canva. (The owner confirms on device; a unit test that pins the new behaviour counts as supporting evidence.)
- [ ] Normal adaptive icons (Canva, Instagram, YouTube) and legacy icons render unchanged.
- [ ] `LauncherScreen.kt` untouched.
- [ ] Version is `27.b.8.11.92`, CHANGELOG entry present, `SavedIcons.FORMAT` bumped iff the draw changed.
- [ ] Unit tests and lint pass.

## Notes for the coding agent

- The two captures are not in this repo (owner's files). The measurements above are the evidence to work from: orange ~150px of a ~260px tile, ~58%, dark rim around the orange, Canva full-bleed in the same screenshots.
- Prior art in the same function: `IconSubstitution.icon` already crops soft shadow halos at `fillTile(raw, 128)` for the iOS substitute tiles, and the legacy branch uses 128 since .90. The .90/.91 history is in `CHANGELOG.md` (beta 90, beta 91 entries) and in the code comments above `launcherIcon` — read them before assuming anything about this icon.
- **Do not merge PR #2 or PR #3.** Both are record-only (same commit 73f27af0, task file only, status blocked) and must stay unmerged; the owner retracted the merge tap. This task file on `liquid-floating-rail` is the live spec — work from here.
- If the cause turns out to be caching rather than drawing (the new code never runs for this icon), the fix is in the loading path, not in `launcherIcon` — follow the evidence.
- If anything in this spec is ambiguous or contradicts the code, stop and say so in the task file / commit message instead of guessing.
