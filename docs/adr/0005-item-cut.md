# 0005. Give an item a cut, so its drawing comes from the server and not from its name

- Status: Proposed
- Date: 2026-12-09
- Pattern(s): none

## Context
The item list draws every `TOP` as a shirt (`DEFAULT_GARMENT` in `client/src/ui/garments.ts`). The sample item
«Striped T-shirt» therefore shows a button placket and long sleeves. Aika noticed it on the ADR-0004 evidence and
wants a T-shirt drawn as a T-shirt.

The card (`docs/cards.md`) knows only six types; `TOP` covers shirts, T-shirts, jumpers and blouses alike. The
drawings already exist for more than one top (`shirt`, `tee`, `knit` in `docs/design/mockups/garments.py`), but no
field says which one an item is. Picking it from the item's name («T-shirt», «футболка») would be a guess, and
intent 01, invariant 5 says a field nobody gave stays unknown.

## Decision
`Item` gets one more field, `cut` (domain enum `wardrobe.domain.Cut`, contract `Item.cut`):
`TEE`, `SHIRT`, `KNIT` and `UNKNOWN`. Each known cut belongs to one type (all three to `TOP` for now); `Item`
refuses a cut of another type. An item made without a cut has `UNKNOWN`: nothing is guessed.

- **Who sets it in this change:** only the invented sample wardrobes (`InMemoryItemCatalog`, `SampleWardrobe`).
  A new card (`ConfirmCard`, `Candidate`) gets `UNKNOWN`.
- **Card edits:** an edit (`EditCard`) keeps the cut while it still fits the type, and resets it to `UNKNOWN`
  when the type changes.
- **The client:** the item's drawing is the drawing of its cut. When the cut is `UNKNOWN` (or a value the client does
  not know), the drawing falls back to the type's default, exactly as before. A `STRIPED` item gets stripes over its
  drawing, from the `pattern` field the server already sends. Other patterns are not drawn yet.

Later (not in this change, each its own task):
- cuts of the other types: `skirt` for `BOTTOM`, `scarf` for `ACCESSORY` (both drawings exist), more as drawings come;
- a `cut` key in the model card (`docs/cards.md`) and a cut in the add and edit forms;
- drawing the other patterns.

## Why this and not the alternatives
| Alternative | Why not (now) |
|---|---|
| Pick the drawing from the item's name | A guess (invariant 5); breaks on «Polo», «Лонгслив», another language |
| Split `TOP` into `TEE`, `SHIRT`, `KNIT` types | Every rule that reads the type (layers, gaps, outfits, should-buy) would change; the cut is a look, not a role |
| Draw every `TOP` as a T-shirt | Real shirts would become T-shirts: the same mistake the other way |
| Keep the shirt | Aika asked for the T-shirt |

## Pros
- The drawing follows data the server owns; the client still re-implements no rule.
- `UNKNOWN` by default: old items and new cards look as before until somebody sets the cut.
- The contract test (`ContractEnumsTest`) keeps the contract's list and the domain enum the same.

## Risks and costs
- One more field on every item and in the contract; clients reading the contract must accept it. The client reads it
  as optional, so a server without it still works (drawing by type).
- The cut can only be set in the sample data until the forms and the model card learn it. Until then real items stay
  `UNKNOWN`.
- The stripes are a new look: «вид проверяет Aika».

## How to explain it (teaching note)
"The item's type says what role it plays in an outfit, and its cut says how it looks. I kept them apart: the rules
read only the type, the drawing reads the cut. When the cut is unknown we fall back to the type and never guess it
from the name."
