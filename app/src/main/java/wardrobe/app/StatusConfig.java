package wardrobe.app;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.ItemCatalog;

/**
 * The one {@link ChangeStatus} of the server, built in one place: every status change in the app goes through it,
 * so later steps (status history, trip departures) have a single point to hook into.
 */
@Configuration
public class StatusConfig {

    @Bean
    public ChangeStatus changeStatus(ItemCatalog catalog) {
        return new ChangeStatus(catalog);
    }
}
