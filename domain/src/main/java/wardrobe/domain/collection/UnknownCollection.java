package wardrobe.domain.collection;

/** There is no collection with this id. */
public final class UnknownCollection extends RuntimeException {
    private final CollectionId id;

    public UnknownCollection(CollectionId id) {
        super("no collection " + id);
        this.id = id;
    }

    public CollectionId id() {
        return id;
    }
}
