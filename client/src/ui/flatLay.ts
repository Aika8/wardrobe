// Where each item lies on an OutfitCanvas (WR-136, pure). DESIGN.md: positions and sizes of drawings on a canvas are
// not tokens; they come from this one function. Zones by type follow the mockups «Главная» and «Конструктор образа»:
// the coat large at the left and behind, the top upper middle, a dress upper middle and taller, the bottom lower
// middle, shoes bottom right, an accessory right; a type the contract does not know goes to the right column.
// Only places: whether the items go together is the server's answer, never decided here.

/** A zone: the centre of the drawing as a share of the canvas, its side as a share of the canvas height, its layer. */
type Zone = { cx: number; cy: number; side: number; layer: number };

/** Layers from the back: outerwear, bottom, dress, top, shoes, accessory, then a type nobody knows. */
const ZONES: Record<string, Zone> = {
  OUTERWEAR: { cx: 0.2, cy: 0.37, side: 0.57, layer: 0 },
  BOTTOM: { cx: 0.5, cy: 0.69, side: 0.5, layer: 1 },
  DRESS: { cx: 0.5, cy: 0.44, side: 0.7, layer: 2 },
  TOP: { cx: 0.5, cy: 0.29, side: 0.46, layer: 3 },
  SHOES: { cx: 0.8, cy: 0.78, side: 0.35, layer: 4 },
  ACCESSORY: { cx: 0.8, cy: 0.3, side: 0.4, layer: 5 },
};

/** The right column, for a type the contract does not know. */
const UNKNOWN_ZONE: Zone = { cx: 0.92, cy: 0.5, side: 0.3, layer: 6 };

/** A second item of the same type steps aside by this share of its side (right, then left, then further right …). */
const STEP = 0.3;

export type LaidItem = { id: string; x: number; y: number; size: number; z: number };

function zoneOf(type: string): Zone {
  return Object.hasOwn(ZONES, type) ? ZONES[type]! : UNKNOWN_ZONE;
}

function clamp(v: number, min: number, max: number): number {
  return Math.min(Math.max(v, min), max);
}

/**
 * The flat lay of the items on a canvas of `width` × `height` pixels: one square box per item in whole pixels, every
 * box inside the canvas, returned in drawing order (`z` 0 is drawn first, at the back). Input order is kept within a
 * type; the same input gives the same output. A canvas not yet measured (no width or height) holds nothing.
 */
export function flatLay(items: readonly { id: string; type: string }[], width: number, height: number): LaidItem[] {
  const w = Number.isFinite(width) ? Math.floor(width) : 0;
  const h = Number.isFinite(height) ? Math.floor(height) : 0;
  if (w <= 0 || h <= 0) return [];
  const seen = new Map<string, number>();
  const placed = items.map((item, index) => {
    const zone = zoneOf(item.type);
    const nth = seen.get(item.type) ?? 0;
    seen.set(item.type, nth + 1);
    const size = Math.max(1, Math.min(Math.round(zone.side * h), w, h));
    // 0, +1, -1, +2, -2 … steps aside from the zone's centre.
    const steps = nth === 0 ? 0 : nth % 2 === 1 ? (nth + 1) / 2 : -nth / 2;
    const shift = Math.round(steps * STEP * size);
    const x = clamp(Math.round(zone.cx * w - size / 2) + shift, 0, w - size);
    const y = clamp(Math.round(zone.cy * h - size / 2), 0, h - size);
    return { id: item.id, x, y, size, layer: zone.layer, index };
  });
  placed.sort((a, b) => a.layer - b.layer || a.index - b.index);
  return placed.map(({ id, x, y, size }, z) => ({ id, x, y, size, z }));
}
