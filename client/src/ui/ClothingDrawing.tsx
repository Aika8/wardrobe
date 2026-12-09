// ClothingDrawing (ADR-0003): one garment drawing from docs/design/mockups/garments.py in an item's colour.
// Draft — вид проверяет Aika. The shapes live in garments.data.ts; this component only recolours and renders them.
import { useMemo } from 'react';
import { SvgXml } from 'react-native-svg';
import { type GarmentKind, garmentXml, itemFill } from './garments.ts';

/**
 * `colour` is the item's `Colour` from the API (e.g. 'NAVY'); `size` is the side of the square in points; `striped`
 * draws stripes over the cloth (the item's pattern is STRIPED).
 */
export function ClothingDrawing({
  kind,
  colour,
  size,
  striped = false,
}: {
  kind: GarmentKind;
  colour: string;
  size: number;
  striped?: boolean;
}) {
  const xml = useMemo(() => garmentXml(kind, itemFill(colour), striped), [kind, colour, striped]);
  return <SvgXml xml={xml} width={size} height={size} />;
}
