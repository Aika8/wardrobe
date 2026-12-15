package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import wardrobe.domain.avatar.Measurements;
import wardrobe.domain.suggest.SuggestRequest;
import wardrobe.domain.trip.Trip;
import wardrobe.domain.wear.Price;
import wardrobe.domain.weather.Weather;

/**
 * Every numeric bound that {@code api/openapi.yaml} repeats from the domain equals the domain's named constant: the
 * {@code minimum:}/{@code maximum:} of each listed property (or parameter schema), and the {@code name low–high}
 * ranges (U+2013 dash) in the description of {@code Measurements}. A change to one side alone would make the server
 * refuse what the contract allows, or the reverse. A failure names the contract line and the constant.
 */
class ContractBoundsTest {

    /** One bound to check: where it is in the contract, which keyword, and the constant it must equal. */
    record Expected(String section, String block, String key, String bound, String constant, long value) {}

    private static final List<Expected> EXPECTED = List.of(
            new Expected("parameters", "Limit", "schema", "maximum", "SuggestRequest.MAX_LIMIT",
                    SuggestRequest.MAX_LIMIT),
            new Expected("parameters", "Celsius", "schema", "minimum", "Weather.MIN_CELSIUS", Weather.MIN_CELSIUS),
            new Expected("parameters", "Celsius", "schema", "maximum", "Weather.MAX_CELSIUS", Weather.MAX_CELSIUS),
            new Expected("parameters", "CelsiusRequired", "schema", "minimum", "Weather.MIN_CELSIUS",
                    Weather.MIN_CELSIUS),
            new Expected("parameters", "CelsiusRequired", "schema", "maximum", "Weather.MAX_CELSIUS",
                    Weather.MAX_CELSIUS),
            new Expected("schemas", "Weather", "celsius", "minimum", "Weather.MIN_CELSIUS", Weather.MIN_CELSIUS),
            new Expected("schemas", "Weather", "celsius", "maximum", "Weather.MAX_CELSIUS", Weather.MAX_CELSIUS),
            new Expected("schemas", "WeatherNeeds", "celsius", "minimum", "Weather.MIN_CELSIUS", Weather.MIN_CELSIUS),
            new Expected("schemas", "WeatherNeeds", "celsius", "maximum", "Weather.MAX_CELSIUS", Weather.MAX_CELSIUS),
            new Expected("schemas", "TripRequest", "days", "minimum", "Trip.MIN_DAYS", Trip.MIN_DAYS),
            new Expected("schemas", "TripRequest", "days", "maximum", "Trip.MAX_DAYS", Trip.MAX_DAYS),
            new Expected("schemas", "TripRequest", "minTemp", "minimum", "Trip.MIN_TEMP", Trip.MIN_TEMP),
            new Expected("schemas", "TripRequest", "minTemp", "maximum", "Trip.MAX_TEMP", Trip.MAX_TEMP),
            new Expected("schemas", "TripRequest", "maxTemp", "minimum", "Trip.MIN_TEMP", Trip.MIN_TEMP),
            new Expected("schemas", "TripRequest", "maxTemp", "maximum", "Trip.MAX_TEMP", Trip.MAX_TEMP),
            new Expected("schemas", "PriceRequest", "tenge", "maximum", "Price.MAX_TENGE", Price.MAX_TENGE),
            new Expected("schemas", "ItemPrice", "tenge", "maximum", "Price.MAX_TENGE", Price.MAX_TENGE),
            new Expected("schemas", "ItemCostPerWear", "tenge", "maximum", "Price.MAX_TENGE", Price.MAX_TENGE),
            new Expected("schemas", "ItemCostPerWear", "perWear", "maximum", "Price.MAX_TENGE", Price.MAX_TENGE));

    /** The {@code Measurements} description ranges: name → {constant names, low, high}. */
    private static final Map<String, Object[]> MEASUREMENTS = measurements();

