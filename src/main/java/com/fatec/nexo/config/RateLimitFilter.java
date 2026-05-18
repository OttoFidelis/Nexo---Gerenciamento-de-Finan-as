package com.fatec.nexo.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple in-memory rate limiter for login endpoint (dev/inline solution).
 * Limits to 10 attempts per minute per IP.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_REQUESTS = 10;
    private static final long WINDOW_MS = 60_000L; // 1 minute

    private final Map<String, Deque<Long>> requests = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if ("/nexo/login".equals(request.getServletPath()) && "POST".equalsIgnoreCase(request.getMethod())) {
            String ip = extractClientIp(request);
            Deque<Long> deque = requests.computeIfAbsent(ip, k -> new ArrayDeque<>());

            synchronized (deque) {
                long now = Instant.now().toEpochMilli();
                while (!deque.isEmpty() && deque.peekFirst() < now - WINDOW_MS) {
                    deque.pollFirst();
                }
                if (deque.size() >= MAX_REQUESTS) {
                    response.setStatus(429);
                    response.getWriter().write("Too many login attempts. Please try again later.");
                    return;
                }
                deque.addLast(now);
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && xf.length() > 0) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
