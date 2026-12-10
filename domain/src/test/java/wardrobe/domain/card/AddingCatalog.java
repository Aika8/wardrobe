package wardrobe.domain.card;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import wardrobe.domain.DuplicateItem;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.UnknownItem;

/**
 * A plain in-memory catalogue for {@link AddItemTest}. {@link #raceNextAdds(int)} makes the next adds lose a race:
 * another request "takes" the id first (the item is stored as if added by it) and {@link DuplicateItem} is thrown.
 */
final class AddingCatalog implements ItemCatalog {
    final List<Item> active = new ArrayList<>();
    final List<Item> archive = new ArrayList<>();
    int addCalls;
    private int races;

    void raceNextAdds(int count) {
        races = count;
    }

    @Override
    public List<Item> all() {
        return List.copyOf(active);
    }

    @Override
    public Optional<Item> find(ItemId id) {
        return active.stream().filter(i -> i.id().equals(id)).findFirst();
    }

    @Override
    public void replace(Item item) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void add(Item item) {
        addCalls++;
        if (races > 0) {
            races--;
            active.add(item); // the other request's item, with the same id
            throw new DuplicateItem(item.id());
        }
        boolean taken = active.stream().anyMatch(i -> i.id().equals(item.id()))
                || archive.stream().anyMatch(i -> i.id().equals(item.id()));
        if (taken) {
            throw new DuplicateItem(item.id());
        }
        active.add(item);
    }

    @Override
    public Item archive(ItemId id) {
        Item item = find(id).orElseThrow(() -> new UnknownItem(id));
        active.remove(item);
        archive.add(item);
        return item;
    }

    @Override
    public List<Item> archived() {
        return List.copyOf(archive);
    }
}
