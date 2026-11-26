package com.ravi.incidentcopilot.ops;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class McpAccess extends OncePerRequestFilter {
    private final byte[] expected;
    private final Set<String> hosts;

    McpAccess(@Value("${OPS_MCP_TOKEN}") String token,
              @Value("${OPS_MCP_ALLOWED_HOSTS:localhost,127.0.0.1,ops-mcp-server}") String hosts) {
        if (token.length() < 32) {
            throw new IllegalArgumentException("Configure an MCP bearer token of at least 32 characters");
        }
        expected = ("Bearer " + token).getBytes(StandardCharsets.UTF_8);
        this.hosts = Stream.of(hosts.split(",")).map(String::strip).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"/mcp".equals(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request.getHeader("Origin") != null || !hosts.contains(request.getServerName().toLowerCase(Locale.ROOT))) {
            response.sendError(403);
            return;
        }
        var provided = request.getHeader("Authorization");
        if (provided == null || !MessageDigest.isEqual(expected, provided.getBytes(StandardCharsets.UTF_8))) {
            response.setHeader("WWW-Authenticate", "Bearer");
            response.sendError(401);
            return;
        }
        String trace = request.getHeader("X-Correlation-Id");
        if (trace == null || !trace.matches("[0-9a-f-]{36}")) {
            trace = java.util.UUID.randomUUID().toString();
        }
        response.setHeader("X-Correlation-Id", trace);
        try (var context = org.slf4j.MDC.putCloseable("traceId", trace)) {
            chain.doFilter(request, response);
        }
    }
}
