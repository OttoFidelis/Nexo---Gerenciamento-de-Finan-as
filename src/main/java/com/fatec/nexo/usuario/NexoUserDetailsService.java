package com.fatec.nexo.usuario;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;

/**
 * Implementação de UserDetailsService para integração com Spring Security
 * Carrega dados do usuário através do UsuarioRepository
 * 
 * @author Otto Fidelis
 * @since 2.0
 * @version 1.0
 */
@Service
public class NexoUserDetailsService implements UserDetailsService {
    
    private final UsuarioRepository usuarioRepository;
    
    public NexoUserDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }
    
    /**
     * Carrega um usuário pelo email (username no Spring Security)
     * @param username o email do usuário
     * @return UserDetails com dados do usuário
     * @throws UsernameNotFoundException se o usuário não for encontrado
     */
    @Override
    public UserDetails loadUserByUsername(String username) 
            throws UsernameNotFoundException {
        System.out.println("Tentando autenticar: " + username);
        UsuarioModel usuario = usuarioRepository.findById(username)
            .orElseThrow(() -> 
                new UsernameNotFoundException("Usuário não encontrado: " + username)
            );
        
        // Conceder role "ROLE_USER" a todos os usuários autenticados
        Collection<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
        
        boolean accountNonLocked = usuario.getLockedUntil() == null || usuario.getLockedUntil().isBefore(Instant.now());

        return new org.springframework.security.core.userdetails.User(
            usuario.getEmail(),              // username
            usuario.getSenhaEncriptada(),    // password (encrypted for comparison)
            true, // enabled
            true, // accountNonExpired
            true, // credentialsNonExpired
            accountNonLocked,
            authorities                      // roles/authorities
        );
    }
}