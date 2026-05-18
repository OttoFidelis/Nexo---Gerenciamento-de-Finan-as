# Implementação Prática - Segurança NEXO

## Passo 1: Adicionar Spring Security ao `pom.xml`

Adicione esta dependência na seção `<dependencies>` após outras dependências do Spring:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

---

## Passo 2: Criar `SecurityConfig.java`

Criar arquivo em: `src/main/java/com/fatec/nexo/config/SecurityConfig.java`

```java
package com.fatec.nexo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.SessionManagementFilter;

import com.fatec.nexo.usuario.NexoUserDetailsService;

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
    
    public SecurityConfig(NexoUserDetailsService nexoUserDetailsService) {
        this.nexoUserDetailsService = nexoUserDetailsService;
    }
    
    /**
     * Configura o PasswordEncoder para usar BCrypt
     * IMPORTANTE: Senhas existentes precisam ser migradas para BCrypt
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
    
    /**
     * Configura o AuthenticationManager
     */
    @Bean
    public AuthenticationManager authenticationManager(HttpSecurity http) throws Exception {
        AuthenticationManagerBuilder authBuilder = 
            http.getSharedObject(AuthenticationManagerBuilder.class);
        
        authBuilder
            .userDetailsService(nexoUserDetailsService)
            .passwordEncoder(passwordEncoder());
            
        return authBuilder.build();
    }
    
    /**
     * Configura as regras de segurança HTTP
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // Autorização: quais endpoints são públicos e quais precisam autenticação
            .authorizeHttpRequests(authz -> authz
                // Páginas públicas (sem autenticação)
                .requestMatchers(
                    "/nexo/login",
                    "/nexo/cadastrar", 
                    "/nexo/enviarEmail",
                    "/nexo/verificarCodigo",
                    "/css/**", 
                    "/js/**", 
                    "/fonts/**",
                    "/img/**"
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
                .sessionFixationProtection(
                    org.springframework.security.config.web.servlet
                        .SecurityFilterChain.SessionFixationProtection.MITIGATE
                )
                // Gerenciar sessões
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                // Máximo de uma sessão por usuário
                .maximumSessions(1)
                .expiredUrl("/nexo/login?session=expired")
            )
            
            // CSRF protection
            .csrf(csrf -> csrf.enable())
            
            // Segurança adicional
            .headers(headers -> headers
                .frameOptions(frame -> frame.sameOrigin())
                .xssProtection()
                .contentSecurityPolicy("default-src 'self'")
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
            .requestMatchers("/static/**", "/resources/**");
    }
}
```

---

## Passo 3: Criar `NexoUserDetailsService.java`

Criar arquivo em: `src/main/java/com/fatec/nexo/usuario/NexoUserDetailsService.java`

```java
package com.fatec.nexo.usuario;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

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
        
        UsuarioModel usuario = usuarioRepository.findById(username)
            .orElseThrow(() -> 
                new UsernameNotFoundException("Usuário não encontrado: " + username)
            );
        
        // Conceder role "ROLE_USER" a todos os usuários autenticados
        Collection<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
        
        return new org.springframework.security.core.userdetails.User(
            usuario.getEmail(),        // username
            usuario.getSenha(),        // password
            authorities                // roles/authorities
        );
    }
}
```

---

## Passo 4: Atualizar `ViewController.java`

### 4.1 Remover métodos POST de navegação e converter para GET

```java
// REMOVER este método:
@PostMapping("/consultora")
public ModelAndView consultora(@ModelAttribute UsuarioModel usuario){
    // Código antigo...
}

// ADICIONAR este método (GET):
@GetMapping("/consultora")
public ModelAndView consultora(Principal principal) {
    ModelAndView mv = new ModelAndView("consultora");
    try {
        // Obter email do usuário autenticado pela sessão
        String email = principal.getName();
        
        UsuarioModel usuario = usuarioService.findById(email);
        SaldoModel saldo = saldoService.findLastSaldo(usuario);
        if (saldo == null)
            saldo = new SaldoModel();
        
        List<DespesasModel> despesas = despesasService.findByUsuario(usuario);
        if (despesas == null)
            despesas = java.util.Collections.emptyList();
            
        List<ReceitasModel> receitas = receitasService.findByUsuario(usuario);
        if (receitas == null)
            receitas = java.util.Collections.emptyList();
        
        mv.addObject("usuario", usuario);
        mv.addObject("saldo", saldo);
        mv.addObject("despesas", despesas);
        mv.addObject("ultimaDespesaData", findUltimaDespesa(despesas));
        mv.addObject("receitas", receitas);
        adicionarDadosGrafico(mv, despesas, receitas);
        
        return mv;
    } catch (Exception e) {
        mv.addObject("error", e.getMessage());
    }
    return mv;
}
```

