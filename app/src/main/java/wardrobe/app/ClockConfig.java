package wardrobe.app;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The server's clock. "Today" on the server is the local date in Almaty, Aika's time zone (see {@code DECISIONS.md}).
 * A test that needs a fixed day declares its own {@code @TestConfiguration} with a {@code @Bean @Primary Clock}.
 */
@Configuration
public class ClockConfig {

    /** Aika's time zone. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Almaty");

    @Bean
    public Clock clock() {
        return Clock.system(ZONE);
    }
}
