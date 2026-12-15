package wardrobe.app;

import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Component;
import wardrobe.domain.Day;

/**
 * "Today" on the server, in one place: the local date of the one {@link Clock} bean ({@link ClockConfig}, Almaty)
 * turned into a {@link Day}. Every controller and the status history ask this bean instead of converting the clock
 * themselves, so no one can land a wear on the wrong day with {@code LocalDate.now()} or another conversion. A test
 * with its own {@code @Primary Clock} moves this day too, because it reads the {@link Clock} bean.
 */
@Component
public class Today {

    private final Clock clock;

    public Today(Clock clock) {
        this.clock = clock;
    }

    /** Today's date on the server's clock. */
    public Day day() {
        return new Day(LocalDate.now(clock).toEpochDay());
    }
}
