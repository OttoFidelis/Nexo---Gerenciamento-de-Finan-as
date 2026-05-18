package com.fatec.nexo.usuario;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.fatec.nexo.usuario.exceptions.UsuarioNotFoundException;
import com.sendgrid.Method;
import com.sendgrid.Request;
import com.sendgrid.Response;
import com.sendgrid.SendGrid;
import com.sendgrid.helpers.mail.Mail;
import com.sendgrid.helpers.mail.objects.Content;
import com.sendgrid.helpers.mail.objects.Email;

import io.github.cdimascio.dotenv.Dotenv;
import jakarta.transaction.Transactional;

/**
 * Serviço responsável pelo gerenciamento de usuários
 * 
 * @author Otto Fidelis
 * @since 1.0
 * @version 1.1
 */
@Service
public class UsuarioService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    /**
     * Repositório de usuários injetado no serviço
     * 
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    private final UsuarioRepository usuarioRepository;

    /**
     * Serviço de envio de emails injetado no serviço
     * 
     * @author Otto Fidelis
     * @since 1.2
     * @version 1.0
     */
    private JavaMailSender mailSender;

    private final PasswordEncoder passwordEncoder;
    private final PasswordResetTokenRepository tokenRepository;

    /**
     * Construtor do serviço de usuários
     * 
     * @param usuarioRepository Repositório de usuários a ser injetado
     * @param mailSender        Serviço de envio de emails a ser injetado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.1
     */
    public UsuarioService(UsuarioRepository usuarioRepository, JavaMailSender mailSender,
            PasswordEncoder passwordEncoder, PasswordResetTokenRepository tokenRepository) {
        this.usuarioRepository = usuarioRepository;
        this.mailSender = mailSender;
        this.passwordEncoder = passwordEncoder;
        this.tokenRepository = tokenRepository;
    }

    /**
     * Cria um novo usuário no sistema
     * 
     * @param usuario O objeto usuário a ser criado
     * @return O usuário criado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public UsuarioModel create(UsuarioModel usuario) {
        System.out.println(usuario.getEmail());
        if (usuarioRepository.existsById(usuario.getEmail())) {
            throw new IllegalArgumentException("Email já está em uso.");
        }
        usuario.setSenha(passwordEncoder.encode(usuario.getSenha()));
        return usuarioRepository.save(usuario);
    }

    /**
     * Busca um usuário pelo email
     * 
     * @param email   O email do usuário a ser buscado
     * @param usuario O usuário que está solicitando a busca
     * @return O usuário encontrado
     * @throws UsuarioNotFoundException se não encontrar o usuário com o email
     *                                  especificado
     * @throws SecurityException        se o usuário não tiver permissão para
     *                                  acessar outro usuário
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public UsuarioModel findById(String email, UsuarioModel usuario) {
        if (usuario.getEmail() == null ? email != null : !usuario.getEmail().equals(email)) {
            throw new SecurityException("Acesso negado! Você não pode acessar outro usuário.");
        }
        return usuarioRepository.findById(email).orElseThrow(() -> new UsuarioNotFoundException(email));
    }

    public Iterable<UsuarioModel> findAll() {
        return usuarioRepository.findAll();
    }

    /**
     * Busca um usuário pelo email sem verificação de segurança
     * 
     * @param email O email do usuário a ser buscado
     * @return O usuário encontrado
     * @throws UsuarioNotFoundException se não encontrar o usuário com o email
     *                                  especificado
     * @author Otto Fidelis
     * @since 1.1
     * @version 1.0
     */
    public UsuarioModel findById(String email) {
        return usuarioRepository.findById(email).orElseThrow(() -> new UsuarioNotFoundException(email));
    }

    /**
     * Remove um usuário do sistema pelo email
     * 
     * @param email   O email do usuário a ser removido
     * @param usuario O usuário que está solicitando a remoção
     * @throws UsuarioNotFoundException se não encontrar o usuário com o email
     *                                  especificado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public void delete(String email, UsuarioModel usuario) {
        if (usuarioRepository.existsById(email))
            usuarioRepository.deleteById(email);
        else
            throw new UsuarioNotFoundException(email);
    }

    /**
     * Atualiza a senha de um usuário existente
     * 
     * @param usuario
     * @return O usuário atualizado
     */
    public UsuarioModel updateSenha(UsuarioModel usuario) {
        usuario.setSenhaEncriptada(passwordEncoder.encode(usuario.getSenha()));
        usuario.setLockedUntil(null);
        usuario.setFailedLoginAttempts(0);
        return usuarioRepository.save(usuario);
    }

    /**
     * Envia um email para o usuário com um código para redefinir a senha
     * 
     * @param email O email do usuário que solicitou a recuperação de senha
     * @author Otto Fidelis
     * @since 1.2
     * @version 2.0
     */
    @Transactional
    public String enviarMail(String email) {
        UsuarioModel usuario = usuarioRepository.findById(email).orElseThrow(() -> new UsuarioNotFoundException(email));
        if (usuario == null) {
            throw new UsuarioNotFoundException(email);
        }

        // remove existing tokens for the user
        deleteTokens(email);

        // generate a 6-digit secure code and persist with TTL
        String codigo = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(15));
        PasswordResetToken token = new PasswordResetToken(email, codigo, expiresAt);
        tokenRepository.save(token);

        // Monta o e-mail
        Email from = new Email("nexooficialnoreply@gmail.com");
        Email to = new Email(email);
        String subject = "Recuperação de Senha";
        Content content = new Content("text/plain", "Digite o seguinte código no aplicativo para redefinir sua senha: "
                + codigo + "\nEste código expira em 15 minutos.");
        Mail mail = new Mail(from, subject, to, content);

        // Descobre o profile
        String activeProfile = System.getenv("SPRING_PROFILES_ACTIVE");
        if (activeProfile == null) {
            // Só tenta Dotenv se não estiver em produção
            Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
            activeProfile = dotenv.get("SPRING_PROFILES_ACTIVE");
        }

        String apiKey = null;

        if ("dev".equalsIgnoreCase(activeProfile) || "development".equalsIgnoreCase(activeProfile)) {
            // Em desenvolvimento, tenta variável de ambiente e depois .env
            apiKey = System.getenv("SENDGRID_API_KEY");
            if (apiKey == null) {
                Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
                apiKey = dotenv.get("SENDGRID_API_KEY");
            }
        } else {
            // Em produção, só usa variável de ambiente do sistema
            apiKey = System.getenv("SENDGRID_API_KEY");
        }

        if (apiKey == null || apiKey.isEmpty()) {
            System.err.println("SENDGRID_API_KEY não definida!");
            throw new RuntimeException("SENDGRID_API_KEY não definida!");
        }

        SendGrid sg = new SendGrid(apiKey);
        Request request = new Request();
        try {
            request.setMethod(Method.POST);
            request.setEndpoint("mail/send");
            request.setBody(mail.build());
            System.out.println("Enviando email para: " + email);
            Response response = sg.api(request);
            System.out.println("Response: " + response.getStatusCode() + " " + response.getBody());
            System.out.println("Headers: " + response.getHeaders());
        } catch (IOException ex) {
            System.err.println("Erro ao enviar e-mail via SendGrid: " + ex.getMessage());
            throw new RuntimeException("Falha ao enviar e-mail", ex);
        }

        return codigo;
    }

    /**
     * Verify token for email; if valid marks it used and returns true.
     */
    public boolean verifyPasswordResetToken(String email, String tokenStr) {
        return tokenRepository.findByEmailAndTokenAndUsedFalse(email, tokenStr)
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .map(t -> {
                    t.setUsed(true);
                    tokenRepository.save(t);
                    return true;
                })
                .orElse(false);
    }

    /**
     * Atualiza o nome de um usuário existente
     * 
     * @param email   O email do usuário a ser atualizado
     * @param usuario O objeto com o novo nome do usuário
     * @return O usuário atualizado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public UsuarioModel updateNome(String email, UsuarioModel usuario) {
        UsuarioModel _usuario = findById(email, usuario);
        _usuario.setNome(usuario.getNome());
        return usuarioRepository.save(usuario);

    }

    /**
     * Atualiza a senha de um usuário existente
     * 
     * @param email   O email do usuário a ser atualizado
     * @param usuario O objeto com a nova senha do usuário
     * @return O usuário atualizado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public UsuarioModel updateSenha(String email, UsuarioModel usuario) {
        UsuarioModel _usuario = findById(email, usuario);
        _usuario.setSenhaEncriptada(passwordEncoder.encode(usuario.getSenha()));
        _usuario.setLockedUntil(null);
        _usuario.setFailedLoginAttempts(0);
        return usuarioRepository.save(_usuario);
    }

    /**
     * Realiza o login de um usuário com email e senha
     * 
     * @param email O email do usuário
     * @param senha A senha do usuário
     * @return O usuário autenticado
     * @throws UsuarioNotFoundException se o email ou senha estiverem incorretos
     * @author Otto Fidelis
     * @since 1.1
     * @version 1.0
     */
    public UsuarioModel login(String email, String senha) {
        UsuarioModel usuario = usuarioRepository.findById(email)
                .orElseThrow(() -> new UsuarioNotFoundException(email, senha));

        if (passwordEncoder.matches(senha, usuario.getSenhaEncriptada())) {
            return usuario;
        }

        throw new UsuarioNotFoundException(email, senha);
    }

    @Transactional
    public void deleteTokens(String email) {
        tokenRepository.deleteAllByEmail(email);
    }
}
