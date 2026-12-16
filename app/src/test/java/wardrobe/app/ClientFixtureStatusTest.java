package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemStatus;

/**
 * The client's fixture items ({@code client/src/fixtures/items.ts}, WR-101) write {@code next} out by hand; this test
 * pins every such list to the one status table, {@link ItemStatus#next()}, in enum order as {@code ItemView} sends it.
 * The client does not compute {@code next} itself, so the status rule lives in one place (AUTO-20261203-7).
 */
class ClientFixtureStatusTest {

    /** At least this many fixture objects must be read, so a reader that finds nothing cannot pass. */
    private static final int MIN_FIXTURES = 20;

    /** One fixture object: its id, status and the {@code next} list as written. */
    record Fixture(String id, String status, List<String> next) {}

    private static final Pattern OBJECT = Pattern.compile("\\{([^{}]*)}");
    private static final Pattern ID = Pattern.compile("\\bid:\\s*'([^']*)'");
    private static final Pattern STATUS = Pattern.compile("\\bstatus:\\s*'([^']*)'");
    private static final Pattern NEXT = Pattern.compile("\\bnext:\\s*\\[([^\\]]*)]");

    @Test
    void everyFixtureOffersTheMovesOfTheServerStatusTable() throws IOException {
        List<Fixture> fixtures = read(fixtureFile());
        assertTrue(fixtures.size() >= MIN_FIXTURES,
                () -> "expected at least " + MIN_FIXTURES + " fixture items in client/src/fixtures/items.ts, read "
                        + fixtures.size());
        List<String> problems = problems(fixtures);
        assertTrue(problems.isEmpty(), () -> "client/src/fixtures/items.ts:\n" + String.join("\n", problems));
    }

    @Test
    void aFixtureOfferingAMoveTheTableForbidsIsReported() {
        List<Fixture> fixtures = read(
                "{ id: 'odd-tee', name: 'x', type: 'TOP', status: 'IN_WASH', wearable: false, next: ['CLEAN', 'ON_TRIP'] },");
        assertEquals(1, fixtures.size());
        List<String> problems = problems(fixtures);
        assertEquals(1, problems.size(), problems::toString);
        String problem = problems.get(0);
        assertTrue(problem.contains("odd-tee"), problem);
        assertTrue(problem.contains("[CLEAN, ON_TRIP]"), problem);
        assertTrue(problem.contains("[CLEAN, IN_REPAIR]"), problem);
    }

    @Test
    void textWithoutFixtureObjectsReadsNothing() {
        assertEquals(List.of(), read("import { type Item, parseItems } from '../items.ts';\n"));
    }

    private static String fixtureFile() throws IOException {
        Path file = Path.of(System.getProperty("user.dir")).resolve("../client/src/fixtures/items.ts").normalize();
        assertTrue(Files.isRegularFile(file), () -> "client fixture file not found: " + file);
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    /**
     * Every object between {@code {} and {@code }} that has an {@code id: '…'}; such an object must also carry a
     * status and a {@code next} list, or the reader fails naming the id.
     */
    static List<Fixture> read(String text) {
        List<Fixture> fixtures = new ArrayList<>();
        Matcher object = OBJECT.matcher(text);
        while (object.find()) {
            String body = object.group(1);
            Matcher id = ID.matcher(body);
            if (!id.find()) {
                continue;
            }
            Matcher status = STATUS.matcher(body);
            Matcher next = NEXT.matcher(body);
            assertTrue(status.find(), () -> "fixture '" + id.group(1) + "' has no status");
            assertTrue(next.find(), () -> "fixture '" + id.group(1) + "' has no next list");
            List<String> values = Arrays.stream(next.group(1).split(","))
                    .map(String::strip)
                    .filter(s -> !s.isEmpty())
                    .map(s -> s.replace("'", ""))
                    .toList();
            fixtures.add(new Fixture(id.group(1), status.group(1), values));
        }
        return fixtures;
    }

    /** One line per fixture whose {@code next} differs from {@code ItemStatus.valueOf(status).next()} in enum order. */
    static List<String> problems(List<Fixture> fixtures) {
        List<String> problems = new ArrayList<>();
        for (Fixture f : fixtures) {
            List<String> expected = ItemStatus.valueOf(f.status()).next().stream()
                    .sorted()
                    .map(Enum::name)
                    .toList();
            if (!expected.equals(f.next())) {
                problems.add("fixture '" + f.id() + "' (status " + f.status() + ") has next " + f.next()
                        + ", the server sends " + expected);
            }
        }
        return problems;
    }
}
