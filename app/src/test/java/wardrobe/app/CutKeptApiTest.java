package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * ADR-0005: an item's {@code cut} survives every path that rebuilds the item — a status change, archive, the
 * archive list and restore — over real HTTP, every body checked against the contract. A path that rebuilt the item
 * with the short constructor would answer {@code UNKNOWN} here. Every test may change the seed catalogue, so the
 * context is thrown away after each one.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CutKeptApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema ITEM = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Item"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void statusChangeKeepsTheCut() throws Exception {
        HttpResponse<String> changed = send("PUT", "/items/striped-tee/status", "{\"status\": \"IN_WASH\"}");

        assertEquals(200, changed.statusCode(), changed.body());
        JsonNode item = valid(changed.body());
        assertEquals("IN_WASH", item.get("status").asString());
        assertEquals("TEE", item.get("cut").asString());
        assertEquals("TEE", ItemsApiTest.find(list("/items"), "striped-tee").get("cut").asString());
    }

    @Test
    void archiveKeepsTheCut() throws Exception {
        for (String[] idAndCut : List.of(new String[] {"striped-tee", "TEE"}, new String[] {"white-shirt", "SHIRT"})) {
            HttpResponse<String> archived = send("POST", "/items/" + idAndCut[0] + "/archive", null);

            assertEquals(200, archived.statusCode(), archived.body());
            assertEquals(idAndCut[1], valid(archived.body()).get("cut").asString(), idAndCut[0]);
        }
    }

    @Test
    void archiveListKeepsTheCut() throws Exception {
        for (String id : List.of("striped-tee", "white-shirt")) {
            assertEquals(200, send("POST", "/items/" + id + "/archive", null).statusCode(), id);
        }

        JsonNode archive = list("/archive");
        assertEquals("TEE", ItemsApiTest.find(archive, "striped-tee").get("cut").asString());
        assertEquals("SHIRT", ItemsApiTest.find(archive, "white-shirt").get("cut").asString());
    }

    @Test
    void restoreKeepsTheCut() throws Exception {
        for (String[] idAndCut : List.of(new String[] {"striped-tee", "TEE"}, new String[] {"white-shirt", "SHIRT"})) {
            String id = idAndCut[0];
            assertEquals(200, send("POST", "/items/" + id + "/archive", null).statusCode(), id);

            HttpResponse<String> restored = send("POST", "/archive/" + id + "/restore", null);

            assertEquals(200, restored.statusCode(), restored.body());
            assertEquals(idAndCut[1], valid(restored.body()).get("cut").asString(), id);
            assertEquals(idAndCut[1], ItemsApiTest.find(list("/items"), id).get("cut").asString(), id);
        }
    }

    HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** {@code GET path} answering an array, each element checked against {@code Item}. */
    JsonNode list(String path) throws Exception {
        HttpResponse<String> res = send("GET", path, null);
        assertEquals(200, res.statusCode(), res.body());
        JsonNode array = json.readTree(res.body());
        assertTrue(array.isArray(), res.body());
        for (JsonNode item : array) {
            valid(json.writeValueAsString(item));
        }
        return array;
    }

    JsonNode valid(String body) throws Exception {
        List<Error> errors = ITEM.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + body);
        return json.readTree(body);
    }
}
