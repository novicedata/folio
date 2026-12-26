---
id: folio-library-category-balance
status: done
created: 2026-12-21
branch: liquid-floating-rail
---
# App Library category counts are wildly uneven — find options first

연우's direction, 2026-12-21: 지금 있는 보관함 앱의 9개 카테고리가
개수가 너무 제각각이야 어떤건 0개고 어떤건 거의 30개가 넘어.
방법없을까? — and then: 코덱스한테 방안부터 찾아보라 해줘.

**Analysis only. Do not change app code in this task.** Write your
findings to `tasks/folio-library-category-balance-report.md` in Korean
and push only that report (plus this file's status to done).

What to investigate and answer:

- Why the counts are uneven on a real device: how the current
  classification in `LibraryPage.kt` (`libraryCategoryFor`) decides,
  and how much of a typical Korean user's installed set falls through
  to OTHER because apps do not declare an Android category.
- What iOS App Library does about this (its categories, how apps get
  classified, whether empty categories show, how large categories are
  presented), from public sources.
- Concrete options to even out the counts, each with: how it works,
  what it does to the 0-count and 30+-count categories, maintenance
  burden (e.g. a hand-kept package mapping table — how large, how it
  ages), resource cost (battery/heat/frame — 연우's standing
  constraint; heavy resource use is not acceptable), and risks
  (misclassification, surprising moves between categories).
- A recommended option or combination, in the order you would apply
  it, with the expected effect on counts stated plainly. 연우 will
  read the report and decide before any code changes.

Current version is `27.b.8.12.97`. This task does not bump the version.

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). No local build or local tests —
verification is CI's job (연우's direction, 2026-12-21). Follow
`tasks/CODING-RULES.md`.
