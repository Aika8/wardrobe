package wardrobe.app;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import wardrobe.domain.match.Combination;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.suggest.Suggest;

/**
 * Which combination rules the server judges with: the domain's standard set, built in one place. Suggestions and
 * "today" judge pairs with the same bean through {@link #suggest(CombinationRule)}.
 */
@Configuration
public class MatchConfig {

    @Bean
    public CombinationRule combination() {
        return Combination.standard();
    }

    @Bean
    public Suggest suggest(CombinationRule combination) {
        return new Suggest(combination);
    }
}