### 4.2 Converter POST para GET para navegação

```java
// ANTES
@PostMapping("/despesas/adicionar")
public ModelAndView adicionarDespesa(@ModelAttribute UsuarioModel usuario) {
    ModelAndView mv = new ModelAndView("adicionarDespsas");
    try {
        UsuarioModel _usuario = usuarioService.findById(usuario.getEmail(), usuario);
        // ...
    }
}

// DEPOIS
@GetMapping("/despesas/adicionar")
public ModelAndView adicionarDespesa(Principal principal) {
    ModelAndView mv = new ModelAndView("adicionarDespsas");
    try {
        String email = principal.getName();
        UsuarioModel usuario = usuarioService.findById(email);
        
        mv.addObject("usuario", usuario);
        mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
        mv.addObject("despesa", new DespesasModel());
        mv.addObject("despesas", despesasService.findByUsuario(usuario));
        mv.addObject("saldo", saldoService.findLastSaldo(usuario));
    } catch (Exception e) {
        mv.addObject("error", e.getMessage());
    }
    return mv;
}

// CONVERTER BUSCAS PARA GET COM @RequestParam
@GetMapping("/despesas/buscar")
public ModelAndView buscarDespesas(
        @RequestParam("q") String q, 
        Principal principal) {
    ModelAndView mv = new ModelAndView("adicionarDespsas");
    try {
        String email = principal.getName();
        UsuarioModel usuario = usuarioService.findById(email);
        
        mv.addObject("usuario", usuario);
        mv.addObject("saldo", saldoService.findLastSaldo(usuario));
        mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
        
        List<DespesasModel> despesas = despesasService.findByDescricaoForUsuario(q, usuario);
        mv.addObject("despesas", despesas);
        mv.addObject("despesa", new DespesasModel());
        mv.addObject("receitas", receitasService.findByUsuario(usuario));
        adicionarDadosGrafico(mv, despesas, receitasService.findByUsuario(usuario));
    } catch (Exception e) {
        mv.addObject("error", e.getMessage());
    }
    return mv;
}
```

### 4.3 Manter POST apenas para operações que alteram dados

```java
// POST é apropriado para criar/alterar dados (E INCLUIR REDIRECT)
@PostMapping("/despesas/criar")
public String criarDespesas(
        @ModelAttribute DespesasModel despesa,
        @RequestParam("categoriaId") Integer categoriaId, 
        Principal principal) {
    try {
        String email = principal.getName();
        UsuarioModel usuario = usuarioService.findById(email);
        CategoriaModel categoria = categoriaService.findById(categoriaId, usuario);
        
        despesa.setCategoria(categoria);
        despesa.setUsuario(usuario);
        despesasService.create(despesa);
        
        // REDIRECT em vez de ModelAndView com form oculto!
        return "redirect:/nexo/despesas/adicionar";
    } catch (Exception e) {
        return "redirect:/nexo/despesas/adicionar?error=" + e.getMessage();
    }
}
```

---

## Passo 5: Atualizar Templates HTML

### 5.1 Remover `redirectPost.html` (deletar arquivo)

```
// DELETAR: src/main/resources/templates/redirectPost.html
```

### 5.2 Remover inputs hidden com dados de usuário

**Em `consultora.html` - Remover:**
```html
<!-- REMOVER ISTO -->
<form style="display: none;" method="POST" th:action="@{/nexo/despesas/adicionar}">
    <input type="hidden" name="email" th:value="${usuario.email}" />
    <input type="submit" id="btn-enviar-escondido"/>
</form>

<!-- REMOVER ISTO -->
<form style="display: none;" method="POST" th:action="@{/nexo/receitas/adicionar}">
    <input type="hidden" name="email" th:value="${usuario.email}" />
    <input type="submit" id="btn-enviar-escondido-receitas" />
</form>

<!-- REMOVER ISTO -->
<form style="display: none;" method="POST" th:action="@{/nexo/consultora}">
    <input type="hidden" name="email" th:value="${usuario.email}" />
    <input type="submit" id="btn-enviar-escondido-dashboard" />
</form>
```

### 5.3 Atualizar links da sidebar para usar GET

**Em `consultora.html` - Atualizar:**
```html
<!-- ANTES (com cliques em JavaScript) -->
<li class="nav-item">
    <a class="nav-link active" id="btn-dashboard" href="#">
        <i class="fas fa-tachometer-alt"></i><span>Dashboard</span>
    </a>
</li>

<!-- DEPOIS (com links normais) -->
<li class="nav-item">
    <a class="nav-link active" th:href="@{/nexo/consultora}">
        <i class="fas fa-tachometer-alt"></i><span>Dashboard</span>
    </a>
</li>

<li class="nav-item">
    <a class="nav-link" th:href="@{/nexo/despesas/adicionar}">
        <i class="fas fa-table"></i><span>Despesas</span>
    </a>
</li>

<li class="nav-item">
    <a class="nav-link" th:href="@{/nexo/receitas/adicionar}">
        <i class="fas fa-table"></i><span>Receitas</span>
    </a>
</li>
```

