package wardrobe.domain.collection;

/** Identity of a collection («подборка»); not blank. */
public record CollectionId(String value) {
    public CollectionId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("collection id must not be blank");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