    private static Map<String, Object[]> measurements() {
        Map<String, Object[]> m = new LinkedHashMap<>();
        m.put("height", new Object[] {"HEIGHT", Measurements.MIN_HEIGHT, Measurements.MAX_HEIGHT});
        m.put("shoulders", new Object[] {"SHOULDERS", Measurements.MIN_SHOULDERS, Measurements.MAX_SHOULDERS});
        m.put("chest", new Object[] {"CHEST", Measurements.MIN_CHEST, Measurements.MAX_CHEST});
        m.put("waist", new Object[] {"WAIST", Measurements.MIN_WAIST, Measurements.MAX_WAIST});
        m.put("hips", new Object[] {"HIPS", Measurements.MIN_HIPS, Measurements.MAX_HIPS});
        m.put("arm", new Object[] {"ARM", Measurements.MIN_ARM, Measurements.MAX_ARM});
        m.put("inseam", new Object[] {"INSEAM", Measurements.MIN_INSEAM, Measurements.MAX_INSEAM});
        return m;
    }

    /** A bound found in the contract: its 1-based line and its value. */
    record Found(int line, long value) {}

    private static final Pattern RANGE = Pattern.compile("\\b([a-z]+) (-?\\d+)–(-?\\d+)");

    @Test
    void everyBoundIsTheDomainConstant() throws IOException {
        List<String> problems = problems(contract(), EXPECTED);
        assertTrue(problems.isEmpty(), () -> String.join("\n", problems));
    }

    @Test
    void theMeasurementRangesAreTheDomainConstants() throws IOException {
        List<String> problems = measurementProblems(contract());
        assertTrue(problems.isEmpty(), () -> String.join("\n", problems));
    }

    @Test
    void aWrongBoundIsReportedWithItsLineAndConstant() {
        String yaml = """
                components:
                  parameters:
                    Days:
                      name: days
                      schema: { type: integer, minimum: 1, maximum: 61 }
                  schemas:
                    Plan:
                      type: object
                      properties:
                        other: { type: integer, maximum: 60 }
                        days:
                          type: integer
                          minimum: 1
                          maximum: 60
                    Free:
                      properties:
                        days: { type: integer }
                """;
        List<String> problems = problems(yaml, List.of(
                new Expected("parameters", "Days", "schema", "maximum", "Trip.MAX_DAYS", Trip.MAX_DAYS),
                new Expected("schemas", "Plan", "days", "maximum", "Trip.MAX_DAYS", Trip.MAX_DAYS),
                new Expected("schemas", "Plan", "days", "minimum", "Trip.MIN_DAYS", Trip.MIN_DAYS),
                new Expected("schemas", "Free", "days", "maximum", "Trip.MAX_DAYS", Trip.MAX_DAYS)));
        assertEquals(List.of(
                "api/openapi.yaml:5 parameters Days.schema maximum is 61 but Trip.MAX_DAYS is 60",
                "api/openapi.yaml:17 schemas Free.days has no maximum; Trip.MAX_DAYS is 60"), problems);
    }

    @Test
    void aWrongMeasurementRangeIsReportedWithItsLineAndConstants() {
        String yaml = """
                components:
                  schemas:
                    Measurements:
                      description: |
                        A figure. Ranges (inclusive): height 1300–2200, shoulders 300–600, chest 600–1600,
                        waist 450–1500, hips 650–1700, arm 450–801, inseam 600–1000.
                      properties:
                        height: { type: integer }
                """;
        assertEquals(List.of("api/openapi.yaml:6 Measurements arm is 450–801 but Measurements.MIN_ARM…MAX_ARM is"
                + " 450–800"), measurementProblems(yaml));
        String missing = yaml.replace("450–801", "450–800").replace("inseam 600–1000", "inseam unknown");
        assertEquals(List.of("api/openapi.yaml: Measurements description has no range for inseam; "
                + "Measurements.MIN_INSEAM…MAX_INSEAM is 600–1000"), measurementProblems(missing));
    }

    static List<String> problems(String yaml, List<Expected> expected) {
        List<String> lines = yaml.lines().toList();
        List<String> problems = new ArrayList<>();
        for (Expected e : expected) {
            int start = blockStart(lines, e.section(), e.block());
            if (start < 0) {
                problems.add("api/openapi.yaml: no " + e.section() + " " + e.block() + "; " + e.constant()
                        + " is " + e.value());
                continue;
            }
            Found found = bound(lines, start, e.key(), e.bound());
            String where = e.section() + " " + e.block() + "." + e.key();
            if (found == null) {
                int keyLine = keyLine(lines, start, e.key());
                problems.add("api/openapi.yaml:" + (keyLine < 0 ? "" : String.valueOf(keyLine + 1)) + " " + where
                        + " has no " + e.bound() + "; " + e.constant() + " is " + e.value());
            } else if (found.value() != e.value()) {
                problems.add("api/openapi.yaml:" + found.line() + " " + where + " " + e.bound() + " is "
                        + found.value() + " but " + e.constant() + " is " + e.value());
            }
        }
        return problems;
    }