### 5.4 Remover inputs hidden de formulários de busca

**Em `adicionarDespsas.html` - Remover:**
```html
<!-- REMOVER ISTO -->
<input type="hidden" name="email" th:value="${usuario.email}" />
```

Fazer o mesmo em `adicionarReceitas.html` e outros templates.

### 5.5 Remover inputs hidden de formulários de exclusão

**Em `adicionarDespsas.html` - Atualizar:**
```html
<!-- ANTES -->
<form th:action="@{/nexo/despesas/deletar/{id}(id=${d.id})}" 
      method="post" th:object="${usuario}">
    <input type="hidden" name="email" th:value="${usuario.email}" />
    <button type="submit" class="btn btn-sm btn-outline-danger">Excluir</button>
</form>

<!-- DEPOIS (com CSRF automático e sem email) -->
<form th:action="@{/nexo/despesas/deletar/{id}(id=${d.id})}" method="post">
    <button type="submit" class="btn btn-sm btn-outline-danger">Excluir</button>
</form>
<!-- Thymeleaf adiciona automaticamente token CSRF -->
```

---

## Passo 6: Atualizar método de Login

```java
// Em ViewController.java, atualizar:

@PostMapping("/login")
public String login(
        @RequestParam String email, 
        @RequestParam String senha,
        Authentication authentication) {
    // Spring Security valida automaticamente
    // Se chegou aqui, autenticação foi bem-sucedida
    return "redirect:/nexo/consultora";
}

// Se usar form login customizado, pode simplificar:
@PostMapping("/login")
public String login() {
    // Spring Security gerencia tudo automaticamente
    // Apenas add o FormLogin em SecurityConfig
    return "redirect:/nexo/consultora";
}
```

---

## Passo 7: Remover lógica de segurança manual do UsuarioService

```java
// REMOVER este método da UsuarioService (Security vai fazer):
public UsuarioModel findById(String email, UsuarioModel usuario) {
    if(usuario.getEmail() == null ? email != null : !usuario.getEmail().equals(email)) {
        throw new SecurityException("Acesso negado!");
    }
    return usuarioRepository.findById(email)
        .orElseThrow(() -> new UsuarioNotFoundException(email));
}

// ADICIONAR versão simplificada:
public UsuarioModel findById(String email) {
    return usuarioRepository.findById(email)
        .orElseThrow(() -> new UsuarioNotFoundException(email));
}
```

---

## Passo 8: Atualizar `application.properties`

Adicione para melhor configuração de sessão:

```properties
# Session configuration
server.servlet.session.timeout=30m
server.servlet.session.cookie.secure=true
server.servlet.session.cookie.http-only=true
server.servlet.session.cookie.same-site=Strict
server.servlet.session.cookie.name=NEXO_SESSION

# Security
spring.security.filter.order=5
```

---

## Passo 9: Remover scripts JavaScript de submissão

Em `consultora.html`, remover:

```javascript
// REMOVER ISTO
document.getElementById('btn-dashboard').addEventListener('click', function() {
    document.getElementById('btn-enviar-escondido-dashboard').click();
});

document.getElementById('btn-add-despesa').addEventListener('click', function() {
    document.getElementById('btn-enviar-escondido').click();
});

document.getElementById('btn-add-receita').addEventListener('click', function() {
    document.getElementById('btn-enviar-escondido-receitas').click();
});
```

---

## Teste de Segurança

Após implementação, testar:

```bash
# 1. Tentar acessar /nexo/consultora sem autenticação (deve redirecionar para login)
curl http://localhost:9090/nexo/consultora

# 2. Testar impersonation (enviar email de outro usuário no formulário)
# Deve falhar - segurança impedirá

# 3. Verificar cookies de sessão
# Cookie JSESSIONID deve ter HttpOnly=true, Secure=true

# 4. Testar CSRF (enviar POST sem token)
# Deve retornar 403 Forbidden
```

---

## Rollback / Reversão

Se precisar reverter, deve:

1. Remover Spring Security do pom.xml
2. Deletar `SecurityConfig.java` e `NexoUserDetailsService.java`
3. Reverter templates para formato original com forms
4. Reverter controllers para versão anterior

**Mas NÃO faça isso** - essas correções de segurança são críticas.

