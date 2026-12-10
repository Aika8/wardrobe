package wardrobe.app;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.card.AddItem;

/** The one {@link AddItem} of the server, over the server's catalogue ({@code POST /items}). */
@Configuration
public class AddItemConfig {

    @Bean
    public AddItem addItem(ItemCatalog catalog) {
        return new AddItem(catalog);
    }
}
