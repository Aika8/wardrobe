package wardrobe.app.web;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.type.LogicalType;

/**
 * Request bodies are read as strictly as {@code api/openapi.yaml} describes them, in this one place for every
 * endpoint: a field the contract does not name is refused ({@code additionalProperties: false}), and a number or a
 * boolean where the contract says string (an item id such as {@code 5}) is refused instead of being turned into
 * {@code "5"}. Both come out as an unreadable body, answered 400 {@code Error} by {@link ApiErrors} (or the
 * endpoint's own advice). Undo: delete this class (DECISIONS.md, AUTO-20261130-2).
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
                        .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail));
    }
}
