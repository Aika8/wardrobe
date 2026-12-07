package wardrobe.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** A reserved route word is never given as an id; ordinary names are not affected. */
class SlugsReservedTest {

    @Test
    void reservedWordGetsTheFirstFreeSuffix() {
        assertEquals("orphans-2", Slugs.next("Orphans", Set.of()));
    }

    @Test
    void reservedWordSkipsTakenSuffixes() {
        assertEquals("orphans-3", Slugs.next("Orphans", Set.of("orphans-2")));
    }

    @Test
    void ordinaryNameIsUnchanged() {
        assertEquals("belaya-rubashka", Slugs.next("Белая рубашка", Set.of()));
    }
}
