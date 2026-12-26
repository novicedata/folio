---
id: folio-widget-menu-unify
status: done
created: 2026-12-22
branch: liquid-floating-rail
---
# Widget context menu: unify home menu to the widget-page menu

Reference video: `tasks/reference/widget-edit-home-vs-widgetpage.mp4.b64`
(base64 text; decode and view the frames yourself).

User instruction verbatim (2026-12-22):

> 영상보면 위젯페이지의 위젯과 홈페이지의 위젯 편집창이 달라.
> 1. 홈페이지 위젯 편집창도 위젯창 편집창과 같게 수정
> 2. 위젯 편집 내용은 기존 위젯페이지 위젯편집창에 + 위젯 편집 넣어줘

User correction verbatim:

> 그게아니라 위젯페이지 편집창을 기준으로 똑같이 하라고.. 그게 ios니까..

User clarification verbatim:

> 애초에 보이는거만 같은게 아니라 위젯페이지 위젯편집창 시스템을 홈페이지 위젯에 넣으면대 기존건 없애고 대신 거기다 위젯페이지, 홈페이지 모두 위젯 편집 목록도 추가해서

## Goal

The widget long-press menu on the home page and the widget long-press menu
on the widget page (Today view) currently differ. This is not about making
them merely look the same: put the widget-page widget menu system itself
onto home-page widgets and remove the existing home widget menu system.
The widget-page menu is the iOS-style one. Add a "위젯 편집" (Edit Widget)
row to that system so it appears on both the widget page and the home page.

In the reference video, the home menu shows a "위젯 편집" row at the top
that the widget-page menu lacks; the widget-page menu rows are
크기 / 위젯 교체 / 스택 만들기 / 홈 화면 편집 / 더 보기 / 위젯 제거.
After this change both menus must be identical in design and rows, including
the Edit Widget row, and Edit Widget must actually open the widget's edit
surface from both places.

## Constraints

- Prefer one shared menu component used by both surfaces over two aligned
  copies.
- Resource budget: no added expensive blur or per-frame work; heat/stutter
  trade-offs are not acceptable. If something cannot fit the budget, say so
  in the commit message instead of silently dropping or shipping the
  expensive version.
- `LauncherScreen.kt` is effectively no-touch (giant capture lambda,
  ART VerifyError risk). Avoid it; if unavoidable, add no new captures and
  state the contact in your report.
- New user-facing strings need Korean + Chinese translations in the same
  push. Reuse existing strings where they exist.
- Grep the test suite for expectations about either menu (row counts, row
  labels, source-string assertions) and update stale expectations in the
  same push.
- No raw hex colours in screen code; use design tokens / white-black alpha.
- Bump the patch version (next after 27.b.8.13.8) and add a CHANGELOG
  Unreleased line ending with the `<!-- beta N -->` tag.
- No local build or tests; CI is the gate. Limit your own checks to related
  tests by reading, version, and commit split.
- Commit and push directly to liquid-floating-rail. Do not open a pull
  request. After pushing, fetch and reset --hard FETCH_HEAD, and report the
  new head, version, what differed between the two menus, how they were
  unified, where the Edit Widget row went, any LauncherScreen contact, and
  that git status --porcelain is empty (the reference .b64 file may remain
  untracked; that is expected).
