---
id: folio-widget-page-edit-ios
status: done
created: 2026-12-19
branch: liquid-floating-rail
---
# Widget page editing, iOS-style (large patch)

연우's direction, 2026-12-19: rework the widget page's editing to match
iOS, based on a screen recording he sent of an iPhone SE3 (not the Duo).
Everything is delegated: reviewing the reference behaviour, inferring the
details, selecting what to change, and implementing it. Light verification
only, as with recent tasks — related tests plus build/version checks, full
suite to CI.

The recording itself is not in the repo; the observed behaviour is
transcribed below. Treat this transcript as the reference. Where iOS
behaviour is well known and the transcript is silent, follow iOS. Where
Folio already matches, leave it alone and say so.

Current version is `27.b.8.12.58`. Bump to `27.b.8.12.59` for the first
landed stage (further stages bump the patch each time) and add CHANGELOG
Unreleased lines in the existing format (`<!-- beta 59 -->` markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). This is large: land it in shippable stages
with separate commits per stage, each stage leaving the app working. Set
this file's status to done in the final push; if a stage is deferred, say
which and why in the commit message instead of silently dropping it.

## Reference behaviour (from the recording)

The widget page is a vertically scrolling column of widgets (battery,
calendar, weather, maps, stocks in the recording).

**Entering edit mode.** Long-pressing a widget (or empty ground) enters
edit mode. Widgets jiggle. Each widget gains:

- a minus badge at its top-left corner,
- a resize handle at its bottom-right corner (a small curved grip),
- an edit/done pill at the top-right of the screen.

**Editing.** Dragging a widget reorders it; the others make room live.
Dragging the corner handle resizes the widget between its supported sizes,
snapping to the size grid. Tapping the minus badge asks first: a glass
card — "'지도' 위젯을 제거하겠습니까?" with the explanation that removing
the widget does not delete the app or its data — with two pills side by
side, 취소 and 제거 (red). Tapping empty ground or the done pill leaves
edit mode; badges and handles disappear.

**Widget long-press menu (outside edit mode).** Long-pressing a widget
opens a glass menu over it: 위젯 제거 (red, with minus icon), 홈 화면
편집 (enters edit mode), and a row of size choices (small / medium /
large glyphs, current size highlighted) that resize the widget in place.

**Empty-ground long-press menu.** Long-pressing empty ground opens a glass
menu: 위젯 추가, 사용자화, 배경화면 편집, 페이지 편집.

**Adding a widget.** 위젯 추가 opens a sheet over the page: a search pill
at top (위젯 검색), suggested widgets as cards (스마트 스택, 사진 추천,
캘린더 다음 예정 항목, 음악 최근 재생, 지도 제안…), then a scrolling
list of apps with icons (날씨, 스마트 스택, 건강, 나의 찾기, 단축어, 메모,
수면, 스크린 타임, 시계, 앰비언트 음악, 연락처, 음악, 제안…). Tapping an
app shows its widget variants as swipeable cards with page dots and a
caption (app name + widget name); choosing one adds it to the page.
Scrolling the sheet keeps the search pill pinned.

**Look.** Menus and the confirm card are frosted glass like the app menu
and remove alert already in Folio. Badges are small grey circles with a
minus. The resize grip is a subtle curved corner. Jiggle matches Home
edit mode.

## What to do

1. Audit Folio's current widget page against the reference: how edit mode
   is entered, what elements appear, how reorder/resize/remove work, how
   widgets are added, and the look of each piece. State the gaps you found
   in the first commit message.
2. Select the changes that close those gaps and implement them in stages.
   Likely stages: edit-mode entry and elements (badges, handles, done
   pill, jiggle); reorder and resize interactions; remove confirmation;
   long-press menus (widget and empty ground); add-widget sheet (search,
   suggestions, app list, variant picker). Reorder stages if the code
   says otherwise.
3. Reuse existing Folio pieces where they exist — glass menu/alert
   material, jiggle clock, press dim, remove-alert pill geometry — rather
   than inventing parallel ones. Android widget realities apply: sizes
   come from each provider's supported spans, and a widget that cannot
   resize does not show a handle or size row.
4. Record each design decision you had to infer (anything the transcript
   does not settle) in the commit message of its stage, so 연우 can
   reverse it from the record.

## Constraints

- `LauncherScreen.kt`: avoid touching it. If a stage truly needs it, keep
  the change to the smallest possible gate and say so in the commit
  message — that file has a history of ART VerifyError crashes from
  capture changes that CI cannot catch, so it gets a separate APK check
  before install.
- Do not break Home editing, folder editing, the tap dim, scroll-tap
  selection, diagonal-swipe arbitration, or the landscape settle
  retention from .12.58. Widget placement geometry values are 연우's
  measured numbers — do not retune them; this task is editing behaviour
  and UI, not geometry.
- State battery/heat/frame cost in the commit message for anything that
  adds recurring work (jiggle and glass already have known costs; new
  always-on work needs its own line).
- Verification scope: related tests only, plus APK build, version bump and
  commit split checks. No full suite, no full lint — CI runs those.
- Follow `tasks/CODING-RULES.md`.
