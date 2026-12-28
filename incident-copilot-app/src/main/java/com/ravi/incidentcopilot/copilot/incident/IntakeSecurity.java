package com.ravi.incidentcopilot.copilot.incident;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration(proxyBeanMethods = false)
class IntakeSecurity {
    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http, @Value("${API_VIEWER_TOKEN}") String viewer,
            @Value("${API_OPERATOR_TOKEN}") String operator, @Value("${WEBHOOK_TOKEN:}") String hook) throws Exception {
        if (!hook.isEmpty() && (hook.length()<32 || hook.equals(operator) || hook.equals(viewer)))
            throw new IllegalArgumentException("Use a dedicated webhook token");
        if (viewer.length() < 32 || operator.length() < 32 || viewer.equals(operator)) {
            throw new IllegalArgumentException("Configure distinct API tokens of at least 32 characters");
        }
        return http.securityMatcher("/api/**")
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .addFilterBefore(new BearerFilter(viewer, operator, hook), AnonymousAuthenticationFilter.class)
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, failure) ->
                                problem(res, 401, "AUTHENTICATION_REQUIRED"))
                        .accessDeniedHandler((req, res, failure) -> problem(res, 403, "ACCESS_DENIED")))
                .authorizeHttpRequests(a -> a.requestMatchers(HttpMethod.GET, "/api/v1/**").hasAnyRole("VIEWER", "OPERATOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/hooks/**").hasAnyRole("HOOK","OPERATOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/knowledge/search").hasAnyRole("VIEWER", "OPERATOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/**").hasRole("OPERATOR").anyRequest().denyAll())
                .build();
    }

    @Bean
    SecurityFilterChain browser(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a.requestMatchers("/actuator/health", "/actuator/health/**", "/login", "/console.css")
                        .permitAll().requestMatchers(HttpMethod.POST, "/ui/**").hasRole("OPERATOR")
                        .requestMatchers("/", "/ui/**").hasAnyRole("VIEWER", "OPERATOR")
                        .anyRequest().denyAll())
                .formLogin(login -> login.defaultSuccessUrl("/ui/incidents", true))
                .build();
    }

    @Bean
    InMemoryUserDetailsManager browserUsers(@Value("${UI_VIEWER_PASSWORD}") String viewer,
            @Value("${UI_OPERATOR_PASSWORD}") String operator) {
        if (viewer.isBlank() || operator.isBlank() || viewer.equals(operator)) {
            throw new IllegalArgumentException("Configure distinct UI passwords");
        }
        var bcrypt = new BCryptPasswordEncoder();
        return new InMemoryUserDetailsManager(
                User.withUsername("viewer").password("{bcrypt}" + bcrypt.encode(viewer)).roles("VIEWER").build(),
                User.withUsername("operator").password("{bcrypt}" + bcrypt.encode(operator)).roles("OPERATOR").build());
    }

    static void problem(HttpServletResponse response, int status, String code) throws IOException {
        if (status == 401) {
            response.setHeader("WWW-Authenticate", "Bearer");
        }
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.getWriter().write("""
                {"status":%d,"title":"%s","code":"%s","traceId":"%s"}
                """.formatted(status, code, code, MDC.get("traceId")));
    }

    private static class BearerFilter extends OncePerRequestFilter {
        private final byte[] viewer;
        private final byte[] operator;

        private final byte[] hook;
        BearerFilter(String viewer, String operator, String webhook) {
            this.hook = webhook.isEmpty() ? null : bytes("Bearer " + webhook);
            this.viewer = bytes("Bearer " + viewer);
            this.operator = bytes("Bearer " + operator);
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String traceId = UUID.randomUUID().toString();
            response.setHeader("X-Correlation-Id", traceId);
            try (var trace = MDC.putCloseable("traceId", traceId)) {
                var header = request.getHeader("Authorization");
                if (header != null) {
                    var credential = bytes(header);
                    if (hook != null && MessageDigest.isEqual(hook, credential)) {
                        authenticate("webhook", "ROLE_HOOK");
                    } else if (MessageDigest.isEqual(operator, credential)) {
                        authenticate("api-operator", "ROLE_OPERATOR");
                    } else if (MessageDigest.isEqual(viewer, credential)) {
                        authenticate("api-viewer", "ROLE_VIEWER");
                    }
                }
                chain.doFilter(request, response);
            }
        }

        private static void authenticate(String identity, String authority) {
            var context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    identity, null, List.of(new SimpleGrantedAuthority(authority))));
            SecurityContextHolder.setContext(context);
        }

        private static byte[] bytes(String value) {
            return value.getBytes(StandardCharsets.UTF_8);
        }
    }
}
