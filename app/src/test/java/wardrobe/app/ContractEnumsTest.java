package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Cut;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/**
 * The enums of schema {@code Item} in {@code api/openapi.yaml} list exactly the values of the domain enums, in the
 * same order. Read as text, without a YAML library: the block of {@code Item}, then for each property the first
 * {@code enum: [ … ]} inside that property. Properties not in the table are ignored.
 */
class ContractEnumsTest {

    private static final Map<String, Class<? extends Enum<?>>> PROPERTIES = new LinkedHashMap<>();

    static {
        PROPERTIES.put("type", ItemType.class);
        PROPERTIES.put("colour", Colour.class);
        PROPERTIES.put("pattern", Pattern.class);
        PROPERTIES.put("fabric", Fabric.class);
        PROPERTIES.put("seasons", Season.class);
        PROPERTIES.put("formality", Formality.class);
        PROPERTIES.put("status", ItemStatus.class);
        PROPERTIES.put("cut", Cut.class);
    }

    @Test
    void itemEnumsInTheContractAreTheDomainEnums() throws IOException {
        List<String> item = schemaBlock(contract(), "Item");
        for (Map.Entry<String, Class<? extends Enum<?>>> entry : PROPERTIES.entrySet()) {
            String property = entry.getKey();
            List<String> inContract = enumOf(item, property);
            List<String> inDomain = Arrays.stream(entry.getValue().getEnumConstants()).map(Enum::name).toList();
            assertEquals(inDomain, inContract, () -> "Item." + property + ": api/openapi.yaml lists " + inContract
                    + " but " + entry.getValue().getSimpleName() + " has " + inDomain);
        }
    }

    @Test
    void onlyTheItemSchemaIsRead() {
        String yaml = """
                components:
                  schemas:
                    Item:
                      type: object
                      properties:
                        id: { type: string }
                        colour:
                          type: string
                          enum: [BLACK, WHITE]
                        status: { type: string, enum: [ CLEAN , IN_WASH ] }
                    Other:
                      type: object
                      properties:
                        colour: { type: string, enum: [RED] }
                        fabric: { type: string, enum: [WOOL] }
                """;
        List<String> item = schemaBlock(yaml, "Item");
        assertEquals(List.of("BLACK", "WHITE"), enumOf(item, "colour"));
        assertEquals(List.of("CLEAN", "IN_WASH"), enumOf(item, "status"));
        assertEquals(List.of(), enumOf(item, "fabric"), "fabric exists only in Other");
        assertEquals(List.of(), enumOf(item, "id"), "id has no enum");
    }

    private static String contract() throws IOException {
        try (InputStream in = ContractEnumsTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            assertNotNull(in, "openapi.yaml is not on the test classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** From the line {@code "    <name>:"} to the next line indented by exactly four spaces, or the end. */
    static List<String> schemaBlock(String yaml, String name) {
        List<String> lines = yaml.lines().toList();
        int start = lines.indexOf("    " + name + ":");
        assertFalse(start < 0, "no schema " + name);
        int end = start + 1;
        while (end < lines.size() && !(indent(lines.get(end)) == 4 && !lines.get(end).isBlank())) {
            end++;
        }
        return lines.subList(start, end);
    }

    /**
     * The values of the first {@code enum: [ … ]} inside the property {@code name} of the schema's {@code properties},
     * or an empty list when the property is missing or has no enum.
     */
    static List<String> enumOf(List<String> block, String name) {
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
                for (int j = i; j < block.size(); j++) {
                    String inside = block.get(j);
                    if (j > i && !inside.isBlank() && indent(inside) <= propertyIndent) {
                        break;
                    }
                    int at = inside.indexOf("enum: [");
                    if (at >= 0) {
                        String values = inside.substring(at + "enum: [".length(), inside.indexOf(']', at));
                        return Arrays.stream(values.split(",")).map(String::strip).toList();
                    }
                }
                return List.of();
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
