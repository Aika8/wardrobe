package wardrobe.app.web;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * A query parameter name the route does not declare is a 400 {@code BAD_REQUEST} naming it in {@code fields}, before
 * the controller runs. Spring alone binds the names it is asked for and drops every other one without a word, so
 * {@code GET /items?colur=NAVY} answered the whole wardrobe as if filtered (DECISIONS.md, AUTO-20261208-1; intent 01
 * invariant 2: rejected, not ignored).
 *
 * <p>The names a route declares are its {@code @RequestParam} arguments (not a {@code Map} of all of them) plus the
 * repeatable names of {@link SingleQueryValues#REPEATABLE}, which {@code GET /items} reads from its map. Runs after
 * {@link SingleQueryValues}, so a repeated name is still reported as repeated. For a {@code GET} the parameters are
 * parsed first, so a query that is not percent-encoded UTF-8 gets {@code ApiErrors}' answer even on a route that reads
 * no parameter (it used to be ignored there).
 */
@Configuration(proxyBeanMethods = false)
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class KnownQueryParameters implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new DeclaredOnly());
    }

    @ExceptionHandler(Unknown.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unknown(Unknown e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage(), List.of(e.parameter));
    }

    /**
     * The query names {@code handler} declares, sorted; {@code key} is {@code "<METHOD> <path pattern>"} for
     * {@link SingleQueryValues#REPEATABLE}.
     */
    static Set<String> known(HandlerMethod handler, String key) {
        Set<String> names = new TreeSet<>(SingleQueryValues.REPEATABLE.getOrDefault(key, Set.of()));
        for (MethodParameter parameter : handler.getMethodParameters()) {
            RequestParam annotation = parameter.getParameterAnnotation(RequestParam.class);
            if (annotation == null || Map.class.isAssignableFrom(parameter.getParameterType())) {
                continue;
            }
            String name = annotation.name().isEmpty() ? annotation.value() : annotation.name();
            if (name.isEmpty()) {
                name = parameter.getParameterName();
            }
            if (name != null && !name.isEmpty()) {
                names.add(name);
            }
        }
        return names;
    }

    /** The first name of {@code query} (URL-decoded) that is not in {@code known}, or null. */
    static String firstUnknown(String query, Set<String> known) {
        if (query == null || query.isEmpty()) {
            return null;
        }
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            String name = SingleQueryValues.decoded(eq < 0 ? pair : pair.substring(0, eq));
            if (name == null || name.isEmpty()) {
                continue; // left to ApiErrors' percent-encoding answer, as in SingleQueryValues
            }
            if (!known.contains(name)) {
                return name;
            }
        }
        return null;
    }

    static final class DeclaredOnly implements HandlerInterceptor {
        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            if (request.getDispatcherType() != DispatcherType.REQUEST
                    || !(handler instanceof HandlerMethod method)
                    || !KnownQueryParameters.class.getPackageName().equals(method.getBeanType().getPackageName())
                    || CorsUtils.isPreFlightRequest(request) || "OPTIONS".equals(request.getMethod())) {
                return true;
            }
            // Spring serves HEAD with the GET handler, so HEAD follows GET.
            String verb = "HEAD".equals(request.getMethod()) ? "GET" : request.getMethod();
            if ("GET".equals(verb)) {
                // A broken percent-encoding throws Tomcat's InvalidParameterException here; ApiErrors answers it.
                request.getParameterMap();
            }
            Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            String path = pattern != null ? pattern.toString() : request.getRequestURI();
            Set<String> known = known(method, verb + " " + path);
            String name = firstUnknown(request.getQueryString(), known);
            if (name != null) {
                throw new Unknown(name, known);
            }
            return true;
        }
    }

    /** A query parameter the route does not declare; {@link #unknown} answers it with 400. */
    static final class Unknown extends RuntimeException {
        final String parameter;

        Unknown(String parameter, Set<String> known) {
            super("the parameter " + parameter + " is not known here; known: "
                    + (known.isEmpty() ? "none" : String.join(", ", known)));
            this.parameter = parameter;
        }
    }
}
