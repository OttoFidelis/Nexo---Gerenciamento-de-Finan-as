package com.fatec.nexo.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.fatec.nexo.usuario.UsuarioModel;
import com.fatec.nexo.usuario.UsuarioRepository;

import lombok.extern.slf4j.Slf4j;

/**
 * Inicializador de dados para a aplicação NEXO
 * Cria usuários de teste se o banco estiver vazio
 * 
 * @author Otto Fidelis
 * @since 2.0
 * @version 1.0
 */
@Slf4j
@Configuration
public class DataInitializer {
    
    @Bean
    public CommandLineRunner initializeData(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            // Verificar se já existe usuários no banco
            if (usuarioRepository.count() == 0) {
                log.info("Inicializando banco de dados com usuários de teste...");
                
                // Criar usuário de teste
                UsuarioModel usuarioTeste = new UsuarioModel();
                usuarioTeste.setEmail("teste@example.com");
                usuarioTeste.setNome("Usuário Teste");
                usuarioTeste.setSenhaEncriptada(passwordEncoder.encode("senha123"));
                usuarioTeste.setAtivo(true);
                
                usuarioRepository.save(usuarioTeste);
                log.info("✓ Usuário de teste criado: teste@example.com / senha123");
                
                // Criar outro usuário de exemplo
                UsuarioModel usuarioAdmin = new UsuarioModel();
                usuarioAdmin.setEmail("admin@example.com");
                usuarioAdmin.setNome("Administrador");
                usuarioAdmin.setSenhaEncriptada(passwordEncoder.encode("admin123"));
                usuarioAdmin.setAtivo(true);
                
                usuarioRepository.save(usuarioAdmin);
                log.info("✓ Usuário admin criado: admin@example.com / admin123");
                
            } else {
                log.info("Banco de dados já contém usuários. Pulando inicialização.");
            }
        };
    }
}
