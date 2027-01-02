package edu.lastavengers.resume;

import java.io.IOException;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

// Per-process protection for the local app. Use trusted proxy limits for shared deployments.
final class AccountRequestLimit extends OncePerRequestFilter {
    private static final Set<String> PATHS = Set.of("/login", "/register", "/account/recover", "/account/confirm",
            "/drafts/password");
    private final Clock clock;
    private final Map<String, Integer> counts = new HashMap<>();
    private long minute;

    AccountRequestLimit(Clock clock) { this.clock = clock; }

    synchronized boolean allow(String remote, String path) {
        long now = clock.millis() / 60000;
        if (now != minute) {
            minute = now;
            counts.clear();
        }
        String key = remote + "|" + path;
        if (counts.size() >= 10000 && !counts.containsKey(key)) return false;
        return counts.merge(key, 1, Integer::sum) <= 15;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                  FilterChain chain) throws IOException, ServletException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if ("POST".equals(request.getMethod()) && PATHS.contains(path) && !allow(request.getRemoteAddr(), path)) {
            response.setHeader("Retry-After", "60");
            response.sendError(429, "Please wait a minute before trying again.");
            return;
        }
        chain.doFilter(request, response);
    }
}
