package wardrobe.app.catalog;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import wardrobe.domain.ItemCatalog;

/**
 * Which items the in-memory catalogue starts with: the 7 default items, or the 60 of {@link SampleWardrobe} when the
 * profile {@code sample} is active ({@code SPRING_PROFILES_ACTIVE=sample}).
 */
@Configuration
public class CatalogConfig {

    @Bean
    @Profile("!sample")
    ItemCatalog defaultCatalog() {
        return new InMemoryItemCatalog();
    }

    @Bean
    @Profile("sample")
    ItemCatalog sampleCatalog() {
        return new InMemoryItemCatalog(SampleWardrobe.items());
    }
}
