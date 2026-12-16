package wardrobe.app.web;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.DeserializationConfig;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.deser.ValueDeserializerModifier;
import tools.jackson.databind.deser.std.DelegatingDeserializer;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.type.LogicalType;

/**
 * Request bodies are read as strictly as {@code api/openapi.yaml} describes them, in this one place for every
 * endpoint: a field the contract does not name is refused ({@code additionalProperties: false}), and a number or a
 * boolean where the contract says string (an item id such as {@code 5}) is refused instead of being turned into
 * {@code "5"}. An enum value (an item status, a card's type or colour) is only its name: a number or a string of
 * digits is refused instead of being read as the enum's index (with {@link EnumFeature#FAIL_ON_NUMBERS_FOR_ENUMS}
 * Jackson also skips its quoted-index path, so {@code "1"} is refused as an unknown name; AUTO-20261214-2), and a
 * name with leading or trailing whitespace ({@code "IN_WASH "}) is refused instead of being trimmed and applied
 * ({@link ExactEnumName}; AUTO-20261214-7). All of these come out as an unreadable body, answered 400 {@code Error} by {@link ApiErrors} (or the
 * endpoint's own advice). Undo: delete this class (DECISIONS.md, AUTO-20261130-2, AUTO-20261214-7).
 */
@Configuration(proxyBeanMethods = false)
public class StrictJson {

    @Bean
    JsonMapperBuilderCustomizer strictRequestBodies() {
        return builder -> builder
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .withCoercionConfig(LogicalType.Textual, config -> config
                        .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail))
                .enable(EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .withCoercionConfig(LogicalType.Enum, config -> config
                        .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail))
                .addModule(new SimpleModule("strict-enum-names").setDeserializerModifier(new ValueDeserializerModifier() {
                    @Override
                    public ValueDeserializer<?> modifyEnumDeserializer(DeserializationConfig config, JavaType type,
                            BeanDescription.Supplier description, ValueDeserializer<?> deserializer) {
                        return new ExactEnumName(deserializer);
                    }
                }));
    }

    /**
     * Jackson's enum reader (3.1, {@code EnumDeserializer._fromString}) trims a string it cannot find and looks it up
     * again, with no feature to turn that off. This wrapper refuses such a string before the enum reader sees it, so
     * only an exact name (the contract's enum lists) is read; everything else is left to the enum reader.
     */
    static final class ExactEnumName extends DelegatingDeserializer {

        ExactEnumName(ValueDeserializer<?> enumReader) {
            super(enumReader);
        }

        @Override
        protected ValueDeserializer<?> newDelegatingInstance(ValueDeserializer<?> enumReader) {
            return new ExactEnumName(enumReader);
        }

        @Override
        public Object deserialize(JsonParser p, DeserializationContext ctxt) {
            if (p.hasToken(JsonToken.VALUE_STRING)) {
                String name = p.getString();
                if (!name.equals(name.trim())) {
                    return ctxt.handleWeirdStringValue(handledType(), name,
                            "not one of the exact names: leading or trailing whitespace");
                }
            }
            return super.deserialize(p, ctxt);
        }
    }
}
