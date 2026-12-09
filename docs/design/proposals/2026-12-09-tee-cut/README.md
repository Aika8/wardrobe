# The T-shirt is drawn as a T-shirt (ADR-0005) — вид проверяет Aika

Before, every `TOP` was drawn as a shirt, so «Striped T-shirt» showed a placket and long sleeves. Now the server
sends each item's `cut` (ADR-0005, Proposed), and the drawing follows it. When the cut is unknown, the drawing
follows the type, as before. A `STRIPED` item gets stripes. The shots were taken with `npm run look`
(ADR-0004) on the web build, before (main at 9e1b5a2) and after.

| file | what |
|---|---|
| `before-screen-list.png`, `after-screen-list.png`, `diff-screen-list.png` | the item list; the diff marks changed pixels in red |
| `after-clothingdrawing-striped.png` | the new catalogue entry `#/sheet`: a striped T-shirt in white and in navy, a shirt, a knit top, a dress, and shoes (left unstriped) |
| `look-report.md` | the whole diff: 1 shot changed, 1 new, 19 the same |

## Visible changes (вид проверяет Aika)
1. **Item list, «Striped T-shirt»:** the drawing changed from a shirt to a T-shirt: short sleeves, crew neck, no
   placket. Grey stripes run across it, because the item is white and `STRIPED`.
2. **Catalogue, new entry «ClothingDrawing striped»:** shows how stripes look on each drawing. The stripes are ink
   on light cloth and paper-coloured on dark cloth, half transparent, so the folds still show through.

Nothing else moved: «White shirt» has the cut `SHIRT` and looks as before; every other shot is pixel-identical.

## For Aika to decide
- Whether the stripes are right: their width, spacing, colour and transparency.
- Only the cloth itself is striped. Separate pieces drawn over it in the item's colour stay plain: the shirt's
  collar, the bag's flap, the scarf's second tail.
- The cut is only set in the sample data. Setting it in the add and edit forms and in the model card is listed in
  ADR-0005 as later.
