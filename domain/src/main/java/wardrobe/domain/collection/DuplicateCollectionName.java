package wardrobe.domain.collection;

/** Another collection already has this name, ignoring case. */
public final class DuplicateCollectionName extends RuntimeException {
    private final String name;
    private final CollectionId holder;
    private final String holderName;

    /**
     * {@code name} is the name asked for; {@code holderName} is the name the holder is stored under, which the
     * message shows (the person's own spelling may differ in case or form).
     */
    public DuplicateCollectionName(String name, CollectionId holder, String holderName) {
        super("another collection is already called \"" + holderName + "\"");
        this.name = name;
        this.holder = holder;
        this.holderName = holderName;
    }

    /** The name asked for. */
    public String name() {
        return name;
    }

    /** The collection that already has it. */
    public CollectionId holder() {
        return holder;
    }

    /** The name the holder is stored under. */
    public String holderName() {
        return holderName;
    }
}
