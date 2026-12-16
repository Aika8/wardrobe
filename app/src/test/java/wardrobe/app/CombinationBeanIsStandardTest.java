package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import wardrobe.domain.match.ColourRule;
import wardrobe.domain.match.Combination;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.match.FormalityRule;
import wardrobe.domain.match.PatternRule;
import wardrobe.domain.match.SeasonRule;

/**
 * The server's {@link CombinationRule} bean is the standard set (AUTO-20261203-9): {@code POST /outfits/check}
 * answers {@code ok} with the bean but its why lines come from {@code Explain.outfit}, which only knows
 * {@link Combination#standard()}. A different bean would give a verdict whose reasons do not match it (intent 01,
 * invariant 8). No web server needed.
 */
@SpringBootTest
class CombinationBeanIsStandardTest {

    static final String WHY =
            "Explain (the why lines of POST /outfits/check) only knows Combination.standard(); a different "
                    + "CombinationRule bean would give a verdict whose reasons do not match it";

    @Autowired
    CombinationRule combination;

    static List<Class<?>> classes(Combination c) {
        return c.rules().stream().<Class<?>>map(Object::getClass).toList();
    }

    @Test
    void theBeanIsTheStandardCombination() {
        Combination bean = assertInstanceOf(Combination.class, combination, WHY);
        List<Class<?>> expected = List.of(FormalityRule.class, ColourRule.class, PatternRule.class, SeasonRule.class);
        assertEquals(expected, classes(bean), WHY);
        assertEquals(classes(Combination.standard()), classes(bean), WHY);
    }
}