    static List<String> measurementProblems(String yaml) {
        List<String> lines = yaml.lines().toList();
        int start = blockStart(lines, "schemas", "Measurements");
        assertTrue(start >= 0, "api/openapi.yaml has no schemas Measurements");
        int end = blockEnd(lines, start);
        Map<String, int[]> ranges = new LinkedHashMap<>();
        Map<String, Integer> lineOf = new LinkedHashMap<>();
        boolean inDescription = false;
        for (int i = start + 1; i < end; i++) {
            String line = lines.get(i);
            if (indent(line) == 6) {
                inDescription = line.trim().startsWith("description:");
            }
            if (!inDescription) {
                continue;
            }
            Matcher m = RANGE.matcher(line);
            while (m.find()) {
                ranges.put(m.group(1), new int[] {Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))});
                lineOf.put(m.group(1), i + 1);
            }
        }
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, Object[]> entry : MEASUREMENTS.entrySet()) {
            String name = entry.getKey();
            String suffix = (String) entry.getValue()[0];
            int low = (Integer) entry.getValue()[1];
            int high = (Integer) entry.getValue()[2];
            String constants = "Measurements.MIN_" + suffix + "…MAX_" + suffix + " is " + low + "–" + high;
            int[] range = ranges.get(name);
            if (range == null) {
                problems.add("api/openapi.yaml: Measurements description has no range for " + name + "; "
                        + constants);
            } else if (range[0] != low || range[1] != high) {
                problems.add("api/openapi.yaml:" + lineOf.get(name) + " Measurements " + name + " is " + range[0]
                        + "–" + range[1] + " but " + constants);
            }
        }
        return problems;
    }

    /** The 0-based line of {@code    name:} under {@code  section:} of {@code components}, or -1. */
    private static int blockStart(List<String> lines, String section, String name) {
        int sectionLine = lines.indexOf("  " + section + ":");
        if (sectionLine < 0) {
            return -1;
        }
        for (int i = sectionLine + 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (!line.isBlank() && indent(line) <= 2) {
                return -1;
            }
            if (line.equals("    " + name + ":")) {
                return i;
            }
        }
        return -1;
    }

    /** The 0-based line after the block that starts at {@code start}. */
    private static int blockEnd(List<String> lines, int start) {
        int own = indent(lines.get(start));
        int i = start + 1;
        while (i < lines.size() && (lines.get(i).isBlank() || indent(lines.get(i)) > own)) {
            i++;
        }
        return i;
    }

    /** The 0-based line of {@code key:} directly in the block's properties (or the parameter's own keys), or -1. */
    private static int keyLine(List<String> lines, int start, String key) {
        int end = blockEnd(lines, start);
        Pattern own = Pattern.compile("^ {6}(?: {2})?" + Pattern.quote(key) + ":(?: |$)");
        for (int i = start + 1; i < end; i++) {
            if (own.matcher(lines.get(i)).find()) {
                return i;
            }
        }
        return -1;
    }

    /** The bound written on the key's line or on the lines nested under it, or null. */
    private static Found bound(List<String> lines, int start, String key, String bound) {
        int keyLine = keyLine(lines, start, key);
        if (keyLine < 0) {
            return null;
        }
        Pattern value = Pattern.compile("\\b" + bound + ":\\s*(-?\\d+)");
        int end = blockEnd(lines, keyLine);
        for (int i = keyLine; i < end; i++) {
            Matcher m = value.matcher(lines.get(i));
            if (m.find()) {
                return new Found(i + 1, Long.parseLong(m.group(1)));
            }
        }
        return null;
    }

    private static int indent(String line) {
        int i = 0;
        while (i < line.length() && line.charAt(i) == ' ') {
            i++;
        }
        return i;
    }

    private static String contract() throws IOException {
        try (InputStream in = ContractBoundsTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            assertNotNull(in, "openapi.yaml is not on the test classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
