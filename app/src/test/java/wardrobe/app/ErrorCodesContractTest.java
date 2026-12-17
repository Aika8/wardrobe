package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every error code the server builds an {@code ErrorView} with is in the contract's {@code Error.code} enum, and every
 * code of that enum is one the server builds: the client words these codes itself, so a code added on one side only
 * reaches it unannounced or is waited for in vain. The codes live as string constants spread over the web classes, so
 * this reads their sources as text: (a) {@code static final String NAME = "NAME"} constants whose name equals their
 * value, and (b) literal first arguments of {@code new ErrorView("…"}. The contract is read as text too, without a YAML
 * library.
 */
class ErrorCodesContractTest {

    private static final Path WEB = Path.of(System.getProperty("user.dir"))
            .resolve("src/main/java/wardrobe/app/web").toAbsolutePath().normalize();

    private static final Pattern CONSTANT =
            Pattern.compile("static\\s+final\\s+String\\s+([A-Z][A-Z0-9_]*)\\s*=\\s*\"([^\"]*)\"\\s*;");
    private static final Pattern LITERAL = Pattern.compile("new\\s+ErrorView\\s*\\(\\s*\"([^\"]*)\"");

    @Test
    void serverCodesAndContractCodesAreTheSame() throws IOException {
        Map<String, Set<String>> inJava = new TreeMap<>();
        try (Stream<Path> files = Files.list(WEB)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String name = WEB.getParent().getParent().getParent().relativize(file).toString();
                for (String code : codesIn(Files.readString(file))) {
                    inJava.computeIfAbsent(code, c -> new TreeSet<>()).add("app/src/main/java/" + name);
                }
            }
        }
        assertFalse(inJava.isEmpty(), "no error codes found under " + WEB + "; the test reads the wrong place");
        List<String> inContract = errorCodes(contract());
        assertFalse(inContract.isEmpty(), "no Error.code enum found in api/openapi.yaml");

        List<String> problems = new ArrayList<>();
        inJava.forEach((code, files) -> {
            if (!inContract.contains(code)) {
                problems.add(code + " is sent by " + files + " but is not in Error.code of api/openapi.yaml");
            }
        });
        for (String code : inContract) {
            if (!inJava.containsKey(code)) {
                problems.add(code + " is in Error.code of api/openapi.yaml but no file under app/src/main/java/"
                        + "wardrobe/app/web builds an ErrorView with it");
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void codesAreTakenFromNamedConstantsAndLiteralFirstArguments() {
        String source = """
                class X {
                    static final String UNKNOWN_ITEM = "UNKNOWN_ITEM";
                    private static final String TENGE = "tenge";
                    static final String BODY = "{\\"code\\":\\"" + ErrorView.BAD_REQUEST + "\\"}";
                    ErrorView a() { return new ErrorView("SPELLED_OUT", "message"); }
                    ErrorView b() { return new ErrorView(ErrorView.BAD_REQUEST, "the body must be \\"JSON\\""); }
                    ErrorView c() { return new ErrorView(
                            "ON_NEXT_LINE", "m"); }
                }
                """;
        assertEquals(Set.of("UNKNOWN_ITEM", "SPELLED_OUT", "ON_NEXT_LINE"), codesIn(source));
    }

    @Test
    void theContractEnumIsReadFromTheErrorSchemaOnly() {
        String yaml = """
                components:
                  schemas:
                    WhyLine:
                      type: object
                      properties:
                        code: { type: string, enum: [NOT_AN_ERROR] }
                    Error:
                      type: object
                      properties:
                        code: { type: string, enum: [A, B ,C] }
                        message: { type: string }
                    After:
                      properties:
                        code: { type: string, enum: [ALSO_NOT] }
                """;
        assertEquals(List.of("A", "B", "C"), errorCodes(yaml));
    }

    private static Set<String> codesIn(String source) {
        Set<String> codes = new LinkedHashSet<>();
        Matcher constant = CONSTANT.matcher(source);
        while (constant.find()) {
            if (constant.group(1).equals(constant.group(2))) {
                codes.add(constant.group(1));
            }
        }
        Matcher literal = LITERAL.matcher(source);
        while (literal.find()) {
            codes.add(literal.group(1));
        }
        return codes;
    }

    private static String contract() throws IOException {
        try (InputStream in = ErrorCodesContractTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            assertNotNull(in, "openapi.yaml is not on the test classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** The first {@code enum: [ … ]} on the {@code code:} property line(s) of schema {@code Error}. */
    private static List<String> errorCodes(String yaml) {
        List<String> lines = yaml.lines().toList();
        int start = lines.indexOf("    Error:");
        if (start < 0) {
            return List.of();
        }
        int end = start + 1;
        while (end < lines.size() && (lines.get(end).isBlank() || indent(lines.get(end)) > 4)) {
            end++;
        }
        List<String> block = lines.subList(start + 1, end);
        for (int i = 0; i < block.size(); i++) {
            if (!block.get(i).strip().startsWith("code:")) {
                continue;
            }
            int propertyIndent = indent(block.get(i));
            int stop = i + 1;
            while (stop < block.size()
                    && (block.get(stop).isBlank() || indent(block.get(stop)) > propertyIndent)) {
                stop++;
            }
            String property = String.join("\n", block.subList(i, stop));
            int at = property.indexOf("enum: [");
            if (at < 0) {
                return List.of();
            }
            int close = property.indexOf(']', at);
            assertFalse(close < 0, "unclosed enum list in Error.code");
            return Arrays.stream(property.substring(at + "enum: [".length(), close).split(","))
                    .map(String::strip).toList();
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
