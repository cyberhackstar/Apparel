package com.ladiesapparel.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

/**
 * Rate-limits abuse-prone auth endpoints (login, OTP requests) per client IP.
 * Everything else passes through untouched.
 */
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiter rateLimiter;

    @Value("${app.rate-limit.trusted-proxies:127.0.0.1,::1}")
    private String trustedProxyAddresses;

    // path -> [max requests, window in seconds]
    private static final Map<String, int[]> LIMITED_PATHS = Map.of(
            "/api/auth/login", new int[]{10, 60},
            "/api/auth/register", new int[]{5, 60},
            "/api/auth/verify-otp", new int[]{10, 60},
            "/api/auth/resend-otp", new int[]{3, 60},
            "/api/auth/forgot-password", new int[]{3, 60}
    );

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                     @NonNull HttpServletResponse response,
                                     @NonNull FilterChain filterChain) throws ServletException, IOException {

        int[] limit = LIMITED_PATHS.get(request.getRequestURI());

        if (limit != null) {
            String clientIp = extractClientIp(request);
            String key = clientIp + ":" + request.getRequestURI();

            try {
                if (!rateLimiter.isAllowed(key, limit[0], limit[1])) {
                    response.setStatus(429);
                    response.setContentType("application/json");
                    response.getWriter().write(
                            "{\"success\":false,\"message\":\"Too many requests. Please try again in a minute.\"}");
                    return;
                }
            } catch (DataAccessException ex) {
                response.setStatus(503);
                response.setContentType("application/json");
                response.getWriter().write(
                        "{\"success\":false,\"message\":\"Authentication service is temporarily unavailable. Please retry shortly.\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractClientIp(HttpServletRequest request) {
        String remoteAddress = request.getRemoteAddr();
        boolean trustedProxy = java.util.Arrays.stream(trustedProxyAddresses.split(","))
                .map(String::trim)
                .anyMatch(remoteAddress::equals);
        if (trustedProxy) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                String candidate = forwarded.split(",")[0].trim();
                // Accept only IP-literal characters; do not pass arbitrary strings into Redis keys.
                if (candidate.length() <= 64 && candidate.matches("[0-9a-fA-F:.]+")) {
                    return candidate;
                }
            }
        }
        return remoteAddress;
    }
}
