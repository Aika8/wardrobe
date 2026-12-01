package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.annotation.DirtiesContext;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;

/**
 * The wiring later steps rely on: one {@link ChangeStatus} for the whole app, a server {@link Clock} in Almaty, and a
 * change made over HTTP is the one the catalogue bean holds. It changes {@code striped-tee}, so the context is thrown
 * away afterwards.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class StatusWiringTest {

    @LocalServerPort
    int port;

    @Autowired
    ApplicationContext context;

    @Autowired
    ItemCatalog catalog;

    @Autowired
    Clock clock;

    @Test
    void theContextHoldsExactlyOneChangeStatus() {
        assertEquals(1, context.getBeansOfType(ChangeStatus.class).size(),
                () -> "ChangeStatus beans: " + context.getBeansOfType(ChangeStatus.class).keySet());
    }

    @Test
    void theContextHoldsOneClockAndItTellsAlmatyTime() {
        assertEquals(1, context.getBeansOfType(Clock.class).size());
        assertEquals(ZoneId.of("Asia/Almaty"), clock.getZone());
    }

    @Test
    void aStatusChangeOverHttpIsSeenByTheCatalogueBean() throws Exception {
        ItemId tee = new ItemId("striped-tee");
        assertEquals(ItemStatus.CLEAN, catalog.find(tee).orElseThrow().status());

        HttpResponse<String> res = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items/striped-tee/status"))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("{\"status\": \"IN_WASH\"}")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(200, res.statusCode(), res.body());
        assertEquals(ItemStatus.IN_WASH, catalog.find(tee).orElseThrow().status());
    }
}
