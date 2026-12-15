---
id: folio-search-droplet-fix
status: todo
created: 2026-12-15
branch: liquid-floating-rail
---

# Folio search droplet: make the dot visible (fix)

## Goal

Make the search capsule's droplet VISIBLE on the owner's Fold. The drop already runs
— the cause is established, do NOT re-investigate it. Apply the minimal fix below,
verify it, and open a PR against `liquid-floating-rail`. Do NOT change anything else.

## Cause (already established — do NOT re-diagnose)

Codex's own diagnosis (2026-12-15 08:59 KST, from the owner's .12.4 video):
- The drop IS running. Fold8 video: 0.963s first faint ~18px outline, 1.005s ~90px,
  1.021s ~200px, 1.129s final ~750px.
- The capsule is held at 2.5% of its final width until progress=.75, then widens fast.
  In that small interval the overlay fade and the black capsule tint overlap, so the
  tiny dot is nearly buried. By the time the outline is visible it is already
  widening fast, so the finished capsule looks like it suddenly pops in.
- Reduce Motion is ruled out (both switches OFF, confirmed by the owner; actual
  movement/expansion frames exist). The .12.4 transform is confirmed present in the
  deployed APK (not a stale build).
- Full diagnosis: `tasks/folio-search-droplet-diagnosis.md`.

## The fix (exact — apply this, do not redesign)

File: `app/src/main/java/com/mccal/folio/Spotlight.kt`, the capsule drop block
(currently `fallFrac` / `growFrac`, around line 433).

Current code:
```kotlin
val fallFrac = ((progress() - .5f) / .5f).coerceIn(0f, 1f)
val growFrac = ((progress() - .75f) / .25f).coerceIn(0f, 1f)
translationY = -dropPx * (1f - fallFrac)
scaleX = .025f + .975f * growFrac
scaleY = .14f + .86f * growFrac
```

Change ONLY the `growFrac` line so the growth spans the same progress range as the
fall (`.5 → 1.0`) instead of only the last quarter (`.75 → 1.0`):
```kotlin
val growFrac = ((progress() - .5f) / .5f).coerceIn(0f, 1f)
```

Why this is the fix: the capsule now stretches gradually over the whole fall
(~220ms) instead of staying a 12dp dot until .75f and then popping to full width in
~100ms. The droplet is seen descending AND lengthening at the same time, as in the
Duo. Do NOT change `fallFrac`, `dropPx`, the start scales (.025f / .14f), the
`transformOrigin`, the haptic, or anything else in the drop block.

Update the comment above the drop block to describe the new growth range (`.5 → 1.0`)
and remove the stale .12.3 visibility wording ("bottom 6dp clears the edge" — in
.12.4 the whole dot is on screen at .75f).

## Version and CHANGELOG

- Bump `folioVersion` in `app/build.gradle.kts` to `27.b.8.12.5`.
- Add a CHANGELOG entry in the `27.b.8.12` section describing the fix (dot now
  stretches over the whole fall instead of popping in the last quarter).

## Do NOT touch

- `LauncherScreen.kt` (VerifyError risk).
- The glass path, the panel, the words inside, the keyboard, Home.
- Do NOT re-investigate the cause. Do NOT redesign the drop. Do NOT change the
  fall range, the start scales, or the haptic.

## Verification (before opening the PR)

- Read the repo's release rules first (`tools/check-release-rules.sh`) and follow
  them. The version must be valid (each number 0..99) and monotonic vs 27.b.8.12.4.
- Confirm by reading the code that ONLY the `growFrac` line and the comment changed
  in `Spotlight.kt` (plus version + CHANGELOG). Confirm the braces balance and no
  other file changed.
- Open a pull request against `liquid-floating-rail`. Do NOT merge it.

## Acceptance criteria

- A PR against `liquid-floating-rail` containing ONLY: the `growFrac` gate change
  (`.75 → .5`), the comment update, the version bump to 27.b.8.12.5, and the
  CHANGELOG entry.
- The PR description states the cause in one line (dot held at 2.5% until .75f,
  then popped) and the fix in one line (growth now spans .5 → 1.0 with the fall).
- No other files changed. No re-diagnosis in the PR.
