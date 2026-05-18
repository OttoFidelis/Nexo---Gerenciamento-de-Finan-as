package com.fatec.nexo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import com.fatec.nexo.usuario.NexoUserDetailsService;
import com.fatec.nexo.config.Base64PasswordEncoder;

/**
 * Configuração de segurança para a aplicação NEXO
 * Implementa autenticação baseada em sessão HTTP com proteção CSRF
 * 
 * @author Otto Fidelis
 * @since 2.0
 * @version 1.0
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    
    private final NexoUserDetailsService nexoUserDetailsService;
    private final boolean enforceHttps;
    
    public SecurityConfig(NexoUserDetailsService nexoUserDetailsService,
            @Value("${app.security.enforce-https:false}") boolean enforceHttps) {
        this.nexoUserDetailsService = nexoUserDetailsService;
        this.enforceHttps = enforceHttps;
    }
    
    /**
     * Configura o PasswordEncoder com suporte a BCrypt e hashes legados em Base64.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new Base64PasswordEncoder();
    }
    
    /**
     * Configura o AuthenticationManager
     */
@Bean
public AuthenticationManager authenticationManager(
        AuthenticationConfiguration config) throws Exception {
    return config.getAuthenticationManager();
}
    
    /**
     * Configura as regras de segurança HTTP
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        if (enforceHttps) {
            http.requiresChannel(channel -> channel.anyRequest().requiresSecure());
        }

        
    http
        .userDetailsService(nexoUserDetailsService)

            // Autorização: quais endpoints são públicos e quais precisam autenticação
            .authorizeHttpRequests(authz -> authz
                // Páginas públicas (sem autenticação)
                .requestMatchers(
                    "/nexo/login",
                    "/nexo/cadastrar", 
                    "/nexo/cadastro",
                    "/nexo/enviarEmail",
                    "/nexo/verificarCodigo",
                    "/nexo/senha/alterar",
                    "/nexo/alterarSenha",
                    "/favicon.ico",
                    "/css/**", 
                    "/js/**", 
                    "/fonts/**",
                    "/img/**",
                    "/nexo/findAll"
                ).permitAll()
                // Todas as outras requisições precisam de autenticação
                .anyRequest().authenticated()
            )
            
            // Login configuration
            .formLogin(login -> login
                .loginPage("/nexo/login")
                .loginProcessingUrl("/nexo/login")
                .usernameParameter("email")  // Campo com email
                .passwordParameter("senha")   // Campo com senha
                .defaultSuccessUrl("/nexo/consultora", true)
                .failureUrl("/nexo/login?error=true")
                .permitAll()
            )
            
            // Logout configuration
            .logout(logout -> logout
                .logoutUrl("/nexo/logout")
                .clearAuthentication(true)
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .logoutSuccessUrl("/nexo/login?logout=true")
                .permitAll()
            )
            
            // Session management
            .sessionManagement(session -> session
                // Evita fixação de sessão
                .sessionFixation(sessionFixation -> sessionFixation
                    .changeSessionId()
                )
                // Gerenciar sessões
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                // Máximo de uma sessão por usuário
                .maximumSessions(1)
                .expiredUrl("/nexo/login?session=expired")
            )
            
            // CSRF protection
            .csrf(Customizer.withDefaults())
            
            // Segurança adicional
                .headers(headers -> headers
                .frameOptions(frame -> frame.sameOrigin())
                .xssProtection(Customizer.withDefaults())
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true)
                    .maxAgeInSeconds(31536000)
                )
                .contentSecurityPolicy(csp -> csp
                    .policyDirectives("default-src 'self'; " +
                                      "script-src 'self'; " +
                                      "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; " +
                                      "font-src 'self' https://fonts.gstatic.com; " +
                                      "img-src 'self' data:")
                )
            )
            
            // Cookies seguros
            .httpBasic(basic -> basic.disable()); // Se usar JWT desabilitar
            
        return http.build();
    }
    
    /**
     * Ignora proteção CSRF para certos endpoints (se necessário)
     */
    @Bean
    public WebSecurityCustomizer webSecurityCustomizer() {
        return web -> web
            .ignoring()
            .requestMatchers("/static/**", "/resources/**", "/favicon.ico");
    }
}