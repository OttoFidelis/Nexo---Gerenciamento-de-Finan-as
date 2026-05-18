package com.fatec.nexo.usuario.util;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Classe auxiliar para manipulação e validação de senhas
 * @author Otto Fidelis
 * @since 1.0
 * @version 1.2
 */
public class SenhaUtil {

    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    /**
     * Define a senha do usuário, garantindo que tenha pelo menos 8 caracteres.
     * A senha é armazenada com hash BCrypt.
     * @param senha A senha a ser definida
     * @return A senha encriptada
     * @throws IllegalArgumentException se a senha tiver menos de 8 caracteres
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.2
     */
    public static String setSenha(String senha) {
        if (senha == null || senha.length() < 8) {
            throw new IllegalArgumentException("Senha deve ter pelo menos 8 caracteres");
        }
        return PASSWORD_ENCODER.encode(senha);
    }

    /**
     * Retorna o valor criptografado armazenado.
     * @param senhaEncriptada A senha criptografada armazenada
     * @return A senha criptografada
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.2
     */
    public static String desencriptar(String senhaEncriptada) {
        return senhaEncriptada;
    }
}
