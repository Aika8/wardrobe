// Invented items for client tests and view-models (WR-101): no brands, no people, no photos.
// Built through `parseItems`, so they are read exactly as a server answer is, and a field added to `Item` later
// breaks here, in one place. Seasons are in calendar order; `next` and `wearable` are written as the server sends them today
// (`wearable` is true exactly for CLEAN items: `Item.availableForOutfit()`).

import { type Item, parseItems } from '../items.ts';

export const FIXTURE_ITEMS: readonly Item[] = parseItems([
  { id: 'white-shirt', name: 'Белая рубашка', type: 'TOP', cut: 'SHIRT', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
    seasons: ['SPRING', 'SUMMER', 'AUTUMN'], formality: 'BUSINESS', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'navy-trousers', name: 'Тёмно-синие брюки', type: 'BOTTOM', colour: 'NAVY', pattern: 'PLAIN', fabric: 'WOOL',
    seasons: ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'], formality: 'BUSINESS', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'sage-jumper', name: 'Шалфейный джемпер', type: 'TOP', cut: 'KNIT', colour: 'GREEN', pattern: 'PLAIN', fabric: 'KNIT',
    seasons: ['WINTER', 'AUTUMN'], formality: 'SMART_CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'mustard-bag', name: 'Горчичная сумка', type: 'ACCESSORY', colour: 'YELLOW', pattern: 'PLAIN', fabric: 'LEATHER',
    seasons: ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'], formality: 'SMART_CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'striped-tee', name: 'Полосатая футболка', type: 'TOP', cut: 'TEE', colour: 'BLUE', pattern: 'STRIPED', fabric: 'COTTON',
    seasons: ['SUMMER'], formality: 'CASUAL', status: 'IN_WASH', wearable: false, next: ['CLEAN', 'IN_REPAIR'] },
  { id: 'blue-jeans', name: 'Синие джинсы', type: 'BOTTOM', colour: 'BLUE', pattern: 'PLAIN', fabric: 'DENIM',
    seasons: ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'], formality: 'CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'floral-dress', name: 'Платье в цветочек', type: 'DRESS', colour: 'PINK', pattern: 'FLORAL', fabric: 'SILK',
    seasons: ['SUMMER'], formality: 'SMART_CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'black-dress', name: 'Чёрное платье', type: 'DRESS', colour: 'BLACK', pattern: 'PLAIN', fabric: 'SYNTHETIC',
    seasons: ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'], formality: 'FORMAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'polka-dot-dress', name: 'Платье в горошек', type: 'DRESS', colour: 'RED', pattern: 'DOTTED', fabric: 'COTTON',
    seasons: ['SPRING', 'SUMMER'], formality: 'CASUAL', status: 'ON_TRIP', wearable: false, next: ['CLEAN', 'IN_WASH'] },
  { id: 'checked-coat', name: 'Пальто в клетку', type: 'OUTERWEAR', colour: 'GREY', pattern: 'CHECKED', fabric: 'WOOL',
    seasons: ['WINTER'], formality: 'SMART_CASUAL', status: 'IN_REPAIR', wearable: false, next: ['CLEAN', 'IN_WASH'] },
  { id: 'beige-trench', name: 'Бежевый плащ', type: 'OUTERWEAR', colour: 'BEIGE', pattern: 'PLAIN', fabric: 'SYNTHETIC',
    seasons: ['SPRING', 'AUTUMN'], formality: 'SMART_CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'brown-boots', name: 'Коричневые ботинки', type: 'SHOES', colour: 'BROWN', pattern: 'PLAIN', fabric: 'LEATHER',
    seasons: ['WINTER', 'AUTUMN'], formality: 'CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'white-sneakers', name: 'Белые кеды', type: 'SHOES', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
    seasons: ['SPRING', 'SUMMER', 'AUTUMN'], formality: 'SPORT', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'linen-shorts', name: 'Льняные шорты', type: 'BOTTOM', colour: 'BEIGE', pattern: 'PLAIN', fabric: 'LINEN',
    seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'orange-scarf', name: 'Оранжевый платок', type: 'ACCESSORY', colour: 'ORANGE', pattern: 'PRINTED', fabric: 'SILK',
    seasons: ['SPRING', 'AUTUMN'], formality: 'SMART_CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'lilac-blouse', name: 'Сиреневая блузка', type: 'TOP', colour: 'PURPLE', pattern: 'PLAIN', fabric: 'SILK',
    seasons: ['SPRING', 'SUMMER'], formality: 'BUSINESS', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'sport-leggings', name: 'Спортивные леггинсы', type: 'BOTTOM', colour: 'BLACK', pattern: 'PLAIN', fabric: 'SYNTHETIC',
    seasons: ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'], formality: 'SPORT', status: 'IN_WASH', wearable: false, next: ['CLEAN', 'IN_REPAIR'] },
  { id: 'grey-hoodie', name: 'Серая толстовка', type: 'TOP', colour: 'GREY', pattern: 'PLAIN', fabric: 'COTTON',
    seasons: ['WINTER', 'SPRING', 'AUTUMN'], formality: 'SPORT', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'old-cardigan', name: 'Старый кардиган', type: 'TOP', colour: 'UNKNOWN', pattern: 'UNKNOWN', fabric: 'UNKNOWN',
    seasons: ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'], formality: 'CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'printed-skirt', name: 'Юбка с принтом', type: 'BOTTOM', colour: 'PINK', pattern: 'PRINTED', fabric: 'SYNTHETIC',
    seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'navy-blazer', name: 'Тёмно-синий пиджак', type: 'OUTERWEAR', colour: 'NAVY', pattern: 'PLAIN', fabric: 'WOOL',
    seasons: ['SPRING', 'AUTUMN'], formality: 'BUSINESS', status: 'ON_TRIP', wearable: false, next: ['CLEAN', 'IN_WASH'] },
  { id: 'black-pumps', name: 'Чёрные туфли', type: 'SHOES', colour: 'BLACK', pattern: 'PLAIN', fabric: 'LEATHER',
    seasons: ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'], formality: 'FORMAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'red-belt', name: 'Красный ремень', type: 'ACCESSORY', colour: 'RED', pattern: 'PLAIN', fabric: 'LEATHER',
    seasons: ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'], formality: 'SMART_CASUAL', status: 'IN_REPAIR', wearable: false, next: ['CLEAN', 'IN_WASH'] },
  { id: 'green-puffer', name: 'Зелёный пуховик', type: 'OUTERWEAR', colour: 'GREEN', pattern: 'PLAIN', fabric: 'SYNTHETIC',
    seasons: ['WINTER'], formality: 'CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'striped-hat', name: 'Полосатая шапка', type: 'ACCESSORY', colour: 'GREY', pattern: 'STRIPED', fabric: 'WOOL',
    seasons: ['WINTER'], formality: 'CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
  { id: 'white-linen-shirt', name: 'Белая льняная рубашка', type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'LINEN',
    seasons: ['SUMMER'], formality: 'SMART_CASUAL', status: 'CLEAN', wearable: true, next: ['IN_WASH', 'IN_REPAIR', 'ON_TRIP'] },
]);

/** The fixture item with this id; throws on an unknown id, so a typo in a test fails loudly. */
export function fixtureById(id: string): Item {
  const item = FIXTURE_ITEMS.find((i) => i.id === id);
  if (item === undefined) throw new Error(`no fixture item '${id}'`);
  return item;
}
