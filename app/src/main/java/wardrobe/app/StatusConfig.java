package wardrobe.app;

import java.time.Clock;
import java.time.LocalDate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import wardrobe.app.history.InMemoryStatusHistory;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.Day;
import wardrobe.domain.ItemCatalog;

/**
 * The one {@link ChangeStatus} of the server, built in one place: every status change in the app (PUT, trips) goes
 * through it, and each successful change is recorded in the status history, dated by the server's {@link Clock}
 * (Almaty) at the moment of the change.
 */
@Configuration
public class StatusConfig {

    @Bean
    public ChangeStatus changeStatus(ItemCatalog catalog, InMemoryStatusHistory history, Clock clock) {
        return new ChangeStatus(catalog, history, () -> new Day(LocalDate.now(clock).toEpochDay()));
    }
}
