# Proposal: agents see the client (ADR-0004 pilot) — вид проверяет Aika

Not an approved design. These pictures show what the ADR-0004 tooling sees and what the pilot changed, so Aika can
judge the look. Made on 9 December 2026 on Aika's Mac (web build, 390 × 844, Chrome), with the server's in-memory
items (text fixtures, no photos).

## What is here
- `before/`, `after/`, `diff/`: `npm run look -- shoot before` on the code before the change, `shoot after` after
  it, and `diff before after` (red = changed pixels over the faded old picture). Full report: `look-report.md`
  (20 shots: 6 changed, 6 new, 8 the same — the item card and the avatar screen did not move a pixel). Any
  pixel change counts (no tolerance); three shoots of unchanged code gave identical pictures.
- `after/component-*.png`: new catalogue entries (`#/sheet`) — every component of the kit can now be seen alone.
  This is the catalogue in place of Storybook (ADR-0004 says why).
- `agent-device/`: the app driven by agent-device 0.21.47 on the web build: open the list (1), tap the item
  «Blue jeans» (3), tap «Чистое» (4: the server moved it, the badge says «чистое»), back, tap the «В стирке» chip
  (2: now 0 items, an empty list), open the catalogue (5). The accessibility snapshot it read for step 1 lists the
  heading «Гардероб», five chips and seven item buttons by name.

## Visible changes (each one: вид проверяет Aika)
1. **Item list, title**: «Гардероб» is now the kit's `ScreenTitle` (34 pt, bold, ink) instead of a 24 pt black title.
   The gap from the title to the chips is the kit's (small, no subtitle).
2. **Item list, rows**: each item is a `PaperCard` row with its round `ItemThumb` (the drawing of its type in its
   colour), the name in ink 15 pt semibold, and a `StatusDot` with the word on the right. Before: plain text rows,
   the status word in green (clean) or grey (others) — colours outside the tokens.
3. **Item list, loading and error**: the spinner is `ink-soft`; the load error is `terracotta` 13 pt (was `#b00020`).
4. **Spinners on the item and avatar screens** are `ink-soft` (were the platform default).
5. **Catalogue `#/sheet`** (developer page): StatusBadge and StatusDot show all four statuses; new entries
   ItemThumb, ClothingDrawing (every garment), PaperDoll, FitNote, MeasureRow, PaperCard + Tape on the right.

The Button catalogue shot changed by 70 pixels, all along the bottom edge of the frame where the buttons' own
shadow is cut off (`diff/component-button.png`): new entries above moved it down the page, so the shadow lands on
slightly different pixels. The component itself did not change.

Not changed in look (the diff shows zero pixels): FitNote and MeasureRow now take their radius and line width from
tokens (same values).

## Seen while doing it, not changed
- A filter with no items (2) shows an empty page: there is no empty-state component in DESIGN.md; adding one is
  Aika's call.
- «Striped T-shirt» is drawn as a shirt: the drawing comes from the item type (`DEFAULT_GARMENT`, TOP → shirt).
- In the agent's accessibility snapshot, an item row is read as its name only; the status word is not in the label.
