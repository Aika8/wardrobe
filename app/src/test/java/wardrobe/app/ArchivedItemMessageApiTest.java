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
 * An id that is in the archive keeps 404 {@code UNKNOWN_ITEM} on every path that looks it up, but the message says
 * it is archived instead of saying it does not exist; an id that is nowhere keeps "no item with id …". The test
 * runs on the {@code sample} wardrobe (where the white office shirt lives) and archives from it, so its context is thrown away after each test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("sample")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ArchivedItemMessageApiTest {

    static final Schema ERROR = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    static final String ID = "office-white-cotton-shirt";
    static final String ARCHIVED = "item " + ID + " is in the archive; restore it first";

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void everyLookupOfAnArchivedIdSaysItIsInTheArchive() throws Exception {
        HttpResponse<String> archived = send("POST", "/items/" + ID + "/archive", null);
        assertEquals(200, archived.statusCode(), archived.body());

        assertArchived(send("POST", "/items/" + ID + "/archive", null));
        assertArchived(send("PUT", "/items/" + ID + "/status", "{\"status\": \"IN_WASH\"}"));
        assertArchived(send("GET", "/items/" + ID, null));
        assertArchived(send("GET", "/items/" + ID + "/matches", null));
        assertArchived(send("POST", "/wear", "{\"items\": [\"" + ID + "\"]}"));
    }

    @Test
    void anIdThatIsNowhereStillHasNoItem() throws Exception {
        assertError(send("GET", "/items/no-such-thing", null), "no item with id no-such-thing");
    }

    @Test
    void afterRestoreTheItemIsFoundAgain() throws Exception {
        assertEquals(200, send("POST", "/items/" + ID + "/archive", null).statusCode());
        assertEquals(200, send("POST", "/archive/" + ID + "/restore", null).statusCode());
        HttpResponse<String> item = send("GET", "/items/" + ID, null);
        assertEquals(200, item.statusCode(), item.body());
    }

    void assertArchived(HttpResponse<String> res) throws Exception {
        assertError(res, ARCHIVED);
    }

    void assertError(HttpResponse<String> res, String message) throws Exception {
        assertEquals(404, res.statusCode(), res.body());
        List<Error> errors = ERROR.validate(res.body(), InputFormat.JSON);
        assertEquals(List.of(), errors, res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("UNKNOWN_ITEM", error.get("code").asString(), res.body());
        assertEquals(message, error.get("message").asString(), res.body());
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
}
