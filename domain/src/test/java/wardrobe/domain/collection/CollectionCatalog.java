package wardrobe.domain.collection;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.UnknownItem;

/**
 * A plain list of invented items behind the catalogue port (no real brands, no real person's things). WR-007's
 * {@code FakeCatalog} is package-private in {@code wardrobe.domain}, so this package has its own; items can be
 * taken out to play an archived or gone item.
 */
final class CollectionCatalog implements ItemCatalog {
    private final List<Item> items = new ArrayList<>();

    CollectionCatalog(Item... items) {
        this.items.addAll(List.of(items));
    }

    static Item item(String id, ItemStatus status) {
        return new Item(new ItemId(id), "item " + id, ItemType.TOP, Colour.NAVY, Pattern.PLAIN, Fabric.COTTON,
                EnumSet.of(Season.SUMMER), Formality.CASUAL, status);
    }

    void remove(String id) {
        items.removeIf(i -> i.id().value().equals(id));
    }

    @Override
    public List<Item> all() {
        return List.copyOf(items);
    }

    @Override
    public Optional<Item> find(ItemId id) {
        return items.stream().filter(i -> i.id().equals(id)).findFirst();
    }

    @Override
    public void replace(Item item) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).id().equals(item.id())) {
                items.set(i, item);
                return;
            }
        }
        throw new UnknownItem(item.id());
    }
}
