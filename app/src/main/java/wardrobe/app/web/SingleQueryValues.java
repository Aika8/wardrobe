package wardrobe.app.web;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * A query parameter is given once unless the contract declares it repeatable ({@code type: array} in
 * {@code api/openapi.yaml}; today {@code type}, {@code colour} and {@code season} of {@code GET /items}). Spring alone
 * would take the first value of a repeated enum or integer and join repeated strings with commas, so
 * {@code ?celsius=20&celsius=-10} silently meant 20; here any other name seen twice in the query string is a 400
 * {@code BAD_REQUEST} naming it in {@code fields}, before the controller runs (DECISIONS.md, AUTO-20261207-4).
 *
 * <p>Only the query string is counted (not form fields of a body). A name that cannot be URL-decoded is skipped and
 * left to the other checks.
 */
@Configuration(proxyBeanMethods = false)
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SingleQueryValues implements WebMvcConfigurer {

    /** The parameters that may repeat, per {@code "<METHOD> <path pattern>"}; equal to the contract's arrays. */
    public static final Map<String, Set<String>> REPEATABLE = Map.of(
            "GET /items", Set.of("type", "colour", "season"));

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new OnceOnly());
    }

    @ExceptionHandler(Repeated.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView repeated(Repeated e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage(), List.of(e.parameter));
    }

    /** The first name of {@code query} that occurs more than once and is not in {@code repeatable}, or null. */
    static String firstRepeated(String query, Set<String> repeatable) {
        if (query == null || query.isEmpty()) {
            return null;
        }
        Set<String> seen = new HashSet<>();
        for (String pair : query.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String raw = eq < 0 ? pair : pair.substring(0, eq);
            String name;
            try {
                name = URLDecoder.decode(raw, StandardCharsets.UTF_8);
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (!seen.add(name) && !repeatable.contains(name)) {
                return name;
            }
        }
        return null;
    }

    static final class OnceOnly implements HandlerInterceptor {
        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            if (request.getDispatcherType() != DispatcherType.REQUEST || !(handler instanceof HandlerMethod)
                    || CorsUtils.isPreFlightRequest(request) || "OPTIONS".equals(request.getMethod())) {
                // Spring answers a plain OPTIONS itself (Allow header) and reads no query parameter.
                return true;
            }
            Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            String path = pattern != null ? pattern.toString() : request.getRequestURI();
            // Spring serves HEAD with the GET handler, so HEAD takes GET's repeatable parameters.
            String method = "HEAD".equals(request.getMethod()) ? "GET" : request.getMethod();
            Set<String> repeatable = REPEATABLE.getOrDefault(method + " " + path, Set.of());
            String name = firstRepeated(request.getQueryString(), repeatable);
            if (name != null) {
                throw new Repeated(name);
            }
            return true;
        }
    }

    /** A single-valued query parameter given more than once; {@link #repeated} answers it with 400. */
    static final class Repeated extends RuntimeException {
        final String parameter;

        Repeated(String parameter) {
            super("the parameter " + parameter + " must be given once");
            this.parameter = parameter;
        }
    }
}
