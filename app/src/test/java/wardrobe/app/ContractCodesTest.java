package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import wardrobe.domain.avatar.FitNote;
import wardrobe.domain.buy.BuyVerdict;
import wardrobe.domain.match.ReasonCode;
import wardrobe.domain.outfit.WhyLine;
import wardrobe.domain.suggest.RankCriterion;
import wardrobe.domain.weather.Outerwear;
import wardrobe.domain.weather.WeatherBand;

/**
 * The verdict and answer codes in {@code api/openapi.yaml} list exactly the values of the Java enums, in the same
 * order: the client words these codes itself, so a code the enum gains without the contract would reach it
 * unannounced. Read as text, without a YAML library: the block of the schema, then the first {@code enum: [ … ]}
 * inside the property's block; the list may span lines.
 */
class ContractCodesTest {

    private record Pair(String schema, String property, Class<? extends Enum<?>> javaEnum) {}

    private static final List<Pair> PAIRS = List.of(
            new Pair("WhyLine", "code", ReasonCode.class),
            new Pair("WhyLine", "rule", WhyLine.Rule.class),
            new Pair("BuyCheck", "answer", BuyVerdict.Answer.class),
            new Pair("BuyReason", "code", BuyVerdict.BuyReason.Code.class),
            new Pair("ScoreLine", "criterion", RankCriterion.class),
            new Pair("FitNote", "kind", FitNote.Kind.class),
            new Pair("FitNote", "part", FitNote.Part.class),
            new Pair("WeatherNeeds", "band", WeatherBand.class),
            new Pair("WeatherNeeds", "outerwear", Outerwear.class));

    @Test
    void codesInTheContractAreTheJavaEnums() throws IOException {
        String yaml = contract();
        Stream<Executable> checks = PAIRS.stream().map(pair -> () -> {
            List<String> inContract = enumOf(schemaBlock(yaml, pair.schema()), pair.property());
            List<String> inJava = Arrays.stream(pair.javaEnum().getEnumConstants()).map(Enum::name).toList();
            assertEquals(inJava, inContract, () -> pair.schema() + "." + pair.property() + ": api/openapi.yaml lists "
                    + inContract + " but " + pair.javaEnum().getName() + " has " + inJava);
        });
        assertAll(checks);
    }

    @Test
    void theEnumIsReadInsideThePropertyOnlyAndMaySpanLines() {
        String yaml = """
                components:
                  schemas:
                    Line:
                      type: object
                      properties:
                        id: { type: string }
                        code:
                          type: string
                          enum: [A, B,
                                 C , D]
                          description: x
                        rule: { type: string, enum: [ X , Y ] }
                        goes: { type: boolean }
                        items:
                          type: array
                          items: { type: string, enum: [NOT_MINE] }
                    Other:
                      type: object
                      properties:
                        kind: { type: string, enum: [Z] }
                """;
        List<String> line = schemaBlock(yaml, "Line");
        assertEquals(List.of("A", "B", "C", "D"), enumOf(line, "code"));
        assertEquals(List.of("X", "Y"), enumOf(line, "rule"));
        assertEquals(List.of(), enumOf(line, "goes"), "goes has no enum; the next property's is not taken");
        assertEquals(List.of("NOT_MINE"), enumOf(line, "items"), "the first enum inside the property's block");
        assertEquals(List.of(), enumOf(line, "kind"), "kind exists only in Other");
        assertEquals(List.of(), enumOf(line, "missing"));
    }

    private static String contract() throws IOException {
        try (InputStream in = ContractCodesTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            assertNotNull(in, "openapi.yaml is not on the test classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** From the line {@code "    <name>:"} to the next non-blank line indented by four spaces or less, or the end. */
    private static List<String> schemaBlock(String yaml, String name) {
        List<String> lines = yaml.lines().toList();
        int start = lines.indexOf("    " + name + ":");
        assertFalse(start < 0, "no schema " + name);
        int end = start + 1;
        while (end < lines.size() && (lines.get(end).isBlank() || indent(lines.get(end)) > 4)) {
            end++;
        }
        return lines.subList(start, end);
    }

    /**
     * The values of the first {@code enum: [ … ]} inside the block of property {@code name} under the schema's
     * {@code properties}, the list possibly spanning lines; empty when the property is missing or has no enum.
     */
    private static List<String> enumOf(List<String> block, String name) {
        int properties = -1;
        for (int i = 0; i < block.size(); i++) {
            if (block.get(i).strip().equals("properties:")) {
                properties = i;
                break;
            }
        }
        if (properties < 0) {
            return List.of();
        }
        int propertyIndent = indent(block.get(properties)) + 2;
        for (int i = properties + 1; i < block.size(); i++) {
            String line = block.get(i);
            if (line.isBlank()) {
                continue;
            }
            if (indent(line) < propertyIndent) {
                break;
            }
            if (indent(line) == propertyIndent && line.strip().startsWith(name + ":")) {
                int end = i + 1;
                while (end < block.size() && (block.get(end).isBlank() || indent(block.get(end)) > propertyIndent)) {
                    end++;
                }
                String property = String.join("\n", block.subList(i, end));
                int at = property.indexOf("enum: [");
                if (at < 0) {
                    return List.of();
                }
                int close = property.indexOf(']', at);
                assertFalse(close < 0, "unclosed enum list in property " + name);
                String values = property.substring(at + "enum: [".length(), close);
                return Arrays.stream(values.split(",")).map(String::strip).toList();
            }
        }
        return List.of();
    }

    private static int indent(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') {
            n++;
        }
        return n;
    }
}
