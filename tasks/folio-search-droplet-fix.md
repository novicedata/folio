---
id: folio-search-droplet-fix
status: todo
created: 2026-12-15
branch: liquid-floating-rail
---

# Folio search droplet: make the dot visible (fix)

## Goal

Make the search capsule's droplet VISIBLE on the owner's Fold. The drop already runs
— the cause is established, do NOT re-investigate it. Decide the best fix yourself
from the code, implement it, verify it, and open a PR against `liquid-floating-rail`.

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
- Current code: `app/src/main/java/com/mccal/folio/Spotlight.kt`, the capsule drop
  block (`fallFrac` / `growFrac`, around line 433). The fall spans progress .5 → 1.0;
  the growth spans only .75 → 1.0; the dot starts at scaleX .025 / scaleY .14 (~12dp).

## What to do

Use your own judgment. Read the drop block and the surrounding overlay code, and
choose the most efficient fix that makes the droplet visible as it falls — the way
the Duo's droplet reads: a small black droplet that is SEEN descending and
lengthening into the full capsule, landing together with the panel.

You may change the growth timing, the start size, the fall/growth split, or any
other part of the drop block that serves the goal. Do NOT redesign anything outside
the drop. Keep the fix minimal and focused on visibility.

## Requirements the fix must meet

- The droplet is visible from the first frames of the fall — not buried until it
  pops. A 12dp black dot on a dark background is not visible; the fix must address
  that, not just move the pop earlier.
- The capsule still lands exactly when the search window is fully open (progress 1.0),
  as the owner required.
- The fall stays slow and chewy (the Duo's fall takes ~233ms; .12.3's 100ms was too
  fast). Do not make it faster.
- The haptic on open stays.

## Version and CHANGELOG

- Bump `folioVersion` in `app/build.gradle.kts` to `27.b.8.12.5`.
- Add a CHANGELOG entry in the `27.b.8.12` section describing the fix.

## Do NOT touch

- `LauncherScreen.kt` (VerifyError risk).
- The glass path, the panel, the words inside, the keyboard, Home.
- Do NOT re-investigate the cause. Do NOT redesign the drop beyond what visibility
  needs.

## Verification (before opening the PR)

- Read the repo's release rules first (`tools/check-release-rules.sh`) and follow
  them. The version must be valid (each number 0..99) and monotonic vs 27.b.8.12.4.
- Confirm by reading the code that ONLY the drop block changed in `Spotlight.kt`
  (plus version + CHANGELOG). Confirm the braces balance and no other file changed.
- Open a pull request against `liquid-floating-rail`. Do NOT merge it.

## Acceptance criteria

- A PR against `liquid-floating-rail` containing ONLY the drop fix, the version bump
  to 27.b.8.12.5, and the CHANGELOG entry.
- The PR description states the cause in one line, the fix in a few lines (what you
  changed and why it makes the droplet visible), and how you verified it.
- No other files changed. No re-diagnosis in the PR.
