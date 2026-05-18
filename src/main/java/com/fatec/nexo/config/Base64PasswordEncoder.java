package com.fatec.nexo.config;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * PasswordEncoder compatível com hashes antigos em Base64 e novos hashes BCrypt.
 * Novas senhas passam a ser armazenadas com BCrypt.
 * 
 * @author Otto Fidelis
 * @since 2.0
 * @version 1.1
 */
public class Base64PasswordEncoder implements PasswordEncoder {

    private final BCryptPasswordEncoder bcryptPasswordEncoder = new BCryptPasswordEncoder();

    @Override
    public String encode(CharSequence rawPassword) {
        return bcryptPasswordEncoder.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (encodedPassword == null) {
            return false;
        }

        if (encodedPassword.startsWith("$2a$") || encodedPassword.startsWith("$2b$") || encodedPassword.startsWith("$2y$")) {
            return bcryptPasswordEncoder.matches(rawPassword, encodedPassword);
        }

        String legacyBase64 = Base64.getEncoder().encodeToString(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
        return legacyBase64.equals(encodedPassword);
    }
}
