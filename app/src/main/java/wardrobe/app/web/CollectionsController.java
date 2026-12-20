package wardrobe.app.web;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import wardrobe.domain.ItemId;
import wardrobe.domain.collection.CollectionBook;
import wardrobe.domain.collection.CollectionId;
import wardrobe.domain.collection.CollectionStore;
import wardrobe.domain.collection.DuplicateCollectionName;
import wardrobe.domain.collection.ItemCollection;
import wardrobe.domain.collection.UnknownCollection;

/**
 * REST adapter: collections («подборки») — the list, one collection, create, rename, add and remove an item, delete
 * (contract: {@code api/openapi.yaml}, {@code /collections}, {@code /collections/{id}},
 * {@code /collections/{id}/items/{itemId}}). Every rule — what a valid or a taken name is, the id, which items
 * count — is {@link CollectionBook}'s (WR-107); this class only maps. The store is read only for the ids and their
 * order of the list, since the book has no list of its own; each entry is then the book's {@code view}. A change
 * (rename, add, remove) is answered from the collection the book returned, not from a second read of the store, so
 * a delete racing in between does not turn an applied change into a 404.
 *
 * <p>Its errors are mapped here, not in the shared {@link ApiErrors}: a taken name → 409 {@code DUPLICATE_NAME}, an
 * unknown id → 404 {@code UNKNOWN_COLLECTION}, a name the book refuses or a body that is not JSON → 400
 * {@code BAD_REQUEST} (a handler of the controller wins over the advice's status-path example). An unknown item on
 * add is the shared advice's 404 {@code UNKNOWN_ITEM}.
 */
@RestController
public class CollectionsController {

    static final String DUPLICATE_NAME = "DUPLICATE_NAME";
    static final String UNKNOWN_COLLECTION = "UNKNOWN_COLLECTION";

    /** Request body, schema {@code CollectionCreateRequest}. */
    public record CreateRequest(String name) {}

    private final CollectionBook book;
    private final CollectionStore store;

    public CollectionsController(CollectionBook book, CollectionStore store) {
        this.book = book;
        this.store = store;
    }

    @GetMapping("/collections")
    public List<CollectionView.Summary> collections() {
        return store.all().stream()
                .map(collection -> CollectionView.Summary.of(book.view(collection.id())))
                .toList();
    }

    @GetMapping("/collections/{id}")
    public CollectionView collection(@PathVariable String id) {
        return CollectionView.of(book.view(collectionId(id)));
    }

    @PostMapping("/collections")
    public ResponseEntity<CollectionView> create(@RequestBody CreateRequest body) {
        if (body.name() == null) {
            throw new BadValue("name", "name: the body must give the collection's name as a string");
        }
        CollectionId id;
        try {
            id = book.create(body.name()).id();
        } catch (IllegalArgumentException e) {
            throw new BadValue("name", "name: " + e.getMessage());
        }
        var location = UriComponentsBuilder.fromPath("/collections/{id}").buildAndExpand(id.value()).encode().toUri();
        return ResponseEntity.created(location).body(CollectionView.of(book.view(id)));
    }

    @PutMapping("/collections/{id}")
    public CollectionView rename(@PathVariable String id, @RequestBody CreateRequest body) {
        var collection = collectionId(id);
        if (body.name() == null) {
            throw new BadValue("name", "name: the body must give the collection's name as a string");
        }
        ItemCollection renamed;
        try {
            renamed = book.rename(collection, body.name());
        } catch (IllegalArgumentException e) {
            throw new BadValue("name", "name: " + e.getMessage());
        }
        return CollectionView.of(book.view(renamed));
    }

    @DeleteMapping("/collections/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        book.delete(collectionId(id));
    }

    @PutMapping("/collections/{id}/items/{itemId}")
    public CollectionView addItem(@PathVariable String id, @PathVariable String itemId) {
        var collection = collectionId(id);
        return CollectionView.of(book.view(book.addItem(collection, itemId(itemId))));
    }

    @DeleteMapping("/collections/{id}/items/{itemId}")
    public CollectionView removeItem(@PathVariable String id, @PathVariable String itemId) {
        var collection = collectionId(id);
        return CollectionView.of(book.view(book.removeItem(collection, itemId(itemId))));
    }

    private static CollectionId collectionId(String id) {
        if (id.isBlank()) {
            throw new BadValue("id", "the collection id must not be blank");
        }
        return new CollectionId(id);
    }

    private static ItemId itemId(String id) {
        if (id.isBlank()) {
            throw new BadValue("itemId", "the item id must not be blank");
        }
        return new ItemId(id);
    }

    @ExceptionHandler(DuplicateCollectionName.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorView duplicateName(DuplicateCollectionName e) {
        return new ErrorView(DUPLICATE_NAME, e.getMessage(), List.of("name"));
    }

    @ExceptionHandler(UnknownCollection.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorView unknownCollection(UnknownCollection e) {
        return new ErrorView(UNKNOWN_COLLECTION, e.getMessage());
    }

    @ExceptionHandler(BadValue.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badValue(BadValue e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage(), List.of(e.field));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"name\": \"Офис\"}");
    }

    /** A request value the collections cannot take; {@link #badValue} answers it with 400 naming the key. */
    static final class BadValue extends RuntimeException {
        final String field;

        BadValue(String field, String message) {
            super(message);
            this.field = field;
        }
    }
}
