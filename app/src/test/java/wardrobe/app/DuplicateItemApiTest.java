package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.app.catalog.InMemoryItemCatalog;
import wardrobe.domain.DuplicateItem;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;

/**
 * {@code POST /items} over real HTTP when every id the domain computes is taken by the time it is added (a catalogue
 * whose {@code add} always throws {@link DuplicateItem}): after the domain's retries the answer is a 409
 * {@code DUPLICATE_NAME} valid against the contract's {@code Error}, without {@code fields}, and nothing is added.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class DuplicateItemApiTest {

    static final AtomicInteger ATTEMPTS = new AtomicInteger();

    @TestConfiguration
    static class EveryIdTaken {
        @Bean
        @Primary
        ItemCatalog everyIdTakenCatalog() {
            return new InMemoryItemCatalog() {
                @Override
                public void add(Item item) {
                    ATTEMPTS.incrementAndGet();
                    throw new DuplicateItem(item.id());
                }
            };
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void anIdStillTakenAfterTheRetriesIs409DuplicateName() throws Exception {
        String body = json.writeValueAsString(AddItemApiTest.card());
        List<Error> request = AddItemApiTest.NEW_ITEM.validate(body, InputFormat.JSON);
        assertTrue(request.isEmpty(), "NewItem violated: " + request + " in " + body);
        int before = items().size();
        ATTEMPTS.set(0);

        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());

        assertEquals(409, res.statusCode(), res.body());
        assertTrue(res.headers().firstValue("Content-Type").orElse("").startsWith("application/json"),
                res.headers().toString());
        List<Error> errors = AddItemApiTest.ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("DUPLICATE_NAME", error.get("code").asString(), res.body());
        assertFalse(error.get("message").asString().isBlank(), res.body());
        assertFalse(error.has("fields"), res.body());
        assertTrue(ATTEMPTS.get() > 1, "the domain retried before giving up: " + ATTEMPTS.get());
        assertEquals(before, items().size(), "nothing added");
    }

    JsonNode items() throws Exception {
        HttpResponse<String> res = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        return json.readTree(res.body());
    }
}
