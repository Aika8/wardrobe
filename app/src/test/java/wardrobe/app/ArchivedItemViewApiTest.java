package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.dialect.Dialects;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * An archived item is sent as not wearable and with no status moves ({@code wearable: false}, {@code next: []}),
 * its status kept, both in the archive answer and in {@code GET /archive}; after restore it is wearable with the usual
 * {@code next} again. Real HTTP, every body checked against the contract; the context is thrown away after each test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ArchivedItemViewApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema ITEM = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Item"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void archivedCleanItemIsNotWearableAndHasNoMovesUntilRestored() throws Exception {
        JsonNode before = item("white-shirt");
        assertTrue(before.get("wearable").asBoolean(), before.toString());
        List<String> usualNext = strings(before.get("next"));
        assertFalse(usualNext.isEmpty(), before.toString());

        HttpResponse<String> archived = post("/items/white-shirt/archive");
        assertEquals(200, archived.statusCode(), archived.body());
        assertArchived(valid(archived.body()), "CLEAN");
        assertArchived(ItemsApiTest.find(archive(), "white-shirt"), "CLEAN");

        HttpResponse<String> restored = post("/archive/white-shirt/restore");
        assertEquals(200, restored.statusCode(), restored.body());
        JsonNode back = valid(restored.body());
        assertEquals("CLEAN", back.get("status").asString());
        assertTrue(back.get("wearable").asBoolean(), restored.body());
        assertEquals(usualNext, strings(back.get("next")));

        JsonNode listed = ItemsApiTest.find(items(), "white-shirt");
        assertTrue(listed.get("wearable").asBoolean(), listed.toString());
        assertEquals(usualNext, strings(listed.get("next")));
    }

    @Test
    void archivedItemInTheWashKeepsItsStatusAndHasNoMoves() throws Exception {
        assertEquals("IN_WASH", item("blue-jeans").get("status").asString());

        HttpResponse<String> archived = post("/items/blue-jeans/archive");
        assertEquals(200, archived.statusCode(), archived.body());
        assertArchived(valid(archived.body()), "IN_WASH");
        assertArchived(ItemsApiTest.find(archive(), "blue-jeans"), "IN_WASH");
    }

    static void assertArchived(JsonNode item, String status) {
        assertEquals(status, item.get("status").asString(), item.toString());
        assertFalse(item.get("wearable").asBoolean(), item.toString());
        assertTrue(item.get("next").isArray(), item.toString());
        assertEquals(0, item.get("next").size(), item.toString());
    }

    static List<String> strings(JsonNode array) {
        List<String> out = new ArrayList<>();
        for (JsonNode node : array) {
            out.add(node.asString());
        }
        return out;
    }

    JsonNode item(String id) throws Exception {
        HttpResponse<String> res = get("/items/" + id);
        assertEquals(200, res.statusCode(), res.body());
        return valid(res.body());
    }

    JsonNode items() throws Exception {
        return validArray(get("/items"));
    }

    JsonNode archive() throws Exception {
        return validArray(get("/archive"));
    }

    JsonNode validArray(HttpResponse<String> res) throws Exception {
        assertEquals(200, res.statusCode(), res.body());
        JsonNode array = json.readTree(res.body());
        assertTrue(array.isArray(), res.body());
        for (JsonNode item : array) {
            valid(json.writeValueAsString(item));
        }
        return array;
    }

    HttpResponse<String> post(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    JsonNode valid(String body) throws Exception {
        List<Error> errors = ITEM.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + body);
        return json.readTree(body);
    }
}
