package wardrobe.app.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.trip.TripMoves;

/**
 * REST adapter: take items on a trip and bring them back, all or none (contract: {@code api/openapi.yaml},
 * {@code /trips/departures} and {@code /trips/returns}). What may move is {@link TripMoves}'s (WR-079), built with the
 * app's one {@link ChangeStatus} bean ({@code wardrobe.app.StatusConfig}) so the status history records trips too.
 * The controller only turns text into ids and statuses; refusals become errors in {@link TripErrors} and
 * {@link ApiErrors}.
 */
@RestController
public class TripMovesController {

    /** Request body, schema {@code TripDeparture}. */
    public record TripDeparture(List<String> items) {}

    /** One line of schema {@code TripReturn}; schema {@code TripReturnLine}. */
    public record TripReturnLine(String id, ItemStatus status) {}

    /** Request body, schema {@code TripReturn}. */
    public record TripReturn(List<TripReturnLine> items) {}

    /** Schema {@code TripItems}. */
    public record TripItems(List<ItemView> items) {
        static TripItems of(List<Item> items) {
            return new TripItems(items.stream().map(ItemView::of).toList());
        }
    }

    private final TripMoves tripMoves;

    public TripMovesController(ItemCatalog catalog, ChangeStatus changeStatus) {
        this.tripMoves = new TripMoves(catalog, changeStatus);
    }

    @PostMapping("/trips/departures")
    public TripItems depart(@RequestBody TripDeparture body) {
        if (body.items() == null) {
            throw new StatusController.BadRequest("items: the body must list at least one item id");
        }
        List<ItemId> ids = new ArrayList<>();
        for (int i = 0; i < body.items().size(); i++) {
            ids.add(id(i, body.items().get(i)));
        }
        return TripItems.of(tripMoves.depart(ids));
    }

    @PostMapping("/trips/returns")
    public TripItems comeBack(@RequestBody TripReturn body) {
        if (body.items() == null) {
            throw new StatusController.BadRequest("items: the body must list at least one item");
        }
        Map<ItemId, ItemStatus> returns = new LinkedHashMap<>();
        for (int i = 0; i < body.items().size(); i++) {
            TripReturnLine line = body.items().get(i);
            if (line == null) {
                throw new StatusController.BadRequest("items[" + i + "]: every line must be {\"id\": …, \"status\": …}");
            }
            ItemId id = id(i, line.id());
            if (line.status() == null) {
                throw new StatusController.BadRequest("items[" + i + "].status: must be CLEAN or IN_WASH");
            }
            if (returns.putIfAbsent(id, line.status()) != null) {
                throw new StatusController.BadRequest("item " + id + " is listed twice");
            }
        }
        return TripItems.of(tripMoves.comeBack(returns));
    }

    private static ItemId id(int index, String text) {
        if (text == null || text.isBlank()) {
            throw new StatusController.BadRequest("items[" + index + "]: every item id must be a non-blank string");
        }
        return new ItemId(text);
    }
}
