package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code POST /archive/{id}/restore} for an id that hangs in the wardrobe keeps 404 {@code UNKNOWN_ITEM} but says the
 * item is in the wardrobe; an id that is nowhere keeps "no item with id …"; an archived item is still restored. Runs
 * on the {@code sample} wardrobe and archives from it, so its context is thrown away after each test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("sample")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class RestoreActiveItemApiTest {

    static final Schema ERROR = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    static final String ID = "office-blue-cotton-shirt";

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void restoringAnActiveItemSaysItIsInTheWardrobe() throws Exception {
        assertError(post("/archive/" + ID + "/restore"),
                "item " + ID + " is not in the archive; it is in the wardrobe");
        assertEquals(200, get("/items/" + ID).statusCode());
    }

    @Test
    void restoringAnIdThatIsNowhereStillHasNoItem() throws Exception {
        assertError(post("/archive/no-such-thing/restore"), "no item with id no-such-thing");
    }

    @Test
    void restoringAnArchivedItemStillAnswers200() throws Exception {
        assertEquals(200, post("/items/" + ID + "/archive").statusCode());
        HttpResponse<String> restored = post("/archive/" + ID + "/restore");
        assertEquals(200, restored.statusCode(), restored.body());
        assertEquals(ID, json.readTree(restored.body()).get("id").asString());
    }

    @Test
    void aSecondRestoreSaysItIsInTheWardrobe() throws Exception {
        assertEquals(200, post("/items/" + ID + "/archive").statusCode());
        assertEquals(200, post("/archive/" + ID + "/restore").statusCode());
        assertError(post("/archive/" + ID + "/restore"),
                "item " + ID + " is not in the archive; it is in the wardrobe");
    }

    void assertError(HttpResponse<String> res, String message) throws Exception {
        assertEquals(404, res.statusCode(), res.body());
        List<Error> errors = ERROR.validate(res.body(), InputFormat.JSON);
        assertEquals(List.of(), errors, res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("UNKNOWN_ITEM", error.get("code").asString(), res.body());
        assertEquals(message, error.get("message").asString(), res.body());
    }

    HttpResponse<String> post(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
