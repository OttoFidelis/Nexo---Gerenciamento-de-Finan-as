package com.fatec.nexo.config;

import java.io.IOException;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Registra trilha de auditoria para endpoints da aplicação.
 */
@Component
public class AuditLoggingFilter extends OncePerRequestFilter {

    private static final Logger AUDIT_LOGGER = LoggerFactory.getLogger("AUDIT");

    @Value("${app.audit.enabled:true}")
    private boolean auditEnabled;

    @Value("${app.audit.path-prefix:/nexo}")
    private String auditPathPrefix;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (!auditEnabled || !request.getRequestURI().startsWith(auditPathPrefix)) {
            filterChain.doFilter(request, response);
            return;
        }

        long start = System.currentTimeMillis();
        String ip = extractClientIp(request);
        String method = request.getMethod();
        String path = request.getRequestURI();
        String user = request.getRemoteUser() != null ? request.getRemoteUser() : "anonymous";
        String userAgent = request.getHeader("User-Agent");
        String sessionId = request.getRequestedSessionId();

        try {
            filterChain.doFilter(request, response);
            long durationMs = System.currentTimeMillis() - start;

            AUDIT_LOGGER.info(
                    "event=http_request ts={} user={} ip={} method={} path={} status={} durationMs={} sessionId={} ua=\"{}\"",
                    Instant.now(), user, ip, method, path, response.getStatus(), durationMs,
                    sessionId != null ? sessionId : "-", sanitize(userAgent));
        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - start;

            AUDIT_LOGGER.warn(
                    "event=http_request_error ts={} user={} ip={} method={} path={} status={} durationMs={} error={}",
                    Instant.now(), user, ip, method, path, response.getStatus(), durationMs,
                    e.getClass().getSimpleName());
            throw e;
        }
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String sanitize(String value) {
        if (value == null) {
            return "-";
        }
        return value.replaceAll("[\\r\\n]", " ").trim();
    }
}
