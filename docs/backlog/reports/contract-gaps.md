# Contract gaps: answers the server sends that `api/openapi.yaml` does not list

For Aika: one place to close every gap in a single contract task after the holiday (intake cannot edit `api/**`).
Later tasks that leave a contract gap append one bullet here, in path order of the contract.

- Every operation with a JSON request body, starting at `POST /items` (`addItem`, `changeStatus`, `editCard`,
  `setItemPrice`, `dressAvatar`, `checkOutfit`, `fitOutfit`, `logWear`, `planTrip`, `checkBuy`, `departOnTrip`,
  `returnFromTrip`, `parseCard`, `createCollection`, `renameCollection`): a body that is not `application/json`
  answers **415** `Error` with code **`BAD_REQUEST`** ("the body must be application/json"), sent by
  `wardrobe.app.web.ApiErrors#unsupportedMediaType`; no operation lists `'415'`. Left out by tech-debt note
  `docs/backlog/tech-debt/2026-11-30-AUTO-20261129-4-1.md` (DECISIONS.md bullets AUTO-20261129-4 and AUTO-20261201-9).
- `POST /items` (`addItem`): when no free id is found after `AddItem.RETRIES` lost races (`DuplicateItem`), it answers
  **409** `Error` with code **`DUPLICATE_NAME`**, no `fields`, sent by `wardrobe.app.web.ApiErrors#duplicateItem`; the
  operation lists only `'201'` and `'400'`. Left out by DECISIONS.md bullet AUTO-20261210-3 (tech-debt note
  `docs/backlog/tech-debt/2026-12-09-WR-121-1.md`).
- `POST /items/{id}/archive` (`archiveItem`) and `GET /archive` (`listArchive`): **200** `Item` with
  **`wearable: false`** and **`next: []`** (status kept), sent by `wardrobe.app.web.ArchiveController#archive` and
  `#archived` through `ItemView.archived`; neither operation nor the `Item` schema says an archived item is sent so.
  Left out by DECISIONS.md bullet AUTO-20261210-2.
- `POST /avatar/dress` (`dressAvatar`): a garment size key the contract does not know (`{"sleeves": 480}`) answers
  **400** `Error` with code **`BAD_REQUEST`** (`items[i].size.<key>: not a size field; …`), sent by
  `wardrobe.app.web.AvatarController#size`; `GarmentSize` has no `additionalProperties: false`, so the contract allows
  that body. Left out by DECISIONS.md bullet AUTO-20261209-9.
