package com.fatec.nexo.config;

import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import com.fatec.nexo.usuario.UsuarioModel;
import com.fatec.nexo.usuario.UsuarioRepository;

@Component
public class AuthenticationEventListener {

    private static final Logger AUDIT_LOGGER = LoggerFactory.getLogger("AUDIT");

    private final UsuarioRepository usuarioRepository;
    private static final int MAX_FAILED = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    public AuthenticationEventListener(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @EventListener
    public void onAuthenticationFailure(AuthenticationFailureBadCredentialsEvent event) {
        try {
            String username = (String) event.getAuthentication().getName();
            usuarioRepository.findById(username).ifPresent(u -> {
                u.setFailedLoginAttempts(u.getFailedLoginAttempts() + 1);
                AUDIT_LOGGER.warn("event=auth_failure ts={} user={} failedAttempts={}",
                        Instant.now(), username, u.getFailedLoginAttempts());
                if (u.getFailedLoginAttempts() >= MAX_FAILED) {
                    u.setLockedUntil(Instant.now().plus(LOCK_DURATION));
                    u.setFailedLoginAttempts(0); // reset counter after lock
                    AUDIT_LOGGER.warn("event=account_locked ts={} user={} lockedUntil={}",
                            Instant.now(), username, u.getLockedUntil());
                }
                usuarioRepository.save(u);
            });
        } catch (Exception e) {
            // ignore, non-critical
        }
    }

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        try {
            String username = (String) event.getAuthentication().getName();
            AUDIT_LOGGER.info("event=auth_success ts={} user={}", Instant.now(), username);
            usuarioRepository.findById(username).ifPresent(u -> {
                u.setFailedLoginAttempts(0);
                u.setLockedUntil(null);
                usuarioRepository.save(u);
            });
        } catch (Exception e) {
            // ignore
        }
    }
}
