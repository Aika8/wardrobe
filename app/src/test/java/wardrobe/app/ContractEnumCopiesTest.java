package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/**
 * Every inline copy of an item enum anywhere in {@code api/openapi.yaml} lists exactly the values of the domain enum,
 * in order (the contract repeats them on purpose, DECISIONS.md WR-084). A list is recognised by a marker value it
 * contains: {@code TOP} → {@link ItemType}, {@code WINTER} → {@link Season}, {@code SMART_CASUAL} →
 * {@link Formality}, {@code IN_REPAIR} → {@link ItemStatus}, {@code NAVY} → {@link Colour}, {@code PRINTED} →
 * {@link Pattern}, {@code SYNTHETIC} → {@link Fabric}; colour, pattern and fabric may also be the enum without
 * {@code UNKNOWN}. A trailing {@code null} (the JSON null of a {@code [string, 'null']} field) is not a value and is
 * left out before comparing. The {@code TripReturnLine.status} list is {@code ItemStatus.ON_TRIP.next()}.
 */
class ContractEnumCopiesTest {

    /** One {@code enum: [ … ]} list: the 1-based line it starts on and its values, quotes and a trailing null removed. */
    record EnumList(int line, List<String> values) {}

    @Test
    void everyCopyOfAnItemEnumIsTheDomainEnum() throws IOException {
        List<String> problems = problems(contract());
        assertTrue(problems.isEmpty(), () -> "api/openapi.yaml:\n" + String.join("\n", problems));
    }

    @Test
    void theTripReturnStatusesAreTheDomainTable() throws IOException {
        String yaml = contract();
        List<String> block = ContractEnumsTest.schemaBlock(yaml, "TripReturnLine");
        int offset = yaml.lines().toList().indexOf("    TripReturnLine:");
        List<EnumList> lists = enumLists(String.join("\n", block));
        assertEquals(1, lists.size(), "TripReturnLine has exactly one enum (status)");
        EnumList status = lists.get(0);
        List<String> table = ItemStatus.ON_TRIP.next().stream().sorted().map(Enum::name).toList();
        assertEquals(table, status.values(), () -> "TripReturnLine.status at line " + (offset + status.line())
                + " lists " + status.values() + " but ItemStatus.ON_TRIP.next() is " + table);
    }

    @Test
    void aWrongCopyIsReportedWithItsLine() {
        String yaml = """
                components:
                  schemas:
                    Good:
                      properties:
                        type: { type: string, enum: [TOP, BOTTOM, DRESS, OUTERWEAR, SHOES, ACCESSORY] }
                        colour:
                          type: string
                          enum: [BLACK, WHITE, GREY, NAVY, BEIGE, BROWN, RED, PINK, ORANGE, YELLOW, GREEN, BLUE,
                                 PURPLE]
                        maybe: { type: [string, 'null'], enum: [SPORT, CASUAL, SMART_CASUAL, BUSINESS, FORMAL, null] }
                        other: { type: string, enum: [OFFICE, WEEKEND] }
                    Bad:
                      properties:
                        type: { type: string, enum: [TOP, BOTTOM] }
                """;
        List<EnumList> lists = enumLists(yaml);
        assertEquals(5, lists.size());
        assertEquals(8, lists.get(1).line(), "a list spanning two lines starts where it opens");
        assertEquals(Arrays.stream(Colour.values()).map(Enum::name).filter(v -> !v.equals("UNKNOWN")).toList(),
                lists.get(1).values());
        assertEquals(List.of("SPORT", "CASUAL", "SMART_CASUAL", "BUSINESS", "FORMAL"), lists.get(2).values());

        List<String> problems = problems(yaml);
        assertEquals(1, problems.size(), () -> String.join("\n", problems));
        String problem = problems.get(0);
        assertTrue(problem.startsWith("line 14:"), problem);
        assertTrue(problem.contains("[TOP, BOTTOM]"), problem);
        assertTrue(problem.contains("ItemType"), problem);
        assertTrue(problem.contains("[TOP, BOTTOM, DRESS, OUTERWEAR, SHOES, ACCESSORY]"), problem);
    }

    private static List<String> problems(String yaml) {
        List<String> problems = new ArrayList<>();
        for (EnumList list : enumLists(yaml)) {
            check(list, "TOP", ItemType.class, false, problems);
            check(list, "WINTER", Season.class, false, problems);
            check(list, "SMART_CASUAL", Formality.class, false, problems);
            check(list, "IN_REPAIR", ItemStatus.class, false, problems);
            check(list, "NAVY", Colour.class, true, problems);
            check(list, "PRINTED", Pattern.class, true, problems);
            check(list, "SYNTHETIC", Fabric.class, true, problems);
        }
        return problems;
    }

    private static void check(EnumList list, String marker, Class<? extends Enum<?>> type, boolean mayLackUnknown,
            List<String> problems) {
        if (!list.values().contains(marker)) {
            return;
        }
        List<String> whole = Arrays.stream(type.getEnumConstants()).map(Enum::name).toList();
        List<String> withoutUnknown = whole.stream().filter(v -> !v.equals("UNKNOWN")).toList();
        if (list.values().equals(whole) || (mayLackUnknown && list.values().equals(withoutUnknown))) {
            return;
        }
        problems.add("line " + list.line() + ": lists " + list.values() + " but " + type.getSimpleName() + " has "
                + whole + (mayLackUnknown ? " (or without UNKNOWN: " + withoutUnknown + ")" : ""));
    }

    /** Every {@code enum: [ … ]} in the text, in order; a list may run over several lines up to its {@code ]}. */
    static List<EnumList> enumLists(String yaml) {
        List<EnumList> lists = new ArrayList<>();
        String marker = "enum: [";
        int at = yaml.indexOf(marker);
        while (at >= 0) {
            int open = at + marker.length();
            int close = yaml.indexOf(']', open);
            assertTrue(close >= 0, "an enum list is not closed");
            int line = (int) yaml.substring(0, at).chars().filter(c -> c == '\n').count() + 1;
            List<String> values = new ArrayList<>(Arrays.stream(yaml.substring(open, close).split(","))
                    .map(v -> v.strip().replace("'", "").replace("\"", ""))
                    .filter(v -> !v.isEmpty())
                    .toList());
            if (!values.isEmpty() && values.get(values.size() - 1).equals("null")) {
                values.remove(values.size() - 1);
            }
            lists.add(new EnumList(line, List.copyOf(values)));
            at = yaml.indexOf(marker, close);
        }
        return lists;
    }

    private static String contract() throws IOException {
        try (InputStream in = ContractEnumCopiesTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            assertNotNull(in, "openapi.yaml is not on the test classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
