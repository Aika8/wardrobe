package wardrobe.app;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import wardrobe.app.catalog.InMemoryCollectionStore;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.collection.CollectionBook;
import wardrobe.domain.collection.CollectionStore;

/** Wires the collections («подборки»): the in-memory store and the use case {@link CollectionBook} over the catalogue. */
@Configuration
public class CollectionConfig {

    @Bean
    CollectionStore collectionStore() {
        return new InMemoryCollectionStore();
    }

    @Bean
    CollectionBook collectionBook(CollectionStore collectionStore, ItemCatalog catalog) {
        return new CollectionBook(collectionStore, catalog);
    }
}
