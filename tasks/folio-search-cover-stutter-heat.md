---
id: folio-search-cover-stutter-heat
status: todo
created: 2026-12-15
branch: liquid-floating-rail
---

# Folio search open on cover: stutter and heat (diagnose + fix)

## Goal

Find why opening search on the COVER screen stutters and heats the phone, fix it, and
open a PR against `liquid-floating-rail`. Use your own judgment for both the cause
and the fix.

## Symptom (owner's words, 2026-12-15 10:24–10:26 KST)

- The droplet fix (27.b.8.12.5, PR #7) works well: the droplet is now visible.
- But when opening search on the COVER screen only, it stutters ("버벅이고") and the
  phone heats up ("발열이 생겨"). Inner portrait and landscape do not stutter.
- This is the search open, not the Library. The Library's own cover stutter is a
  separate known item.

## Context

- Device: Galaxy Z Fold8, SM-F971N, One UI 9, Android 17, 120Hz. Cover resolution
  1248×1972px (recorded).
- Current version: 27.b.8.12.5 (merge commit 2817b4eb), branch liquid-floating-rail.
- The search open animates, together: the capsule droplet (parent Box graphicsLayer,
  fall + growth driven by the shared overlay spring), the panel below it, the overlay
  fade, and the keyboard rising.
- What 27.b.8.12.5 (PR #7) changed in the droplet, vs .12.4:
  - Dot start 12dp → 24dp (`dotPx = 24.dp.toPx()`).
  - Growth now spans the whole fall (`growFrac = fallFrac * (.5f + .5f * fallFrac)`)
    instead of only the last quarter.
  - A white rim for contrast, drawn in a new `.drawWithContent` block after
    `drawContent()`: a `drawRoundRect` stroke (up to 8dp, white, alpha .65 fading to
    0 by progress .75). It redraws every frame while the search opens.
- The glass path is unchanged: the capsule's glass takes a single snapshot as before
  (do NOT fix the glass path — owner direction 2026-12-14).
- The overlay spring is `rememberSettlingProgress(..., MotionSpeed.spring(.86f,
  Spring.StiffnessMediumLow))` in `MainActivity.kt`.

## What to do

Diagnose first, then fix. Read the search-open path and find what is expensive on
cover specifically — the rim draw, the glass snapshot, the blur, the keyboard, the
spring, or something else. Do NOT guess from the comments; verify against the code
and, where possible, the actual rendering cost (what redraws per frame, what
allocates, what runs on the GPU vs the CPU).

Then implement the fix with your own judgment. Keep the droplet visible (the .12.5
fix must keep working — the dot must still be seen descending and lengthening), keep
the landing at progress 1.0 with the panel, keep the fall slow and chewy, keep the
haptic on open.

## Requirements

- Opening search on cover is smooth (no visible stutter) and does not heat the
  phone beyond what inner portrait/landscape do.
- The droplet stays visible and the search otherwise behaves exactly as 27.b.8.12.5.
- Do NOT make the fix cover-only by special-casing if a shared fix is possible;
  if the cause is genuinely cover-only, say so with evidence.

## Version and CHANGELOG

- Bump `folioVersion` in `app/build.gradle.kts` to `27.b.8.12.6`.
- Add a CHANGELOG entry in the `27.b.8.12` section describing the fix.

## Do NOT touch

- `LauncherScreen.kt` (VerifyError risk).
- The glass path, the panel, the words inside, the keyboard behavior, Home.
- Do NOT redesign the droplet beyond what the stutter/heat fix needs. Do NOT
  remove the white rim or shrink the dot just to save cost unless you can show it
  is the cause AND the droplet stays visible without it.

## Verification (before opening the PR)

- Read the repo's release rules first (`tools/check-release-rules.sh`) and follow
  them. The version must be valid (each number 0..99) and monotonic vs 27.b.8.12.5.
- Confirm by reading the code that ONLY the stutter/heat fix changed (plus version
  + CHANGELOG). Confirm the braces balance and no other file changed.
- Open a pull request against `liquid-floating-rail`. Do NOT merge it.

## Acceptance criteria

- A PR against `liquid-floating-rail` containing ONLY the stutter/heat fix, the
  version bump to 27.b.8.12.6, and the CHANGELOG entry.
- The PR description states the cause in a few lines (what was expensive on cover
  and why), the fix in a few lines (what you changed and why it removes the cost),
  and how you verified it.
- No other files changed.
