// Garment drawings for the app (ADR-0003): which drawing an item gets, in which fill, as complete SVG markup for
// `SvgXml` of `react-native-svg`. Pure data and functions, no React; tested with `node --test` (test/garments.test.mjs).
// The shapes themselves come only from `garments.data.ts`, generated from docs/design/mockups/garments.py.
import { GARMENTS_DATA } from './garments.data.ts';
import type { Cut, ItemType } from '../labels.ts';
import { tokens } from './tokens.ts';

export type GarmentKind = keyof typeof GARMENTS_DATA.garments;

/** Every garment drawing the script exports, in the script's order. */
export const GARMENT_KINDS = Object.keys(GARMENTS_DATA.garments) as GarmentKind[];

/** The drawing of an item of each type, until an item knows its own cut. The one place of this mapping. */
export const DEFAULT_GARMENT: Record<ItemType, GarmentKind> = {
  TOP: 'shirt',
  BOTTOM: 'trousers',
  DRESS: 'dress',
  OUTERWEAR: 'coat',
  SHOES: 'shoes',
  ACCESSORY: 'bag',
};

/** The drawing of each known cut (ADR-0005). The one place of this mapping; UNKNOWN is not here: it falls back. */
export const CUT_GARMENT: Record<Exclude<Cut, 'UNKNOWN'>, GarmentKind> = {
  TEE: 'tee',
  SHIRT: 'shirt',
  KNIT: 'knit',
};

/**
 * The garment drawing of an item: its cut's drawing when the server gave a cut the client knows, else its type's
 * default; null for a type the contract does not know (nothing is guessed, never from the name).
 */
export function garmentKind(type: string, cut = 'UNKNOWN'): GarmentKind | null {
  if (!Object.hasOwn(DEFAULT_GARMENT, type)) return null;
  return Object.hasOwn(CUT_GARMENT, cut) ? CUT_GARMENT[cut as keyof typeof CUT_GARMENT] : DEFAULT_GARMENT[type as ItemType];
}

/** The fill of a drawn item: `item` token by the item's `Colour`; a value the tokens do not know draws as UNKNOWN. */
export function itemFill(colour: string): string {
  return Object.hasOwn(tokens.item, colour) ? tokens.item[colour as keyof typeof tokens.item] : tokens.item.UNKNOWN;
}

const HEX = /^#[0-9A-Fa-f]{6}$/;

function hex(value: string, what: string): string {
  // The value goes into markup: only a plain #RRGGBB colour may, never anything that could open an attribute.
  if (!HEX.test(value)) throw new Error(`${what}: '${value}' is not a #RRGGBB colour`);
  return value;
}

function svg(viewBox: string, body: string): string {
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${viewBox}">${body}</svg>`;
}

/** Whether a fill is light (relative luminance above one half): its stripes are then drawn in ink, else in card. */
function isLight(fill: string): boolean {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const c = parseInt(fill.slice(i, i + 2), 16) / 255;
    return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  }) as [number, number, number];
  return 0.2126 * r + 0.7152 * g + 0.0722 * b > 0.5;
}

/** Spacing and width of drawn stripes, in the garment's 100 × 100 box (a drawing size, not a token). */
const STRIPE = { step: 8, width: 3.2 };

/**
 * Horizontal stripes over the garment's cloth: clipped to its first shape (the cloth outline, filled with the item's
 * colour), drawn right after it, so the shading, seams and outline the script draws next stay on top. The clip's id
 * is per garment: on the web every drawing shares one document, and one garment's outline is the same everywhere.
 */
function withStripes(kind: GarmentKind, markup: string, fill: string): string {
  const first = /^<path d="([^"]+)" fill="\{colour\}"[^>]*\/>/.exec(markup);
  if (!first) return markup; // the shoes start with a transformed group: no stripes (striped shoes are rare)
  const colour = isLight(fill) ? tokens.colour.ink : tokens.colour.card;
  const rows: string[] = [];
  for (let y = STRIPE.step / 2; y < 100; y += STRIPE.step) {
    rows.push(`<rect x="0" y="${y}" width="100" height="${STRIPE.width}"/>`);
  }
  const stripes =
    `<clipPath id="cloth-${kind}"><path d="${first[1]}"/></clipPath>` +
    `<g clip-path="url(#cloth-${kind})" fill="${hex(colour, 'stripes')}" fill-opacity="0.55">${rows.join('')}</g>`;
  return first[0] + stripes + markup.slice(first[0].length);
}

/**
 * Complete SVG markup of one garment in the given fill (#RRGGBB), 100 × 100 box; `striped` (the item's pattern is
 * STRIPED, from the server) adds stripes over the cloth. Other patterns are not drawn yet (ADR-0005).
 */
export function garmentXml(kind: GarmentKind, fill: string, striped = false): string {
  if (!Object.hasOwn(GARMENTS_DATA.garments, kind)) throw new Error(`unknown garment: ${String(kind)}`);
  const safe = hex(fill, kind);
  const raw = GARMENTS_DATA.garments[kind];
  return svg(GARMENTS_DATA.viewBox.garment, (striped ? withStripes(kind, raw, safe) : raw).replaceAll('{colour}', safe));
}

/** What the doll wears: fills (#RRGGBB) of its shirt and trousers. */
export type DollClothes = { shirt: string; trousers: string };

/** Complete SVG markup of the doll: bare without clothes, else dressed in the two fills; 178 × 360 box. */
export function dollXml(clothes?: DollClothes): string {
  const body = clothes
    ? GARMENTS_DATA.doll.replaceAll('{shirt}', hex(clothes.shirt, 'shirt')).replaceAll('{trousers}', hex(clothes.trousers, 'trousers'))
    : GARMENTS_DATA.doll_bare;
  return svg(GARMENTS_DATA.viewBox.doll, body);
}

const [, , DOLL_W, DOLL_H] = GARMENTS_DATA.viewBox.doll.split(' ').map(Number) as [number, number, number, number];

/** Width and height of the doll's box (its viewBox), for keeping its proportions on screen. */
export const DOLL_BOX = { width: DOLL_W, height: DOLL_H };

/** Where the doll's body parts are, in the doll's box: y of each level, x of the centre line. */
export const DOLL_LANDMARKS = GARMENTS_DATA.doll_landmarks;
