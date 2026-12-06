package wardrobe.domain.collection;

/** Another collection already has this name, ignoring case. */
public final class DuplicateCollectionName extends RuntimeException {
    private final String name;
    private final CollectionId holder;

    public DuplicateCollectionName(String name, CollectionId holder) {
        super("collection " + holder + " is already called \"" + name + "\"");
        this.name = name;
        this.holder = holder;
    }

    /** The name asked for. */
    public String name() {
        return name;
    }

    /** The collection that already has it. */
    public CollectionId holder() {
        return holder;
    }
}
