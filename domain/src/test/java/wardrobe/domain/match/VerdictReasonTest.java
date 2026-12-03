package wardrobe.domain.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Intent 01, invariant 8: there is no pair verdict without a reason. */
class VerdictReasonTest {

    @Test
    void emptyReasonIsRefused() {
        var e = assertThrows(IllegalArgumentException.class, () -> new Verdict(true, "", ReasonCode.NEUTRAL));
        assertTrue(e.getMessage().contains("invariant 8"), e.getMessage());
    }

    @Test
    void blankReasonOfYesIsRefused() {
        var e = assertThrows(IllegalArgumentException.class, () -> Verdict.yes("  "));
        assertTrue(e.getMessage().contains("invariant 8"), e.getMessage());
    }

    @Test
    void emptyReasonOfCodedNoIsRefused() {
        var e = assertThrows(IllegalArgumentException.class, () -> Verdict.no(ReasonCode.STEPS_APART, ""));
        assertTrue(e.getMessage().contains("invariant 8"), e.getMessage());
    }

    @Test
    void nonBlankReasonStillBuilds() {
        var v = Verdict.no(ReasonCode.STEPS_APART, "слишком далеко по строгости");
        assertEquals(false, v.goes());
        assertEquals("слишком далеко по строгости", v.reason());
        assertEquals(ReasonCode.STEPS_APART, v.code());
        assertEquals("ок", Verdict.yes("ок").reason());
    }
}
