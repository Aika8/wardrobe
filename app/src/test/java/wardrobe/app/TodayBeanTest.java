package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import wardrobe.domain.Day;

/**
 * {@link Today} reads the one {@link Clock} bean and gives the local date in Almaty (UTC+5): at 20:30 UTC on
 * 1 December it is already 2 December there.
 */
@SpringBootTest
class TodayBeanTest {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-01T20:30:00Z"), ClockConfig.ZONE);
        }
    }

    @Autowired
    Today today;

    @Test
    void todayIsTheAlmatyDateOfTheClockBean() {
        assertEquals(Day.parse("2026-12-02"), today.day());
    }

    @Test
    void theZoneComesFromTheClockNotFromTheSystem() {
        Today utc = new Today(Clock.fixed(Instant.parse("2026-12-01T20:30:00Z"), ZoneOffset.UTC));
        assertEquals(Day.parse("2026-12-01"), utc.day());
    }
}
