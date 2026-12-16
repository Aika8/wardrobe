package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.app.catalog.InMemoryItemCatalog;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.match.ReasonCode;
import wardrobe.domain.match.Verdict;
import wardrobe.domain.suggest.Suggest;

/**
 * Suggestions judge pairs with the server's one {@link CombinationRule} bean (AUTO-20261203-6): with a rule that
 * refuses every pair of two different items, {@code GET /outfits/suggestions} over real HTTP suggests nothing and
 * names the {@code PAIRS} check among its rejections. Three invented items that would make an outfit under the
 * standard rules (no photos, no brands). Read-only.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CombinationBeanWiringTest {

    static Item item(String id, ItemType type, Colour colour, Fabric fabric) {
        return new Item(new ItemId(id), "Invented " + id, type, colour, Pattern.PLAIN, fabric,
                Set.of(Season.values()), Formality.CASUAL, ItemStatus.CLEAN);
    }

    static final List<Item> ITEMS = List.of(
            item("white-tee", ItemType.TOP, Colour.WHITE, Fabric.COTTON),
            item("blue-jeans", ItemType.BOTTOM, Colour.BLUE, Fabric.DENIM),
            item("white-sneakers", ItemType.SHOES, Colour.WHITE, Fabric.LEATHER));

    @TestConfiguration
    static class RefusingRule {
        @Bean
        @Primary
        CombinationRule refusingCombination() {
            return (a, b) -> a.id().equals(b.id())
                    ? Verdict.yes(ReasonCode.SAME_ITEM, "same item")
                    : Verdict.no("refused by the test rule");
        }

        @Bean
        @Primary
        ItemCatalog threeItemsCatalog() {
            return new InMemoryItemCatalog(ITEMS);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    ApplicationContext context;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void suggestionsUseTheCombinationRuleBean() throws Exception {
        HttpResponse<String> res = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/outfits/suggestions")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        JsonNode body = json.readTree(res.body());
        assertTrue(body.get("suggestions").isEmpty(), "the test rule refuses every pair: " + body);
        boolean pairs = false;
        for (JsonNode rejection : body.get("rejections")) {
            pairs |= "PAIRS".equals(rejection.get("check").asString());
        }
        assertTrue(pairs, "a rejection names the PAIRS check: " + body);
    }

    @Test
    void theContextHoldsExactlyOneSuggest() {
        assertEquals(1, context.getBeanNamesForType(Suggest.class).length);
    }
}
