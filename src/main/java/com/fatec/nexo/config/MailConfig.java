package com.fatec.nexo.config;

import java.util.Properties;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;

/**
 * Configuração de email para o aplicativo
 * @author Otto Fidelis
 * @since 1.3
 * @version 1.1
 */
@Configuration
public class MailConfig {

    private static final Logger logger = LoggerFactory.getLogger(MailConfig.class);

    @Value("${spring.mail.host:}")
    private String host;

    @Value("${spring.mail.port:0}")
    private int port;

    @Value("${spring.mail.username:}")
    private String username;

    @Value("${spring.mail.password:}")
    private String password;

    /**
     * Configura o JavaMailSender com suporte a TLS
     * @return JavaMailSender configurado
     */
    @Bean
    public JavaMailSender javaMailSender() {
        // If mail is not configured (empty host or username), provide a No-op sender
        if (host == null || host.isBlank() || username == null || username.isBlank()) {
            logger.warn("Mail configuration not fully provided (host/username). Using NoOpMailSender — emails will be logged, not sent.");
            return new NoOpMailSender();
        }

        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        if (port > 0) sender.setPort(port);
        sender.setUsername(username);
        sender.setPassword(password);

        Properties props = sender.getJavaMailProperties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.starttls.required", "true");
        props.put("mail.smtp.ssl.protocols", "TLSv1.2");
        props.put("mail.smtp.ssl.trust", "*");
        props.put("mail.smtp.connectiontimeout", "5000");
        props.put("mail.smtp.timeout", "5000");
        props.put("mail.smtp.writetimeout", "5000");

        logger.info("JavaMailSender configured for host={} user={}", host, username);
        return sender;
    }

    private static class NoOpMailSender implements JavaMailSender {
        private final JavaMailSenderImpl fallback = new JavaMailSenderImpl();

        @Override
        public MimeMessage createMimeMessage() {
            return fallback.createMimeMessage();
        }

        @Override
        public MimeMessage createMimeMessage(java.io.InputStream contentStream) throws MailException {
            return fallback.createMimeMessage(contentStream);
        }

        @Override
        public void send(MimeMessage mimeMessage) throws MailException {
            logger.info("NoOpMailSender: send(MimeMessage) called — message not sent");
        }

        @Override
        public void send(MimeMessage... mimeMessages) throws MailException {
            logger.info("NoOpMailSender: send(MimeMessage...) called — messages not sent");
        }

        @Override
        public void send(SimpleMailMessage simpleMessage) throws MailException {
            logger.info("NoOpMailSender: send(SimpleMailMessage) to={} subject={} text={}",
                    (simpleMessage != null ? String.join(",", simpleMessage.getTo()==null?new String[]{""}:simpleMessage.getTo()) : ""),
                    (simpleMessage != null ? simpleMessage.getSubject() : ""),
                    (simpleMessage != null ? simpleMessage.getText() : ""));
        }

        @Override
        public void send(SimpleMailMessage... simpleMessages) throws MailException {
            logger.info("NoOpMailSender: send(SimpleMailMessage...) called — messages not sent");
        }
    }
}
