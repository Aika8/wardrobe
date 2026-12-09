package wardrobe.app.catalog;

import static wardrobe.domain.Season.AUTUMN;
import static wardrobe.domain.Season.SPRING;
import static wardrobe.domain.Season.SUMMER;
import static wardrobe.domain.Season.WINTER;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import wardrobe.domain.Colour;
import wardrobe.domain.Cut;
import wardrobe.domain.DuplicateItem;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.UnknownItem;

/**
 * Version 1's only catalogue: a few invented items in memory (no photos, no real brands). Replaced by real storage
 * when Aika's own items come in — that is an ADR, not a quiet change.
 *
 * <p>Safe for concurrent requests: one lock guards an insertion-ordered map, so the seed order is kept and
 * {@link #all()} returns a snapshot that later changes do not touch. Nothing is ever deleted: an archived item
 * moves to a second map and comes back on restore.
 *
 * <p>Not a component: {@link CatalogConfig} picks the seed by Spring profile.
 */
public class InMemoryItemCatalog implements ItemCatalog {

    static final List<Item> SEED = List.of(
            new Item(new ItemId("white-shirt"), "White shirt", ItemType.TOP, Colour.WHITE, Pattern.PLAIN,
                    Fabric.COTTON, Set.of(SPRING, SUMMER, AUTUMN), Formality.BUSINESS, ItemStatus.CLEAN, Cut.SHIRT),
            new Item(new ItemId("navy-trousers"), "Navy trousers", ItemType.BOTTOM, Colour.NAVY, Pattern.PLAIN,
                    Fabric.WOOL, Set.of(AUTUMN, WINTER, SPRING), Formality.BUSINESS, ItemStatus.CLEAN),
            new Item(new ItemId("blue-jeans"), "Blue jeans", ItemType.BOTTOM, Colour.BLUE, Pattern.PLAIN,
                    Fabric.DENIM, Set.of(SPRING, SUMMER, AUTUMN, WINTER), Formality.CASUAL, ItemStatus.IN_WASH),
            new Item(new ItemId("striped-tee"), "Striped T-shirt", ItemType.TOP, Colour.WHITE, Pattern.STRIPED,
                    Fabric.COTTON, Set.of(SUMMER), Formality.CASUAL, ItemStatus.CLEAN, Cut.TEE),
            new Item(new ItemId("beige-coat"), "Beige coat", ItemType.OUTERWEAR, Colour.BEIGE, Pattern.PLAIN,
                    Fabric.WOOL, Set.of(AUTUMN, WINTER), Formality.SMART_CASUAL, ItemStatus.IN_REPAIR),
            new Item(new ItemId("green-dress"), "Green dress", ItemType.DRESS, Colour.GREEN, Pattern.FLORAL,
                    Fabric.LINEN, Set.of(SUMMER), Formality.SMART_CASUAL, ItemStatus.ON_TRIP),
            new Item(new ItemId("white-sneakers"), "White sneakers", ItemType.SHOES, Colour.WHITE, Pattern.PLAIN,
                    Fabric.LEATHER, Set.of(SPRING, SUMMER, AUTUMN), Formality.SPORT, ItemStatus.CLEAN));

    private final Object lock = new Object();
    private final Map<ItemId, Item> items = new LinkedHashMap<>();
    /** Archived items, in archiving order; an id is in at most one of the two maps. */
    private final Map<ItemId, Item> archive = new LinkedHashMap<>();

    public InMemoryItemCatalog() {
        this(SEED);
    }

    /**
     * A catalogue holding exactly {@code seed}, in that order (the list is copied); two items with one id throw
     * {@link IllegalArgumentException}.
     */
    public InMemoryItemCatalog(List<Item> seed) {
        for (Item item : seed) {
            if (items.putIfAbsent(item.id(), item) != null) {
                throw new IllegalArgumentException("duplicate item id " + item.id());
            }
        }
    }

    @Override
    public List<Item> all() {
        synchronized (lock) {
            return List.copyOf(items.values());
        }
    }

    @Override
    public Optional<Item> find(ItemId id) {
        synchronized (lock) {
            return Optional.ofNullable(items.get(id));
        }
    }

    @Override
    public void replace(Item item) {
        synchronized (lock) {
            if (!items.containsKey(item.id())) {
                throw new UnknownItem(item.id());
            }
            items.put(item.id(), item); // an existing key keeps its place in a LinkedHashMap
        }
    }

    /** The whole read-modify-write runs under the one lock, so no other change can slip in between. */
    @Override
    public Item update(ItemId id, UnaryOperator<Item> change) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(change, "change");
        synchronized (lock) {
            Item current = items.get(id);
            if (current == null) {
                throw new UnknownItem(id);
            }
            Item changed = Objects.requireNonNull(change.apply(current), "changed item");
            if (!changed.id().equals(id)) {
                throw new IllegalArgumentException("an update may not change the id " + id + " to " + changed.id());
            }
            items.put(id, changed); // an existing key keeps its place in a LinkedHashMap
            return changed;
        }
    }

    @Override
    public void add(Item item) {
        synchronized (lock) {
            if (items.containsKey(item.id()) || archive.containsKey(item.id())) {
                throw new DuplicateItem(item.id());
            }
            items.put(item.id(), item); // a new key goes to the end of the LinkedHashMap; no cap (invariant 9)
        }
    }

    @Override
    public Item archive(ItemId id) {
        synchronized (lock) {
            Item item = items.remove(id);
            if (item == null) {
                throw new UnknownItem(id);
            }
            archive.put(id, item);
            return item;
        }
    }

    @Override
    public Item restore(ItemId id) {
        synchronized (lock) {
            Item item = archive.remove(id);
            if (item == null) {
                throw new UnknownItem(id);
            }
            items.put(id, item); // a new key goes to the end of the LinkedHashMap
            return item;
        }
    }

    @Override
    public List<Item> archived() {
        synchronized (lock) {
            return List.copyOf(archive.values());
        }
    }
}
